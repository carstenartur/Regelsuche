package de.regelsuche.plugin;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Maven owns the additional repeat contract formerly attached only to Gradle. */
class PluginEvidenceDeterminismTest {
    @Test
    void indexEvidenceHasTheSameCompleteFileSetAndBytesOnEveryRun(@TempDir Path scratch)
            throws Exception {
        Path output = Path.of("build/reports/plugin-artifact-index");
        repeat(output, () -> {
            new PluginArtifactIndexEvidenceTest().writesCanonicalIndexAndResolutionReceipts();
            new PluginArtifactIndexSignatureTest().verifiesAndLoadsSignedImmutableIndex(
                Files.createTempDirectory(scratch, "index-"));
        });
    }

    @Test
    void revisionEvidenceHasTheSameCompleteFileSetAndBytesOnEveryRun() throws Exception {
        repeat(Path.of("build/reports/plugin-trust-store-revision"), () ->
            new PluginTrustStoreRevisionTest().acceptsGenesisAndHashChainedSuccessorAndRetainsEvidence());
    }

    private static void repeat(Path output, Producer producer) throws Exception {
        clearJson(output);
        producer.run();
        Map<String, byte[]> first = snapshot(output);
        // A missing second output cannot be satisfied by the first run's file.
        clearJson(output);
        producer.run();
        Map<String, byte[]> second = snapshot(output);
        assertEquals(first.keySet(), second.keySet(), "repeated evidence file set differs");
        for (String name : first.keySet()) {
            assertArrayEquals(first.get(name), second.get(name), "repeated evidence differs: " + name);
        }
        System.out.println("mavenPluginEvidenceRepeat=" + output + ";files=" + first.size());
    }

    private static Map<String, byte[]> snapshot(Path output) throws IOException {
        assertTrue(Files.isDirectory(output, LinkOption.NOFOLLOW_LINKS), "missing evidence directory");
        Map<String, byte[]> result = new TreeMap<>();
        try (var files = Files.list(output)) {
            for (Path file : files.sorted().toList()) {
                assertTrue(Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS), "unexpected evidence entry: " + file);
                assertTrue(file.toString().endsWith(".json"), "unexpected evidence extension: " + file);
                byte[] bytes = Files.readAllBytes(file);
                assertTrue(bytes.length > 0, "empty evidence: " + file);
                result.put(file.getFileName().toString(), bytes);
            }
        }
        assertFalse(result.isEmpty(), "no repeated JSON evidence");
        return result;
    }

    private static void clearJson(Path output) throws IOException {
        if (!Files.exists(output, LinkOption.NOFOLLOW_LINKS)) return;
        assertTrue(Files.isDirectory(output, LinkOption.NOFOLLOW_LINKS), "invalid evidence directory");
        try (var files = Files.list(output)) {
            for (Path file : files.toList()) {
                assertTrue(Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS), "invalid evidence entry: " + file);
                assertTrue(file.toString().endsWith(".json"), "unexpected evidence entry: " + file);
                Files.delete(file);
            }
        }
    }

    @FunctionalInterface
    private interface Producer {
        void run() throws Exception;
    }
}
