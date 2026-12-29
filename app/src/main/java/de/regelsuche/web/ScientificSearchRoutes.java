package de.regelsuche.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import de.regelsuche.http.StreamingJsonRequestBody;
import de.regelsuche.sdk.discovery.EquationSearchRequest;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;
import static de.regelsuche.web.WorkbenchHttpTransport.sendJson;
import static de.regelsuche.web.WorkbenchHttpTransport.sendStatus;

/** Bounded, local scientific discovery. The transport performs method checks and authentication. */
final class ScientificSearchRoutes implements HttpHandler {
    private static final Set<String> FIELDS = Set.of("profile", "data", "cpuMillis", "overrides", "positiveRealReciprocals");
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
        if (!input.keySet().equals(FIELDS) || !(input.get("profile") instanceof String profile)
                || !(input.get("data") instanceof String data) || !(input.get("overrides") instanceof Map<?, ?> modes)
                || !(input.get("positiveRealReciprocals") instanceof Boolean positive)
                || !(input.get("cpuMillis") instanceof Number cpu)) {
            throw new IllegalArgumentException("Profilauswahl, Messwerte und CPU-Limit von 1 bis 2000 ms prüfen");
        }
        // Preserve the exact JSON value. A double conversion can hide fractional milliseconds.
        long millis;
        try {
            millis = new BigDecimal(cpu.toString()).longValueExact();
        } catch (ArithmeticException | NumberFormatException invalid) {
            throw new IllegalArgumentException("CPU-Limit muss eine ganze Zahl sein", invalid);
        }
        if (millis < 1 || millis > 2000) {
            throw new IllegalArgumentException("CPU-Limit muss zwischen 1 und 2000 ms liegen");
        }
        var values = new LinkedHashMap<String, String>();
        modes.forEach((key, mode) -> {
            if (!(key instanceof String name) || !(mode instanceof String value)) {
                throw new IllegalArgumentException("Ungültige Verfahrensauswahl");
            }
            values.put(name, value);
        });
        var request = EquationSearchRequest.parse(profile, values, millis, 5000, positive);
        return request.reportJson(request.fit(data, 1024, 16));
    }
}
