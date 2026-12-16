package de.regelsuche.benchmarks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.benchmarks.ComparativeBenchmark.Configuration;
import de.regelsuche.benchmarks.ComparativeBenchmark.Report;
import de.regelsuche.benchmarks.ComparativeBenchmark.Result;
import de.regelsuche.benchmarks.ComparativeBenchmarkSystems.SearchSystem;
import de.regelsuche.search.strategy.AStarSearchStrategy;
import de.regelsuche.search.strategy.BeamSearchStrategy;
import de.regelsuche.search.strategy.BestFirstSearchStrategy;
import de.regelsuche.search.strategy.SearchStrategy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.StreamSupport;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;

class ComparativeHistoricalPublicationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Set<String> INTERNAL = Set.of("best-first", "a-star", "beam",
            "regelsuche-untargeted-best-first", "randomized-valid-rewrite-control", "polynomial-normal-form");
    private static Report historicalReport;
    private static Report currentReport;
    private static JsonNode historical;
    private static JsonNode current;
    private static JsonNode retained;

    @BeforeAll
    static void measureBothExplicitModes() throws IOException {
        historicalReport = ComparativeBenchmarkRunner.historicalPublication().run();
        currentReport = ComparativeBenchmarkRunner.system().run();
        historical = JSON.readTree(historicalReport.toCanonicalJson());
        current = JSON.readTree(currentReport.toCanonicalJson());
        retained = retained();
    }

    @Test
    void explicitHistoricalPublicationReplaysEveryRetainedInternalResult() {
        assertEquals(internalRows(retained), internalRows(historical));
    }

    @Test
    void ordinarySystemKeepsCurrentSearchWorkAtUnchangedBudgets() {
        assertNotEquals(internalRows(retained), internalRows(current));
        var work = simplificationWork(current);
        assertEquals(List.of(17, 14), work.get("simplify-constant-fraction"));
        assertEquals(List.of(80, 42), work.get("simplify-identity-collapse"));
        assertEquals(List.of(80, 36), work.get("simplify-factor-cancellation"));
        assertEquals(List.of(80, 48), work.get("simplify-square-folding"));
        requireCurrentSearchDefaults();
    }

    @Test
    void currentAndHistoricalPoliciesHaveDistinctConfigurationHashesAtTheSameBudgets() {
        assertEquals(historicalReport.parityManifests(), currentReport.parityManifests());
        assertEquals("syntax-visited+exact-pending/v1", configuration(currentReport, "beam").backendVersion());
        for (String backend : List.of("best-first", "a-star", "beam", "regelsuche-untargeted-best-first")) {
            var old = configuration(historicalReport, backend);
            var now = configuration(currentReport, backend);
            assertEquals("1", old.backendVersion());
            assertNotEquals(old.backendVersion(), now.backendVersion(), backend);
            assertNotEquals(old.contentHash(), now.contentHash(), backend);
            assertEquals(old.parityManifestHash(), now.parityManifestHash(), backend);
        }
    }

    private static void requireCurrentSearchDefaults() {
        Map<String, SearchStrategy> defaults = Map.of("best-first", new BestFirstSearchStrategy(),
                "a-star", new AStarSearchStrategy(), "beam", new BeamSearchStrategy());
        var executor = new ComparativeBenchmarkExecutor();
        for (var entry : defaults.entrySet()) {
            var configuration = configuration(currentReport, entry.getKey());
            var system = new SearchSystem(entry.getKey(), configuration.backendVersion(), entry.getValue(), List.of());
            var expected = ComparativeBenchmarkCatalog.searchCases().stream()
                    .map(benchmarkCase -> executor.runSearch(system, configuration, benchmarkCase))
                    .sorted(Comparator.comparing(Result::caseHash)).toList();
            var actual = currentReport.results().stream()
                    .filter(result -> result.configurationHash().equals(configuration.contentHash()))
                    .sorted(Comparator.comparing(Result::caseHash)).toList();
            assertEquals(expected, actual, entry.getKey());
        }
    }

    private static Configuration configuration(Report report, String backend) {
        return report.configurations().stream().filter(value -> value.backendId().equals(backend))
                .findFirst().orElseThrow();
    }

    private static List<JsonNode> internalRows(JsonNode report) {
        var configurations = new HashSet<String>();
        for (var configuration : report.path("configurations")) {
            if (INTERNAL.contains(configuration.path("backendId").asText())) {
                configurations.add(configuration.path("contentHash").asText());
            }
        }
        assertEquals(INTERNAL.size(), configurations.size());
        return StreamSupport.stream(report.path("results").spliterator(), false)
                .filter(row -> configurations.contains(row.path("configurationHash").asText())).toList();
    }

    private static Map<String, List<Integer>> simplificationWork(JsonNode report) {
        String configurationHash = StreamSupport.stream(report.path("configurations").spliterator(), false)
                .filter(row -> row.path("backendId").asText().equals("regelsuche-untargeted-best-first"))
                .findFirst().orElseThrow().path("contentHash").asText();
        var caseIds = new HashMap<String, String>();
        for (var entry : report.path("cases")) {
            caseIds.put(entry.path("contentHash").asText(), entry.path("id").asText());
        }
        var result = new HashMap<String, List<Integer>>();
        for (var row : report.path("results")) {
            if (configurationHash.equals(row.path("configurationHash").asText())) {
                var resources = row.path("resources");
                result.put(caseIds.get(row.path("caseHash").asText()),
                        List.of(resources.path("exploredStates").asInt(), resources.path("consumedCostUnits").asInt()));
            }
        }
        return result;
    }

    private static JsonNode retained() throws IOException {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot", ".")).toAbsolutePath();
        while (root != null && !Files.isRegularFile(root.resolve("product-version.properties"))) {
            root = root.getParent();
        }
        assertNotNull(root, "repository fixture root");
        try (var input = Files.newInputStream(root.resolve("research/benchmarks/comparative-v2/legacy.json.gz"));
                var gzip = new GZIPInputStream(input)) {
            return JSON.readTree(gzip);
        }
    }
}
