package de.regelsuche.web;

import com.sun.net.httpserver.BasicAuthenticator;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import de.regelsuche.http.BoundedRequestBody;
import de.regelsuche.http.StreamingJsonRequestBody;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.util.Map;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import static de.regelsuche.web.WorkbenchHttpSupport.sendPayloadTooLarge;
import static de.regelsuche.web.WorkbenchHttpSupport.sendStatus;

/** Embedded HTTP lifecycle and the common authorization, TLS and OpenAPI boundary. */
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
        secure(server.createContext("/", new StaticWorkbenchAssets()::handleStatic));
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
}
