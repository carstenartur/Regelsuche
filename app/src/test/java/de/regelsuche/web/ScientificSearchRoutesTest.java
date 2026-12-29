package de.regelsuche.web;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpHandler;
import de.regelsuche.json.JsonReader;
import de.regelsuche.sdk.discovery.EquationSearchRequest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ScientificSearchRoutesTest {
    @Test void workbenchServesTheSameCatalogAndEnforcesOpenApiAndMediaType() throws Exception {
        var routes = new HashMap<String, HttpHandler>();
        OpenApiRouteRegistry.load().contexts().forEach(name -> routes.put(name, exchange -> exchange.close()));
        routes.put("/api/scientific-search", new ScientificSearchRoutes(4096));
        var transport = new WorkbenchHttpTransport("127.0.0.1", 0, WebSecurityConfig.none());
        try (var client = HttpClient.newHttpClient()) {
            transport.start(routes);
            var base = URI.create("http://127.0.0.1:" + transport.boundPort());
            var api = base.resolve("/api/scientific-search");
            var strings = HttpResponse.BodyHandlers.ofString();
            var get = client.send(HttpRequest.newBuilder(api).GET().build(), strings);
            assertEquals(200, get.statusCode());
            assertEquals(EquationSearchRequest.catalogJson(), get.body());
            var delete = HttpRequest.newBuilder(api).DELETE().build();
            assertEquals(405, client.send(delete, strings).statusCode());
            var invalid = HttpRequest.newBuilder(api).POST(HttpRequest.BodyPublishers.ofString("{}")).build();
            assertEquals(415, client.send(invalid, strings).statusCode());
            var tooBig = HttpRequest.newBuilder(api).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"data\":\"" + "1".repeat(4096) + "\"}")).build();
            assertEquals(413, client.send(tooBig, strings).statusCode());
            var page = HttpRequest.newBuilder(base.resolve("/static/scientific-search.html")).GET().build();
            assertTrue(client.send(page, strings).body().contains("scientific-search.js"));
        } finally {
            transport.stop();
        }
    }

    @Test void requestLimitsAndProfileAreEnforced() {
        var input = new HashMap<String, Object>();
        input.put("profile", "STANDARD");
        input.put("overrides", Map.of("OUTPUT_POWERS", "DISABLED"));
        input.put("positiveRealReciprocals", false);
        input.put("data", IntStream.range(0, 24).mapToObj(i -> i + ";" + (i + 1)).collect(Collectors.joining("\n")));
        input.put("cpuMillis", 2000);
        var report = new JsonReader(ScientificSearchRoutes.run(input)).readObject();
        assertEquals("STANDARD", report.get("profile"));
        assertNotNull(report.get("formula"));
        input.put("cpuMillis", 2001);
        assertThrows(IllegalArgumentException.class, () -> ScientificSearchRoutes.run(input));
        input.put("cpuMillis", 100.5);
        assertThrows(IllegalArgumentException.class, () -> ScientificSearchRoutes.run(input));
        input.put("cpuMillis", 200);
        input.put("provider", "untrusted");
        assertThrows(IllegalArgumentException.class, () -> ScientificSearchRoutes.run(input));
        input.remove("provider");
        input.put("data", "1,2\n".repeat(1025));
        assertThrows(IllegalArgumentException.class, () -> ScientificSearchRoutes.run(input));
    }
}
