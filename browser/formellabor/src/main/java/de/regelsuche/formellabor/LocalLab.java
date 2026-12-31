package de.regelsuche.formellabor;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.regelsuche.json.JsonReader;
import de.regelsuche.sdk.discovery.EquationSearchRequest;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;

/** Optional single-user launcher. The public/offline document has no connection to this server. */
public final class LocalLab implements AutoCloseable {
    private static final int LIMIT = 512 * 1024;
    private final HttpServer server;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final Semaphore permit = new Semaphore(1);
    private final String origin;
    private final String path = "/" + UUID.randomUUID() + "/";
    private final byte[] page;

    LocalLab() throws IOException {
        try (var stream = LocalLab.class.getResourceAsStream("/Regelsuche-Formellabor.html")) {
            if (stream == null) throw new IOException("Missing Formellabor");
            String html = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            if (!html.contains("connect-src 'none'") || !html.contains("data-engine=\"offline\"")) {
                throw new IOException("Unexpected offline template");
            }
            page = html.replace("connect-src 'none'", "connect-src 'self'")
                    .replace("data-engine=\"offline\"", "data-engine=\"jvm\"").getBytes(StandardCharsets.UTF_8);
        }
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 8);
        origin = "http://127.0.0.1:" + server.getAddress().getPort();
        server.setExecutor(pool);
        server.createContext("/", this::handle);
        server.start();
    }

    URI uri() { return URI.create(origin + path); }

    private static void reply(HttpExchange exchange, int status, String type, byte[] bytes) throws IOException {
        var headers = exchange.getResponseHeaders();
        headers.set("Content-Type", type + "; charset=utf-8");
        headers.set("Cache-Control", "no-store");
        headers.set("Referrer-Policy", "no-referrer");
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Content-Security-Policy", "frame-ancestors 'none'");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var headers = exchange.getRequestHeaders();
            String url = exchange.getRequestURI().toASCIIString();
            if (!uri().getAuthority().equals(headers.getFirst("Host"))) {
                exchange.sendResponseHeaders(403, -1);
            } else if (path.equals(url) && "GET".equals(exchange.getRequestMethod())) {
                reply(exchange, 200, "text/html", page);
            } else if (!(path + "search").equals(url) || !"POST".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(404, -1);
            } else if (!origin.equals(headers.getFirst("Origin"))
                    || !"application/json".equalsIgnoreCase(headers.getFirst("Content-Type"))) {
                exchange.sendResponseHeaders(403, -1);
            } else if (!permit.tryAcquire()) {
                exchange.sendResponseHeaders(429, -1);
            } else {
                try {
                    byte[] job = exchange.getRequestBody().readNBytes(LIMIT + 1);
                    if (job.length > LIMIT) {
                        exchange.sendResponseHeaders(413, -1);
                    } else {
                        String json = run(new String(job, StandardCharsets.UTF_8));
                        reply(exchange, 200, "application/json", json.getBytes(StandardCharsets.UTF_8));
                    }
                } catch (IllegalArgumentException ex) {
                    exchange.sendResponseHeaders(400, -1);
                } catch (RuntimeException | LinkageError failure) {
                    System.err.println("Search failed (" + failure.getClass().getName() + ")");
                    exchange.sendResponseHeaders(500, -1);
                } finally {
                    permit.release();
                }
            }
        }
    }

    static String run(String text) {
        // Bound recursive descent before parsing. Only the settings map and vocabulary arrays nest.
        int depth = 0;
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted && c == '\\') i++;
            else if (c == '"') quoted = !quoted;
            else if (!quoted && (c == '{' || c == '[') && ++depth > 2) throw new IllegalArgumentException();
            else if (!quoted && (c == '}' || c == ']')) depth--;
        }
        var job = new JsonReader(text).readObject();
        if (!(job.get("cpuMillis") instanceof Integer)) throw new IllegalArgumentException();
        return EquationSearchRequest.runJob(job);
    }

    @Override public void close() { server.stop(0); pool.shutdownNow(); }

    public static void main(String[] args) throws IOException {
        var lab = new LocalLab();
        Runtime.getRuntime().addShutdownHook(new Thread(lab::close));
        System.out.println("Formellabor · " + lab.uri());
    }
}
