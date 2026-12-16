package de.regelsuche.benchmarks;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SharedFragmentHistoricalPublicationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static String historicalBytes;
    private static JsonNode historical;
    private static JsonNode current;

    @BeforeAll
    static void measureBothModes() throws IOException {
        historicalBytes = SharedFragmentRewriteBenchmark.canonicalHistoricalReport();
        historical = JSON.readTree(historicalBytes);
        current = JSON.readTree(SharedFragmentRewriteBenchmark.canonicalReport());
    }

    @Test
    void namedHistoricalPublicationReplaysEveryRetainedByte() throws IOException {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot", ".")).toAbsolutePath();
        while (root != null && !Files.isRegularFile(root.resolve("product-version.properties"))) {
            root = root.getParent();
        }
        assertNotNull(root, "repository fixture root");
        try (var file = Files.newInputStream(root.resolve("research/benchmarks/comparative-v2/rewriting.json.gz"));
                var gzip = new GZIPInputStream(file)) {
            assertArrayEquals(gzip.readAllBytes(), historicalBytes.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Test
    void normalReportBindsItsExactIdentityWithoutChangingAnyBudget() {
        assertFalse(historical.has("pathIdentity"));
        assertEquals("exact-state/v1", current.path("pathIdentity").asText());
        assertNotEquals(historical, current);
        for (String key : List.of("pathBudget", "graphBudget", "proofLimits", "inventoryHash", "ruleIds")) {
            assertEquals(historical.path(key), current.path(key), key);
        }
    }

    @Test
    void currentPathWorkRetainsThePreCorrectionExactSearchAndAllProofs() {
        var expectedWork = Map.of("neutral-composition", List.of(16, 16, 15),
                "ordered-subtraction", List.of(5, 5, 4), "square-folding", List.of(5, 5, 6));
        for (var row : current.path("cases")) {
            String id = row.path("id").asText();
            var retained = namedCase(historical, id);
            assertEquals(retained.path("outcomes").get(1), row.path("outcomes").get(1), id);
            var path = row.path("outcomes").get(0);
            var oldPath = retained.path("outcomes").get(0);
            if (expectedWork.containsKey(id)) {
                assertEquals(expectedWork.get(id), work(path), id);
                assertNotEquals(work(oldPath), work(path), id);
                assertEquals(withoutWork(oldPath), withoutWork(path), id);
            } else {
                assertEquals(oldPath, path, id);
            }
        }
    }

    private static List<Integer> work(JsonNode path) {
        var work = path.path("work");
        return List.of(work.path("exploredStates").asInt(), work.path("expandedStates").asInt(),
                work.path("generatedTransformations").asInt());
    }

    private static ObjectNode withoutWork(JsonNode path) {
        ObjectNode copy = path.deepCopy();
        copy.remove("work");
        return copy;
    }

    private static JsonNode namedCase(JsonNode report, String id) {
        return StreamSupport.stream(report.path("cases").spliterator(), false)
                .filter(row -> row.path("id").asText().equals(id)).findFirst().orElseThrow();
    }
}
