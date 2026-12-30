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
import java.util.List;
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

    @Test void acceptsValidJsonAtTheByteLimitAndRejectsFractionalCpuMillis() throws Exception {
        var routes = new HashMap<String, HttpHandler>();
        OpenApiRouteRegistry.load().contexts().forEach(name -> routes.put(name, exchange -> exchange.close()));
        routes.put("/api/scientific-search", new ScientificSearchRoutes(1024));
        var transport = new WorkbenchHttpTransport("127.0.0.1", 0, WebSecurityConfig.none());
        try (var client = HttpClient.newHttpClient()) {
            transport.start(routes);
            var api = URI.create("http://127.0.0.1:" + transport.boundPort() + "/api/scientific-search");
            String json = """
                {"profile":"STANDARD","cpuMillis":100,"overrides":{},"positiveRealReciprocals":false,
                 "data":"0,3\\n1,5\\n2,7\\n3,9\\n4,11\\n5,13\\n6,15\\n7,17\\n8,19\\n9,21\\n10,23\\n11,25"}
                """;
            String exact = json + " ".repeat(1024 - json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
            assertEquals(200, post(client, api, exact));
            String options = json.replace("{\"profile\"", """
                    {"allowedOperators":["ADD","MULTIPLY"],"preferredOperators":["ADD"],
                     "allowedConstants":["SQRT_TWO"],"profile"
                    """);
            assertEquals(200, post(client, api, options));
            assertEquals(400, post(client, api, options.replace("[\"ADD\"]", "[\"SIN\"]")));
            for (String invalid : List.of("null", "\"PI\"", "[null]", "[1]", "[{}]", "[\"bad\"]", "[\"PI\",\"pi\"]")) {
                assertEquals(400, post(client, api, options.replace("[\"SQRT_TWO\"]", invalid)), invalid);
            }
            assertEquals(413, post(client, api, exact + " "));
            assertEquals(400, post(client, api, json.replace(":100,", ":100.000000000000000001,")));
        } finally {
            transport.stop();
        }
    }

    private static int post(HttpClient client, URI api, String json) throws Exception {
        var request = HttpRequest.newBuilder(api).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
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
        assertFalse(report.containsKey("allowedOperators"));
        input.put("allowedOperators", List.of());
        input.put("allowedConstants", List.of());
        var restricted = new JsonReader(ScientificSearchRoutes.run(input)).readObject();
        assertEquals(List.of(), restricted.get("allowedOperators"));
        assertEquals(List.of(), restricted.get("allowedConstants"));
        String formula = (String) restricted.get("formula");
        assertTrue(formula == null || !formula.contains("x") || formula.equals("x0"));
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
