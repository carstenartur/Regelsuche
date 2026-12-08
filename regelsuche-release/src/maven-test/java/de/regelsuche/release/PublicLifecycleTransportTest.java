package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PublicLifecycleTransportTest {
    @Test void requiresSourceSequenceCountAndSuccessfulSupervisorExit(@TempDir Path run) throws Exception {
        var json = QualityAcceptanceCollection.JSON;
        var source = json.createObjectNode().put("revision", "a".repeat(40)).put("tree", "b".repeat(40));
        Path evidence = Files.createDirectory(run.resolve("evidence"));
        var metadata = json.createObjectNode().put("sourceRevision", "a".repeat(40)).put("sourceTreeHash", "git:" + "b".repeat(40));
        Files.writeString(evidence.resolve("metadata.json"), metadata.toString());
        Files.writeString(evidence.resolve("sequences.json"), "[{}]");
        Path receipt = run.resolve("evidence.command-receipt.json");
        Files.writeString(receipt, "{\"exitCode\":0}");
        FrozenPolynomialStudyContainer.verifyLifecycle(run, source, 1);
        assertThrows(AssertionError.class, () -> FrozenPolynomialStudyContainer.verifyLifecycle(run, source, 2));
        assertThrows(AssertionError.class, () -> FrozenPolynomialStudyContainer.verifyLifecycle(run,
            source.deepCopy().put("tree", "c".repeat(40)), 1));
        for (String invalid : new String[] {"1", "0.0", "18446744073709551616"}) {
            Files.writeString(receipt, "{\"exitCode\":" + invalid + "}");
            assertThrows(AssertionError.class, () -> FrozenPolynomialStudyContainer.verifyLifecycle(run, source, 1));
        }
    }
}
