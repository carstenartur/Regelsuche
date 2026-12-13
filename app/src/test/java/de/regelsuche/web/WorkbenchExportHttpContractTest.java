package de.regelsuche.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.discovery.DiscoveredTransformation;
import de.regelsuche.discovery.TransformationStep;
import de.regelsuche.export.DefaultTransformationExportService;
import de.regelsuche.graph.GraphEdge;
import de.regelsuche.graph.InMemoryExpressionGraphStore;
import de.regelsuche.inventory.InMemoryRuleInventoryRepository;
import de.regelsuche.scoring.ExpressionScore;
import de.regelsuche.transform.RewriteKind;
import de.regelsuche.validation.CandidateProofStatus;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;

class WorkbenchExportHttpContractTest {
    @Test
    void bundleAndIndividualRoutesExposeTheSameRetainedResult() throws Exception {
        var graph = new InMemoryExpressionGraphStore();
        graph.saveNode("x + 0", 8);
        graph.saveNode("x", 3);
        graph.saveEdge(new GraphEdge("x + 0", "x", "remove_zero", 0, 5,
            "retained#0", "edge-hash", 8, 3, RewriteKind.SIMPLIFY, false, -5,
            true, CandidateProofStatus.OBSERVED));
        graph.saveDiscoveredTransformation(new DiscoveredTransformation(
            "retained", "x + 0", "x",
            List.of(new TransformationStep(0, "x + 0", "x", "remove_zero", RewriteKind.SIMPLIFY,
                8, 3, true, "retained explanation")),
            new ExpressionScore(8, 0, 0, 0, 0), new ExpressionScore(3, 0, 0, 0, 0),
            5, CandidateProofStatus.OBSERVED, Instant.parse("2026-01-01T00:00:00Z"), "path-hash"));
        var server = new WebWorkbenchServer("127.0.0.1", 0, graph,
            new InMemoryRuleInventoryRepository(), new DefaultTransformationExportService(
                Clock.fixed(Instant.parse("2026-01-02T00:00:00Z"), ZoneOffset.UTC)));
        server.start();
        try (var client = HttpClient.newHttpClient()) {
            URI base = URI.create("http://127.0.0.1:" + server.boundPort());
            var response = client.send(HttpRequest.newBuilder(base.resolve("/api/exports/bundle.zip")).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, response.statusCode());
            assertEquals("application/zip", response.headers().firstValue("Content-Type").orElseThrow());
            assertEquals("attachment; filename=\"regelsuche-report-bundle.zip\"",
                response.headers().firstValue("Content-Disposition").orElseThrow());
            var entries = new LinkedHashMap<String, String>();
            try (var zip = new ZipInputStream(new ByteArrayInputStream(response.body()))) {
                for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                    entries.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
            assertEquals(Set.of("search-analysis-report.md", "search-analysis-report.tex", "search-analysis-report.json",
                "transformations.md", "transformations.tex", "transformations.json", "search-graph.mmd",
                "search-graph.graphml", "search-graph.json", "search-graph-semantic.mmd", "search-graph-semantic.json",
                "best-path.md", "rule-inventory.json", "pruning-decisions.json"), entries.keySet());
            assertEquals(get(client, base, "/api/exports/json"), entries.get("transformations.json"));
            assertEquals(get(client, base, "/api/exports/search-analysis-report.json"), entries.get("search-analysis-report.json"));
            assertEquals(get(client, base, "/api/memory/pruning"), entries.get("pruning-decisions.json"));
            assertEquals(get(client, base, "/api/exports/path/retained.tex"), entries.get("transformations.tex"));
            assertTrue(entries.get("transformations.json").contains("2026-01-01T00:00:00Z"));
            assertTrue(entries.get("search-analysis-report.json").contains("retained"));
        } finally {
            server.stop();
        }
    }

    private static String get(HttpClient client, URI base, String path) throws Exception {
        var response = client.send(HttpRequest.newBuilder(base.resolve(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), path);
        return response.body();
    }
}
