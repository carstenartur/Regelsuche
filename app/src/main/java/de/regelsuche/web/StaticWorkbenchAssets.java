package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import static de.regelsuche.web.WorkbenchHttpSupport.sendStatus;

/** Classpath assets exposed by the workbench root route. */
final class StaticWorkbenchAssets {
    void handleStatic(HttpExchange exchange) throws IOException {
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
        try (InputStream stream = StaticWorkbenchAssets.class.getResourceAsStream(resource)) {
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
