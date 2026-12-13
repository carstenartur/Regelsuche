package de.regelsuche.web;

import com.sun.net.httpserver.BasicAuthenticator;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import de.regelsuche.http.BoundedRequestBody;
import de.regelsuche.http.StreamingJsonRequestBody;
import de.regelsuche.json.JsonWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.util.HashMap;
import java.util.Map;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

/** Embedded HTTP lifecycle, decoding, assets and the authorization, TLS and OpenAPI boundary. */
final class WorkbenchHttpTransport {
    private final String host;
    private final int port;
    private final WebSecurityConfig securityConfig;
    private HttpServer server;

    WorkbenchHttpTransport(String host, int port, WebSecurityConfig securityConfig) {
        this.host = host;
        this.port = port;
        this.securityConfig = securityConfig;
    }

    void start(Map<String, HttpHandler> handlers) throws IOException {
        if (securityConfig.isTlsEnabled()) {
            HttpsServer httpsServer = HttpsServer.create(new InetSocketAddress(host, port), 0);
            httpsServer.setHttpsConfigurator(buildHttpsConfigurator(securityConfig));
            server = httpsServer;
        } else {
            server = HttpServer.create(new InetSocketAddress(host, port), 0);
        }
        OpenApiRouteRegistry routeRegistry = OpenApiRouteRegistry.load();
        registerApiContexts(routeRegistry, handlers);
        secure(server.createContext("/", this::handleStatic));
        server.setExecutor(null);
        server.start();
    }

    private void registerApiContexts(OpenApiRouteRegistry routeRegistry, Map<String, HttpHandler> handlers) {
        if (!handlers.keySet().equals(routeRegistry.contexts())) {
            throw new IllegalStateException("OpenAPI contexts do not match server handlers: handlers="
                + handlers.keySet() + ", openApi=" + routeRegistry.contexts());
        }
        handlers.forEach((context, handler) -> secure(server.createContext(
            context,
            enforceOpenApiRoute(routeRegistry, context, handler)
        )));
    }

    private HttpHandler enforceOpenApiRoute(
        OpenApiRouteRegistry routeRegistry,
        String context,
        HttpHandler delegate
    ) {
        return exchange -> {
            OpenApiRouteRegistry.Match match = routeRegistry.match(
                context,
                exchange.getRequestURI().getPath(),
                exchange.getRequestMethod()
            );
            if (match.status() == OpenApiRouteRegistry.MatchStatus.NOT_FOUND) {
                sendStatus(exchange, 404, "API route not found");
                return;
            }
            if (match.status() == OpenApiRouteRegistry.MatchStatus.METHOD_NOT_ALLOWED) {
                exchange.getResponseHeaders().set("Allow", String.join(", ", match.allowedMethods()));
                sendStatus(exchange, 405, "method not allowed");
                return;
            }
            try {
                delegate.handle(exchange);
            } catch (BoundedRequestBody.PayloadTooLargeException exception) {
                sendPayloadTooLarge(exchange, exception.limitBytes());
            } catch (StreamingJsonRequestBody.MalformedJsonRequestException exception) {
                sendStatus(exchange, 400, "invalid JSON request body");
            }
        };
    }

    private void secure(HttpContext context) {
        if (!securityConfig.isAuthEnabled()) {
            return;
        }
        context.setAuthenticator(new BasicAuthenticator(securityConfig.realm()) {
            @Override
            public boolean checkCredentials(String suppliedUsername, String suppliedPassword) {
                return constantTimeEquals(suppliedUsername, securityConfig.username())
                    && constantTimeEquals(suppliedPassword, securityConfig.password());
            }
        });
    }

    private static boolean constantTimeEquals(String left, String right) {
        if (left == null || right == null) {
            return false;
        }
        byte[] a = left.getBytes(StandardCharsets.UTF_8);
        byte[] b = right.getBytes(StandardCharsets.UTF_8);
        if (a.length != b.length) {
            // Still iterate to avoid trivially leaking length differences via timing.
            int diff = a.length ^ b.length;
            for (int i = 0; i < Math.min(a.length, b.length); i++) {
                diff |= a[i] ^ b[i];
            }
            return diff == 0;
        }
        int diff = 0;
        for (int i = 0; i < a.length; i++) {
            diff |= a[i] ^ b[i];
        }
        return diff == 0;
    }

    private static HttpsConfigurator buildHttpsConfigurator(WebSecurityConfig config) {
        try {
            KeyStore keystore = KeyStore.getInstance(config.keystoreType());
            try (InputStream input = Files.newInputStream(config.keystorePath())) {
                keystore.load(input, config.keystorePassword());
            }
            KeyManagerFactory keyManagerFactory =
                KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagerFactory.init(keystore, config.keystorePassword());
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(keyManagerFactory.getKeyManagers(), null, null);
            return new HttpsConfigurator(sslContext);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to initialize TLS context", ex);
        }
    }

