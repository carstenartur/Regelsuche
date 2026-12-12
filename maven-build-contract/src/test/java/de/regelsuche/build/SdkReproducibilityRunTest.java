package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SdkReproducibilityRunTest {
    private static final SdkReproducibilityRun.ProcessIdentity MAVEN = process(100);
    private static final SdkReproducibilityRun.Binding BINDING = binding("source-bytes", MAVEN);

    @Test void threeFreshForksCanCompleteOneBoundRun(@TempDir Path temp) throws Exception {
        var first = create(temp);
        finish(first, temp, "first");
        var second = SdkReproducibilityRun.open(temp, BINDING, process(2));
        finish(second, temp, "second");
        var last = SdkReproducibilityRun.open(temp, BINDING, process(3));
        last.begin("complete");
        assertEquals(2, last.verify("first").sdkTests());
        assertEquals(last.verify("first").distribution(), last.verify("second").distribution());
        last.complete(Map.of("status", "PASS"));
        assertTrue(Files.isRegularFile(temp.resolve("reproducibility.json")));
        assertThrows(IOException.class, () -> last.complete(Map.of("status", "PASS")));
    }

    @Test void neitherRunNorInterruptedPhaseCanBeRestarted(@TempDir Path temp) throws Exception {
        var first = create(temp);
        assertThrows(IOException.class, () -> create(temp));
        first.begin("first");
        var original = SdkReproducibilityRun.snapshot(temp);
        assertThrows(IOException.class, () -> first.begin("first"));
        assertEquals(original, SdkReproducibilityRun.snapshot(temp));
        var second = SdkReproducibilityRun.open(temp, BINDING, process(2));
        assertThrows(IOException.class, () -> second.begin("second"));
        assertThrows(IOException.class, () -> second.begin("complete"));
        assertFalse(Files.exists(temp.resolve("reproducibility.json")));
    }

    @Test void missingSecondPhaseCannotQualify(@TempDir Path temp) throws Exception {
        finish(create(temp), temp, "first");
        var last = SdkReproducibilityRun.open(temp, BINDING, process(3));
        assertThrows(IOException.class, () -> last.begin("complete"));
        assertFalse(Files.exists(temp.resolve("reproducibility.json")));
    }

    @Test void anotherMavenInvocationCannotReuseIdenticalSourceAndArtifacts(@TempDir Path temp) throws Exception {
        finish(create(temp), temp, "first");
        assertThrows(IOException.class, () -> SdkReproducibilityRun.open(temp,
            binding("source-bytes", process(101)), process(2)));
        var recycledPid = new SdkReproducibilityRun.ProcessIdentity(MAVEN.pid(), "2026-12-13T00:00:00Z");
        assertThrows(IOException.class, () -> SdkReproducibilityRun.open(temp,
            binding("source-bytes", recycledPid), process(2)));
    }

    @Test void changedActualBytesFailEvenWithUnchangedGitLabels(@TempDir Path temp) throws Exception {
        finish(create(temp), temp, "first");
        assertThrows(IOException.class, () -> SdkReproducibilityRun.open(temp,
            binding("different-source-bytes", MAVEN), process(2)));
    }

    @Test void receiptsFromAnotherFreshRunCannotBeTransplanted(@TempDir Path temp) throws Exception {
        Path one = Files.createDirectory(temp.resolve("one"));
        Path two = Files.createDirectory(temp.resolve("two"));
        finish(create(one), one, "first");
        finish(create(two), two, "first");
        Files.copy(one.resolve("first-completed.json"), two.resolve("first-completed.json"), StandardCopyOption.REPLACE_EXISTING);
        var second = SdkReproducibilityRun.open(two, BINDING, process(2));
        assertThrows(IOException.class, () -> second.begin("second"));
    }

    @Test void changedMissingExtraFilesAndChangedReportsFailClosed(@TempDir Path temp) throws Exception {
        for (String mutation : List.of("changed", "missing", "extra", "report")) {
            Path directory = Files.createDirectory(temp.resolve(mutation));
            finish(create(directory), directory, "first");
            Path artifact = directory.resolve("first/artifact.bin");
            switch (mutation) {
                case "changed" -> Files.writeString(artifact, "changed");
                case "missing" -> Files.delete(artifact);
                case "extra" -> Files.writeString(directory.resolve("first/unexpected.bin"), "extra");
                case "report" -> Files.writeString(directory.resolve("first-test-reports/TEST-example.xml"), "changed");
                default -> throw new AssertionError(mutation);
            }
            var second = SdkReproducibilityRun.open(directory, BINDING, process(2));
            assertThrows(IOException.class, () -> second.begin("second"), mutation);
        }
    }

    @Test void duplicateForksOrWrongCompletionForkCannotQualify(@TempDir Path temp) throws Exception {
        var first = create(temp);
        finish(first, temp, "first");
        assertThrows(IOException.class, () -> first.begin("second"));
        var second = SdkReproducibilityRun.open(temp, BINDING, process(2));
        second.begin("second");
        assertThrows(IOException.class, () -> first.finish("second", 2));
        payload(temp, "second");
        second.finish("second", 2);
        assertThrows(IOException.class, () -> second.begin("complete"));
        assertThrows(IOException.class, () -> first.begin("complete"));
    }

    @Test void malformedAndMislabelledReceiptsCannotQualify(@TempDir Path temp) throws Exception {
        for (String mutation : List.of("truncated", "duplicate", "phase")) {
            Path directory = Files.createDirectory(temp.resolve(mutation));
            finish(create(directory), directory, "first");
            Path receipt = directory.resolve("first-completed.json");
            String original = Files.readString(receipt);
            String changed = switch (mutation) {
                case "truncated" -> original.substring(0, original.length() / 2);
                case "duplicate" -> original.replaceFirst("\\{", "{\"phase\":\"first\",");
                case "phase" -> original.replace("\"phase\" : \"first\"", "\"phase\" : \"second\"");
                default -> throw new AssertionError(mutation);
            };
            assertFalse(changed.equals(original));
            Files.writeString(receipt, changed);
            var second = SdkReproducibilityRun.open(directory, BINDING, process(2));
            assertThrows(IOException.class, () -> second.begin("second"), mutation);
        }
    }

    @Test void zeroTestsAndEmptyEvidenceCannotComplete(@TempDir Path temp) throws Exception {
        var first = create(temp);
        first.begin("first");
        assertThrows(IOException.class, () -> first.finish("first", 0));
        Files.createDirectory(temp.resolve("first"));
        Files.createDirectory(temp.resolve("first-test-reports"));
        assertThrows(IOException.class, () -> first.finish("first", 2));
        assertFalse(Files.exists(temp.resolve("first-completed.json")));
    }

    @Test void repeatedCommandCannotOverwriteAnEarlierLog(@TempDir Path temp) throws Exception {
        Path log = temp.resolve("source-revision.txt");
        Files.writeString(log, "retained original command output");
        assertThrows(IOException.class, () -> MavenOptimizationSdkDistributionTest.run(temp, log,
            Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-version"));
        assertEquals("retained original command output", Files.readString(log));
    }

    private static SdkReproducibilityRun create(Path directory) throws IOException {
        return SdkReproducibilityRun.create(directory, BINDING, process(1));
    }

    private static void finish(SdkReproducibilityRun run, Path directory, String phase) throws IOException {
        run.begin(phase);
        payload(directory, phase);
        run.finish(phase, 2);
    }

    private static void payload(Path directory, String phase) throws IOException {
        Files.createDirectory(directory.resolve(phase));
        Files.writeString(directory.resolve(phase + "/artifact.bin"), "same complete distribution");
        Files.createDirectory(directory.resolve(phase + "-test-reports"));
        Files.writeString(directory.resolve(phase + "-test-reports/TEST-example.xml"), "two tests passed");
    }

    private static SdkReproducibilityRun.Binding binding(String sourceHash, SdkReproducibilityRun.ProcessIdentity session) {
        return new SdkReproducibilityRun.Binding("revision", "tree", "epoch", sourceHash, "project", "repository", "java", session);
    }

    private static SdkReproducibilityRun.ProcessIdentity process(long pid) {
        return new SdkReproducibilityRun.ProcessIdentity(pid, "2026-12-12T00:00:00Z");
    }
}
