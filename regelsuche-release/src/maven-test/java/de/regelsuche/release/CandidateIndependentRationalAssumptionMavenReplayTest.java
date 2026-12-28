package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Maven replay of the historical rational-assumption execution, not a new study. */
class CandidateIndependentRationalAssumptionMavenReplayTest {
    private static final ObjectMapper JSON = new ObjectMapper(JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());

    @Test
    void twoCurrentRationalRunsRetainTheFrozenOutcomeAndClaimBoundary(@TempDir Path temporary) throws IOException {
        String configured = System.getProperty("regelsuche.rationalAssumptionReplayDirectory");
        assertNotNull(configured, "Maven must configure the rational replay directory");
        assertFalse(configured.isBlank());
        Path directory = Path.of(configured).toAbsolutePath().normalize();
        Path first = directory.resolve("first/run.json");
        Path second = directory.resolve("second/run.json");
        requireFreshTarget(first);
        requireFreshTarget(second);

        Path inputs = repositoryRoot().resolve("research/benchmarks/candidate-independent");
        Path original = inputs.resolve("benchmark-source.json");
        byte[] sourceBytes = Files.readAllBytes(original);
        Path adapted = temporary.resolve("benchmark-source-with-freeze-hash.json");
        adaptBenchmarkSource(original, inputs.resolve("corpus-freeze-receipt.json"), adapted);
        run(inputs, adapted, first);
        run(inputs, adapted, second);
        assertArrayEquals(sourceBytes, Files.readAllBytes(original));
        assertArrayEquals(Files.readAllBytes(first), Files.readAllBytes(second));

        var result = JSON.readTree(first.toFile());
        assertEquals(CandidateIndependentRationalAssumptionAdapterMain.SCHEMA, result.required("schema").asText());
        assertEquals(4, result.required("executedCampaigns").asInt());
        assertEquals(48, result.required("executedTaskEvaluations").asInt());
        assertEquals(24, result.required("reachedAndConfirmedTaskEvaluations").asInt());
        assertEquals(24, result.required("noResultTaskEvaluations").asInt());
        for (String field : List.of("budgetExhaustedTaskEvaluations", "candidateNotFormedTaskEvaluations",
                "targetRefutedTaskEvaluations", "correctnessRegressions", "executedProofAttempts")) {
            assertEquals(0, result.required(field).asInt());
        }
        assertEquals("ADAPTER_REQUIRED", result.required("frozenImplementationStatus").asText());
        assertEquals("AVAILABLE_AFTER_FREEZE", result.required("runtimeImplementationStatus").asText());
        for (String field : List.of("frozenProfileModified", "uniqueGeneralRuleClaimAuthorized", "publicationAuthorized")) {
            assertTrue(result.required(field).isBoolean() && !result.required(field).asBoolean());
        }
    }

    @Test
    void sourceAdaptationRejectsExistingHashMalformedReceiptAndChangedFrozenSource(@TempDir Path temporary)
            throws IOException {
        Path inputs = repositoryRoot().resolve("research/benchmarks/candidate-independent");
        Path receipt = inputs.resolve("corpus-freeze-receipt.json");
        Path invalid = temporary.resolve("invalid.json");
        Path adapted = temporary.resolve("adapted.json");
        Files.writeString(invalid, "{\"contentHash\":\"already present\"}");
        assertThrows(IOException.class, () -> adaptBenchmarkSource(invalid, receipt, adapted));
        assertFalse(Files.exists(adapted));

        Path malformedReceipt = temporary.resolve("malformed-receipt.json");
        Files.writeString(malformedReceipt, "{\"benchmarkSourceContentHash\":\"bad\"}");
        assertThrows(IOException.class, () -> adaptBenchmarkSource(inputs.resolve("benchmark-source.json"),
            malformedReceipt, adapted));
        assertFalse(Files.exists(adapted));

        var changed = (ObjectNode) JSON.readTree(inputs.resolve("benchmark-source.json").toFile());
        changed.put("benchmarkId", "changed");
        JSON.writeValue(invalid.toFile(), changed);
        adaptBenchmarkSource(invalid, receipt, adapted);
        Path rejectedOutput = temporary.resolve("rejected.json");
        // The production adapter itself must reject the wrong semantic source hash.
        assertThrows(IllegalStateException.class, () -> run(inputs, adapted, rejectedOutput));
        assertFalse(Files.exists(rejectedOutput));
    }

    private static void adaptBenchmarkSource(Path original, Path receipt, Path target) throws IOException {
        var source = JSON.readTree(original.toFile());
        var freeze = JSON.readTree(receipt.toFile());
        if (!(source instanceof ObjectNode object) || freeze == null || !freeze.isObject()
                || object.has("contentHash")) {
            throw new IOException("Expected legacy benchmark source and freeze receipt objects");
        }
        var retained = freeze.path("benchmarkSourceContentHash");
        if (!retained.isTextual() || !retained.asText().matches("sha256:[0-9a-f]{64}")) {
            throw new IOException("Invalid freeze receipt benchmark source hash");
        }
        requireFreshTarget(target);
        object.put("contentHash", retained.asText());
        JSON.writeValue(target.toFile(), object);
    }

    private static void requireFreshTarget(Path target) throws IOException {
        for (Path current = target; current != null; current = current.getParent()) {
            if (Files.isSymbolicLink(current)) {
                throw new IOException("Symbolic rational replay path: " + current);
            }
        }
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Rational replay target was not cleared: " + target);
        }
    }

    private static void run(Path inputs, Path adapted, Path output) throws IOException {
        CandidateIndependentRationalAssumptionAdapterMain.main(new String[] {
            "--benchmark-source", adapted.toString(),
            "--corpus", inputs.resolve("case-corpus.json").toString(),
            "--profile", inputs.resolve("rational-assumption-primitives.json").toString(),
            "--freeze-receipt", inputs.resolve("corpus-freeze-receipt.json").toString(),
            "--output", output.toString(),
            "--repository-revision", "WORKTREE"
        });
    }

    private static Path repositoryRoot() {
        Path current = Path.of("").toAbsolutePath().normalize();
        if (Files.isRegularFile(current.resolve("product-version.properties"))) {
            return current;
        }
        Path parent = current.getParent();
        if (parent != null && Files.isRegularFile(parent.resolve("product-version.properties"))) {
            return parent;
        }
        throw new IllegalStateException("Could not locate repository root from " + current);
    }
}
