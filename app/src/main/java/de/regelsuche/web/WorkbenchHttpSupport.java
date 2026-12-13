package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import de.regelsuche.json.JsonWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** HTTP decoding and response primitives shared by the workbench route adapters. */
final class WorkbenchHttpSupport {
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
}
