package de.regelsuche.discovery.representation;

import static de.regelsuche.discovery.representation.RepresentationDiscoveryRunContractSupport.sha256;
import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import de.regelsuche.search.SearchHeuristic;
import de.regelsuche.search.strategy.BestFirstSearchStrategy;
import de.regelsuche.transform.ExecutionWork;
import de.regelsuche.work.DeclaredWorkBudget.Coverage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TargetFreeSearchWorkProjectionTest {
    private static final String REVISION = "0123456789abcdef0123456789abcdef01234567";
    private static final SearchHeuristic HEURISTIC = new SearchHeuristic(3, 12, 1, 1, 8, 8);
    private static final JsonMapper JSON = JsonMapper.builder()
        .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
        .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
    @TempDir Path temporary;

    @Test void bindsTheExistingCounterVectorAndMakesMissingProducerWorkExplicit() {
        var run = run("x + 0");
        var projection = TargetFreeSearchWorkProjection.fromExecution(run);
        var content = projection.content();
        assertEquals(run.workspace().runId(), content.runId());
        assertEquals(run.artifact().contentHash(), content.executionContentHash());
        assertEquals(run.workspace().input().contentHash(), content.inputContentHash());
        assertEquals(run.workspace().plan().contentHash(), content.planContentHash());
        assertEquals(run.workspace().plan().budgetHash(), content.heuristicBudgetHash());
        assertEquals(96, content.configuredCandidateLimit());
        assertEquals(run.artifact().content().work(), content.measured());
        assertTrue(content.measured().engineCalls() > 0);
        assertTrue(content.measured().generatedTransformations() > 0);
        assertEquals(List.of("sourcePreparation", "rewriteEnumeration", "candidateFiltering", "stateScoring",
            "frontierManagement", "assumptionChecking", "occurrenceRecording", "artifactAssembly", "serialization",
            "persistence", "runtimeDiagnostics"), content.unmeasuredPhases().stream().map(m -> m.phase()).toList());
        for (var missing : content.unmeasuredPhases()) {
            assertEquals(Coverage.NOT_MEASURED, missing.coverage());
            assertNull(missing.units());
            assertFalse(missing.reason().isBlank());
        }
        assertNull(content.totalExecutionWorkUnits());
        assertTrue(projection.totalExecutionWorkUnits().isEmpty());
    }

    @Test void anEmptyCandidateReturnIsMeasuredZeroRatherThanZeroExecutionWork() {
        var run = run("0");
        var projection = TargetFreeSearchWorkProjection.fromExecution(run);
        assertEquals(1, projection.content().measured().engineCalls());
        assertEquals(0, projection.content().measured().generatedTransformations());
        assertEquals(ExecutionWork.ZERO, projection.content().measured().returnedCandidateWork());
        assertTrue(run.artifact().content().generations().isEmpty());
        assertTrue(projection.content().unmeasuredPhases().stream().allMatch(m -> m.units() == null));
        assertTrue(projection.totalExecutionWorkUnits().isEmpty());
    }

    @Test void countsReturnedGenerationsOnceEvenWhenRetainedStatePathsSharePrefixes() {
        var run = run("(x + 0) * (x + 0)");
        var content = run.artifact().content();
        var occurrences = new HashMap<Integer, Integer>();
        for (var state : content.states()) {
            for (int sequence : state.generationSequences()) occurrences.merge(sequence, 1, Integer::sum);
        }
        assertTrue(occurrences.values().stream().anyMatch(count -> count > 1), "fixture must contain shared path prefixes");
        long primitive = 0, theorySteps = 0, theoryUnits = 0;
        for (var generation : content.generations()) {
            primitive = Math.addExact(primitive, generation.work().primitiveRewrites());
            theorySteps = Math.addExact(theorySteps, generation.work().exactTheorySteps());
            theoryUnits = Math.addExact(theoryUnits, generation.work().exactTheoryWorkUnits());
        }
        var measured = TargetFreeSearchWorkProjection.fromExecution(run).content().measured();
        assertEquals(content.generations().size(), measured.generatedTransformations());
        assertEquals(new ExecutionWork(primitive, theorySteps, theoryUnits), measured.returnedCandidateWork());
    }

    @Test void preservesTheExactV1ExecutionWorkspaceAndExistingRetainedFiles() throws Exception {
        Path runs = temporary.resolve("runs");
        var run = TargetFreeRepresentationDiscoveryRun.writeTargetFree(runs, "x + 0", HEURISTIC, REVISION);
        byte[] execution = bytes(run.artifact().toCanonicalJson());
        byte[] workspace = bytes(run.workspace().toCanonicalJson());
        var files = fileHashes();
        var projected = TargetFreeSearchWorkProjection.fromExecution(run);
        var fromStored = TargetFreeSearchWorkProjection.fromExecution(
            RepresentationDiscoveryRunWorkspace.fromCanonicalBytes(workspace), execution);
        var read = TargetFreeSearchWorkProjection.fromCanonicalBytes(run.workspace(), execution,
            bytes(projected.toCanonicalJson() + "\n"));
        assertArrayEquals(projected.toCanonicalBytes(), fromStored.toCanonicalBytes());
        assertArrayEquals(projected.toCanonicalBytes(), read.toCanonicalBytes());
        assertEquals(projected.contentHash(), read.contentHash());
        assertArrayEquals(execution, bytes(run.artifact().toCanonicalJson()));
        assertArrayEquals(workspace, bytes(run.workspace().toCanonicalJson()));
        assertArrayEquals(execution, bytes(TargetFreeSearchArtifactStore.read(runs, run.workspace()).orElseThrow()));
        assertEquals(files, fileHashes());
        assertEquals(BestFirstSearchStrategy.class.getName(), run.workspace().plan().searchStrategyId());
        assertEquals(HEURISTIC, run.artifact().content().heuristic());
        assertEquals(run.artifact().content().generations().size(), run.workspace().outcome().consumedWork());
        assertEquals(96, run.workspace().outcome().configuredWork());
    }

    @Test void rejectsForeignSourceWorkspaceOrPlanBindings() {
        var first = run("x + 0");
        var foreign = run("y + 0");
        var otherPlan = TargetFreeRepresentationDiscoveryRun.runTargetFree("x + 0",
            new SearchHeuristic(2, 8, 1, 1, 8, 8), REVISION);
        var projection = TargetFreeSearchWorkProjection.fromExecution(first);
        byte[] original = bytes(first.artifact().toCanonicalJson());
        assertThrows(IllegalArgumentException.class, () ->
            TargetFreeSearchWorkProjection.fromExecution(foreign.workspace(), original));
        for (var other : List.of(foreign, otherPlan)) {
            assertThrows(IllegalArgumentException.class, () -> TargetFreeSearchWorkProjection.fromCanonicalBytes(
                other.workspace(), bytes(other.artifact().toCanonicalJson()), projection.toCanonicalBytes()));
        }
    }

    @Test void rejectsRehashedCounterModelCoverageAndTotalClaims() throws Exception {
        var run = run("x + 0");
        var projection = TargetFreeSearchWorkProjection.fromExecution(run);
        List<Consumer<ObjectNode>> changes = List.of(
            content -> content.put("modelRevision", "invented/v2"),
            content -> content.put("executionContentHash", "sha256:" + "0".repeat(64)),
            content -> content.put("configuredCandidateLimit", 97),
            content -> ((ObjectNode) content.path("measured")).put("engineCalls", 0),
            content -> ((ObjectNode) content.path("measured")).put("generatedTransformations", 0),
            content -> ((ObjectNode) content.path("measured").path("returnedCandidateWork")).put("primitiveRewrites", 0),
            content -> ((ObjectNode) content.path("unmeasuredPhases").get(0)).put("units", 0),
            content -> ((ObjectNode) content.path("unmeasuredPhases").get(0)).put("coverage", "NOT_REACHED"),
            content -> content.put("totalExecutionWorkUnits", 0));
        for (var change : changes) {
            var changed = (ObjectNode) JSON.readTree(projection.toCanonicalJson());
            var content = (ObjectNode) changed.path("content");
            change.accept(content);
            changed.put("contentHash", sha256(JSON.writeValueAsString(content)));
            assertThrows(IllegalArgumentException.class, () -> TargetFreeSearchWorkProjection.fromCanonicalBytes(
                run.workspace(), bytes(run.artifact().toCanonicalJson()), JSON.writeValueAsBytes(changed)));
        }
    }

    @Test void requiresCanonicalBoundedBytesAndAValidExchangeSchema() throws Exception {
        var run = run("0");
        var projection = TargetFreeSearchWorkProjection.fromExecution(run);
        byte[] original = bytes(run.artifact().toCanonicalJson());
        for (byte[] invalid : List.of(bytes(" " + projection.toCanonicalJson()),
                bytes(projection.toCanonicalJson() + "{}"), new byte[TargetFreeSearchWorkProjection.MAX_BYTES + 1],
                new byte[] {(byte) 0xC3, 0x28},
                bytes(projection.toCanonicalJson().replaceFirst("\\{", "{\"unexpected\":0,")))) {
            assertThrows(IllegalArgumentException.class, () ->
                TargetFreeSearchWorkProjection.fromCanonicalBytes(run.workspace(), original, invalid));
        }
        var schemaPath = Path.of(System.getProperty("regelsuche.repositoryRoot", "..")).resolve(
            "docs/schemas/regelsuche-target-free-search-work-projection-v1.schema.json");
        var schemaJson = tools.jackson.databind.json.JsonMapper.builder().build();
        var schema = schemaJson.readTree(Files.readString(schemaPath));
        var registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12, builder -> builder
            .schemaLoader(loader -> loader.fetchRemoteResources(false))
            .schemaRegistryConfig(SchemaRegistryConfig.builder().typeLoose(false).formatAssertionsEnabled(false).build()));
        assertTrue(registry.getSchema(SchemaLocation.of("https://json-schema.org/draft/2020-12/schema"))
            .validate(schema).isEmpty());
        var contract = registry.getSchema(SchemaLocation.of("https://regelsuche.invalid/target-free-work-v1/"), schema);
        assertTrue(contract.validate(schemaJson.readTree(projection.toCanonicalJson())).isEmpty());
        String falseTotal = projection.toCanonicalJson().replace("\"totalExecutionWorkUnits\":null", "\"totalExecutionWorkUnits\":0");
        assertNotEquals(projection.toCanonicalJson(), falseTotal);
        assertFalse(contract.validate(schemaJson.readTree(falseTotal)).isEmpty());
    }

    private static TargetFreeSearchExecution.RunResult run(String source) {
        return TargetFreeRepresentationDiscoveryRun.runTargetFree(source, HEURISTIC, REVISION);
    }

    private static byte[] bytes(String text) { return text.getBytes(StandardCharsets.UTF_8); }

    private Map<String, String> fileHashes() throws Exception {
        var hashes = new HashMap<String, String>();
        try (var paths = Files.walk(temporary)) {
            for (var path : paths.filter(Files::isRegularFile).toList()) hashes.put(temporary.relativize(path).toString(),
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))));
        }
        return Map.copyOf(hashes);
    }
}
