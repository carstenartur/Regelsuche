package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Maven owner of the two historical frozen recurrence executions. */
class CandidateIndependentLinearRecurrenceMavenReplayTest {
    @Test
    void twoCurrentRecurrenceRunsRetainTheFrozenOutcomeAndClaimBoundary() throws IOException {
        String configured = System.getProperty("regelsuche.linearRecurrenceReplayDirectory");
        assertNotNull(configured, "Maven must configure the recurrence replay directory");
        assertFalse(configured.isBlank());
        Path directory = Path.of(configured).toAbsolutePath().normalize();
        Path first = directory.resolve("first/run.json");
        Path second = directory.resolve("second/run.json");
        requireFreshTarget(first);
        requireFreshTarget(second);

        Path inputs = repositoryRoot().resolve("research/benchmarks/candidate-independent");
        run(inputs, first);
        run(inputs, second);
        assertArrayEquals(Files.readAllBytes(first), Files.readAllBytes(second));

        var result = new ObjectMapper().readTree(first.toFile());
        assertEquals(CandidateIndependentLinearRecurrenceAdapterMain.SCHEMA, result.required("schema").asText());
        assertEquals(4, result.required("executedCampaigns").asInt());
        assertEquals(24, result.required("executedEvaluations").asInt());
        assertEquals(16, result.required("confirmedLinearRecurrenceEvaluations").asInt());
        assertEquals(4, result.required("refutedLinearRecurrenceEvaluations").asInt());
        assertEquals(4, result.required("inconclusiveLinearRecurrenceEvaluations").asInt());
        assertEquals("ADAPTER_REQUIRED", result.required("frozenImplementationStatus").asText());
        assertEquals("AVAILABLE_AFTER_FREEZE", result.required("runtimeImplementationStatus").asText());
        for (String field : java.util.List.of("frozenProfileModified",
                "uniqueInfiniteContinuationClaimAuthorized", "publicationAuthorized")) {
            assertTrue(result.required(field).isBoolean() && !result.required(field).asBoolean());
        }
    }

    private static void requireFreshTarget(Path target) throws IOException {
        for (Path current = target; current != null; current = current.getParent()) {
            if (Files.isSymbolicLink(current)) {
                throw new IOException("Symbolic recurrence replay path: " + current);
            }
        }
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Recurrence replay target was not cleared: " + target);
        }
    }

    private static void run(Path inputs, Path output) throws IOException {
        CandidateIndependentLinearRecurrenceAdapterMain.main(new String[] {
            "--corpus", inputs.resolve("case-corpus.json").toString(),
            "--profile", inputs.resolve("finite-sequence-candidate-forms.json").toString(),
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
