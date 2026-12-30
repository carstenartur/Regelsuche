package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import de.regelsuche.http.StreamingJsonRequestBody;
import de.regelsuche.sdk.discovery.EquationSearchRequest;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.Semaphore;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Bounded, local scientific discovery. The transport performs method checks and authentication. */
final class ScientificSearchRoutes implements HttpHandler {
    private final Semaphore permit = new Semaphore(1);
    private final StreamingJsonRequestBody body;

    ScientificSearchRoutes(int maxBytes) {
        body = new StreamingJsonRequestBody(Math.min(maxBytes, 512 * 1024));
    }

    @Override public void handle(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        if ("GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 200, EquationSearchRequest.catalogJson());
            return;
        }
        String media = exchange.getRequestHeaders().getFirst("Content-Type");
        if (media == null || !"application/json".equalsIgnoreCase(media.split(";", 2)[0].strip())) {
            sendStatus(exchange, 415, "application/json erforderlich");
            return;
        }
        if (!permit.tryAcquire()) {
            sendStatus(exchange, 429, "Eine Suche ist noch aktiv.");
            return;
        }
        try {
            sendJson(exchange, 200, run(body.readObject(exchange)));
        } catch (IllegalArgumentException ex) {
            sendStatus(exchange, 400, ex.getMessage() == null ? "Ungültige Eingabe" : ex.getMessage());
        } finally {
            permit.release();
        }
    }

    static String run(Map<String, Object> input) {
        return EquationSearchRequest.runJob(input);
    }
}
