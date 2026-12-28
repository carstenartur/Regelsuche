package de.regelsuche.release;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Serves only the verified Maven bootstrap bytes to the local Docker daemon. */
final class PinnedMavenBootstrap implements AutoCloseable {
    static final String ARTIFACT = "org.apache.maven:apache-maven:3.10.2:tar.gz:bin";
    static final String REPOSITORY_PATH = "org/apache/maven/apache-maven/3.10.2/apache-maven-3.10.2-bin.tar.gz";
    static final String SHA512 = "57d2db6b37e7582119137ade544557bba741b29e62109ef81539a2bdfd6d0e641fdd5d8edb014af1816d0510deac6fac8f347433b3a1aa36316ba85aa77b8119";
    private static final String ENDPOINT = "/maven.tar.gz";
    private static final int MAX_BYTES = 32 * 1024 * 1024;
    private final HttpServer server;

    private PinnedMavenBootstrap(HttpServer server) {
        this.server = server;
    }

    static PinnedMavenBootstrap open(Path archive, String expectedSha512) throws IOException, NoSuchAlgorithmException {
        if (!Files.isRegularFile(archive, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Maven bootstrap archive must be a regular file: " + archive);
        }
        byte[] bytes;
        try (var input = Files.newInputStream(archive, LinkOption.NOFOLLOW_LINKS)) {
            bytes = input.readNBytes(MAX_BYTES + 1);
        }
        if (bytes.length == 0 || bytes.length > MAX_BYTES || !HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-512").digest(bytes)).equals(expectedSha512)) {
            throw new IOException("Maven bootstrap archive failed the pinned SHA-512 or size check: " + archive);
        }
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(ENDPOINT, exchange -> respond(exchange, bytes));
        server.start();
        return new PinnedMavenBootstrap(server);
    }

    private static void respond(HttpExchange exchange, byte[] bytes) throws IOException {
        try (exchange) {
            if (!ENDPOINT.equals(exchange.getRequestURI().toString())) {
                exchange.sendResponseHeaders(404, -1);
            } else if ("GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Content-Type", "application/gzip");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } else if ("HEAD".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Content-Type", "application/gzip");
                exchange.getResponseHeaders().set("Content-Length", Integer.toString(bytes.length));
                exchange.sendResponseHeaders(200, -1);
            } else {
                exchange.getResponseHeaders().set("Allow", "GET, HEAD");
                exchange.sendResponseHeaders(405, -1);
            }
        }
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + ENDPOINT;
    }

    @Override public void close() {
        server.stop(0);
    }
}