    void stop() {
        if (server != null) server.stop(0);
    }

    public int boundPort() {
        return server == null ? -1 : server.getAddress().getPort();
    }

    static int parseIntParam(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    static boolean parseBooleanParam(String value) {
        return "true".equalsIgnoreCase(value) || "1".equals(value) || "yes".equalsIgnoreCase(value);
    }

    static String queryParam(HttpExchange exchange, String name, String fallback) {
        String query = exchange.getRequestURI().getRawQuery();
        if (query == null || query.isBlank()) {
            return fallback;
        }
        Map<String, String> parsed = new HashMap<>();
        for (String part : query.split("&")) {
            int idx = part.indexOf('=');
            if (idx > 0) {
                String rawValue = part.substring(idx + 1);
                String decoded;
                try {
                    decoded = URLDecoder.decode(rawValue, StandardCharsets.UTF_8);
                } catch (IllegalArgumentException ex) {
                    decoded = rawValue;
                }
                parsed.put(part.substring(0, idx), decoded);
            }
        }
        return parsed.getOrDefault(name, fallback);
    }

    static void sendPayloadTooLarge(HttpExchange exchange, int limitBytes) throws IOException {
        JsonWriter writer = new JsonWriter().beginObject()
            .property("error", true)
            .property("code", "PAYLOAD_TOO_LARGE")
            .property("message", "request body exceeds configured limit")
            .property("limitBytes", limitBytes)
            .endObject();
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        sendJson(exchange, 413, writer.toString());
    }

    static void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        send(exchange, status, "application/json; charset=utf-8", body);
    }

    static void sendText(HttpExchange exchange, int status, String body) throws IOException {
        send(exchange, status, "text/plain; charset=utf-8", body);
    }

    static void sendStatus(HttpExchange exchange, int status, String body) throws IOException {
        send(exchange, status, "text/plain; charset=utf-8", body);
    }

    static void send(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream stream = exchange.getResponseBody()) {
            stream.write(bytes);
        }
    }

    private void handleStatic(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.contains("..")) {
            sendStatus(exchange, 400, "bad request");
            return;
        }
        if ("/".equals(path) || "/index.html".equals(path)) {
            sendStaticResource(exchange, "/web/index.html", "text/html; charset=utf-8");
        } else if (path.startsWith("/static/")) {
            String resource = "/web" + path.substring("/static".length());
            sendStaticResource(exchange, resource, mimeFor(resource));
        } else if (path.startsWith("/vendor/")
            || path.equals("/app.js")
            || path.equals("/workbench-entry.js")
            || path.equals("/formula-input.js")
            || path.equals("/style.css")
            || path.equals("/run-workspace-state.js")
            || path.equals("/candidate-dossier-state.js")
            || path.equals("/candidate-dossier.js")
            || path.equals("/candidate-occurrence-review.js")
            || path.equals("/native-search-workspace.js")
            || path.equals("/run-workspace.js")
            || path.equals("/run-workspace.css")
            || path.equals("/rule-radar.js")
            || path.equals("/rule-radar.css")
            || path.equals("/discovery-domains.html")
            || path.equals("/discovery-domains.js")
            || path.equals("/discovery-domains.css")) {
            sendStaticResource(exchange, "/web" + path, mimeFor(path));
        } else {
            sendStatus(exchange, 404, "not found");
        }
    }

    private String mimeFor(String resource) {
        if (resource.endsWith(".html")) {
            return "text/html; charset=utf-8";
        }
        if (resource.endsWith(".js")) {
            return "application/javascript; charset=utf-8";
        }
        if (resource.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        if (resource.endsWith(".txt") || resource.endsWith("/LICENSE") || resource.endsWith("/NOTICE")) {
            return "text/plain; charset=utf-8";
        }
        if (resource.endsWith(".woff2")) {
            return "font/woff2";
        }
        if (resource.endsWith(".woff")) {
            return "font/woff";
        }
        if (resource.endsWith(".ttf")) {
            return "font/ttf";
        }
        if (resource.endsWith(".svg")) {
            return "image/svg+xml";
        }
        if (resource.endsWith(".json") || resource.endsWith(".map")) {
            return "application/json; charset=utf-8";
        }
        return "application/octet-stream";
    }

    private void sendStaticResource(HttpExchange exchange, String resource, String contentType) throws IOException {
        try (InputStream stream = WorkbenchHttpTransport.class.getResourceAsStream(resource)) {
            if (stream == null) {
                sendStatus(exchange, 404, "missing resource: " + resource);
                return;
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            stream.transferTo(buffer);
            byte[] bytes = buffer.toByteArray();
            exchange.getResponseHeaders().add("Content-Type", contentType);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream body = exchange.getResponseBody()) {
                body.write(bytes);
            }
        }
    }
}
