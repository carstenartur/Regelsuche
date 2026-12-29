package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Cheap admission checks complement the executable twin-run protocol and its independent mutation controls. */
class MavenParallelMacroBatchOwnershipContractTest {
    @Test
    void offlineVerifierUsesApplicationArtifactsAndCommitAncestry() throws Exception {
        var root = repositoryRoot();
        String owner = Files.readString(root.resolve("regelsuche-quality-aggregate/src/test/java/"
                + "de/regelsuche/quality/aggregate/MavenMacroEvidenceIT.java"));
        assertTrue(owner.contains("withNetworkMode(\"none\")"));
        assertTrue(owner.contains("app/target/regelsuche-"));
        assertTrue(owner.contains("getLastModifiedTime(zip)"));
        assertTrue(owner.contains("commitHistory(root, pack)"));
        assertTrue(owner.contains("assertEquals(0, process.getExitCode()"));
        String worker = Files.readString(root.resolve("scripts/run-maven-macro-verification.py"));
        assertTrue(worker.contains("check=True"));
        assertTrue(worker.contains("first.read_bytes() != second.read_bytes()"));
        assertTrue(worker.contains("canonicalize-json-file"));
        assertTrue(worker.contains("candidate-independent-execution-foundation"));
        assertTrue(worker.contains("candidate-independent-case-corpus"));
        assertTrue(worker.contains("--paired-utility\", utility"));
        assertFalse(worker.contains("gradlew"));
        int previous = worker.indexOf("def run():");
        assertTrue(previous >= 0);
        for (String step : List.of("frozen_inputs()", "paired(BATCH,", "stream = downstream()",
                "utility = paired(UTILITY,", "paired(PANEL,")) {
            int position = worker.indexOf(step, previous);
            assertTrue(position > previous, step);
            previous = position;
        }
        for (String runner : List.of("CandidateIndependentReusableMacroBatchMain",
                "CandidateIndependentExactOneMacroEvaluationMain", "CandidateIndependentMacroCandidatePanelRunner")) {
            assertTrue(worker.contains("\"" + runner + "\""));
            assertTrue(Files.isRegularFile(root.resolve(
                    "app/src/main/java/de/regelsuche/benchmark/" + runner + ".java")));
        }
    }
}
