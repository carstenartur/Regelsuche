package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Maven/JUnit authority for the curated release-notes check.
 * Verifies only checkout-owned bytes; it never publishes or mutates metadata.
 */
class MavenCuratedReleaseNotesTest {
    private static final String VERSION_PROPERTY =
        "regelsuche.expectedCuratedReleaseNotesVersion";
    private static final String NOTES_STEP = "Validate curated release notes";

    @Test
    void requestedReleaseNotesAreCuratedAndVersionBound() throws IOException {
        String version = System.getProperty(VERSION_PROPERTY);
        if (version != null) {
            verify(MavenPomTestSupport.repositoryRoot(), version);
        }
    }

    @Test
    void acceptsExactCuratedVersionAndWindowsLineEndings(@TempDir Path root)
            throws IOException {
        Path notes = fixture(root, "1.2.3", "# Regelsuche 1.2.3\r\n\r\nNotes.\r\n");
        assertDoesNotThrow(() -> verify(root, "1.2.3"));
        Files.writeString(notes, "# Regelsuche 1.2.3\n\nNotes.\n", StandardCharsets.UTF_8);
        assertDoesNotThrow(() -> verify(root, "1.2.3"));
    }

    @Test
    void rejectsMissingEmptyWrongOrUnboundNotes(@TempDir Path root) throws IOException {
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3"));
        Path notes = fixture(root, "1.2.3", "");
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3"));
        Files.writeString(notes, "# Regelsuche 1.2.4\n", StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3"));
        Files.writeString(notes, " \n# Regelsuche 1.2.3\n", StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3"));
        Files.writeString(notes, "# Regelsuche 1.2.3\n", StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3-SNAPSHOT"));
        assertThrows(IllegalArgumentException.class, () -> verify(root, "../1.2.3"));
    }

    @Test
    void rejectsSymlinkedReleaseNotes(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve("docs/releases"));
        Path elsewhere = Files.writeString(root.resolve("external.md"), "# Regelsuche 1.2.3\n");
        Path link = root.resolve("docs/releases/1.2.3.md");
        try {
            Files.createSymbolicLink(link, elsewhere);
        } catch (UnsupportedOperationException | SecurityException | IOException unsupported) {
            return; // Some non-Linux local test environments prohibit creating symlinks.
        }
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3"));
    }

    @Test
    void activeReleaseRequiresVersionBoundMavenNotesBeforePreparation() throws IOException {
        verifyReleaseWorkflow(releaseWorkflow());
    }

    @Test
    void rejectsMissingOptionalUnboundOrLateReleaseNotesChecks() throws IOException {
        ObjectNode workflow = releaseWorkflow();
        for (String optional : List.of("if", "continue-on-error")) {
            ObjectNode changed = workflow.deepCopy();
            notesStep(changed).put(optional, "${{ true }}");
            assertThrows(AssertionError.class, () -> verifyReleaseWorkflow(changed), optional);
        }
        ObjectNode unbound = workflow.deepCopy();
        ((ObjectNode) notesStep(unbound).path("env")).put("VERSION", "1.2.3");
        assertThrows(AssertionError.class, () -> verifyReleaseWorkflow(unbound));
        for (String replacement : List.of("-DskipTests test", "test || true", "test; true")) {
            ObjectNode changed = workflow.deepCopy();
            ObjectNode step = notesStep(changed);
            step.put("run", step.path("run").asText().replace(" test\n", " " + replacement + "\n"));
            assertThrows(AssertionError.class, () -> verifyReleaseWorkflow(changed), replacement);
        }
        ObjectNode missing = workflow.deepCopy();
        ArrayNode steps = (ArrayNode) missing.at("/jobs/prepare/steps");
        JsonNode removed = steps.remove(stepIndex(steps, NOTES_STEP));
        assertThrows(AssertionError.class, () -> verifyReleaseWorkflow(missing));
        steps.add(removed);
        assertThrows(AssertionError.class, () -> verifyReleaseWorkflow(missing));
    }

    private static void verifyReleaseWorkflow(JsonNode workflow) {
        JsonNode steps = workflow.at("/jobs/prepare/steps");
        int notes = stepIndex(steps, NOTES_STEP);
        int versions = stepIndex(steps, "Resolve versions from the Root POM");
        int prepare = stepIndex(steps, "Maven prepare creates release and next SNAPSHOT commits");
        assertTrue(versions < notes && notes < prepare,
            "curated notes must be checked after version resolution and before release preparation");
        JsonNode step = steps.get(notes);
        assertFalse(step.has("if") || step.has("continue-on-error"),
            "curated notes verification must be mandatory");
        String version = "${{ steps.versions.outputs.version }}";
        assertEquals(version, step.at("/env/VERSION").asText());
        assertEquals(version, steps.get(prepare).at("/env/VERSION").asText());
        List<String> commands = step.path("run").asText()
            .replace("\\\r\n", " ").replace("\\\n", " ").lines()
            .map(line -> line.strip().replaceAll("\\s+", " ")).filter(line -> !line.isEmpty()).toList();
        assertTrue(commands.size() >= 2);
        assertEquals("set -euo pipefail", commands.get(0));
        assertEquals("mvn --batch-mode --no-transfer-progress -pl maven-build-contract -am "
            + "-Dtest=MavenCuratedReleaseNotesTest -D" + VERSION_PROPERTY + "=\"$VERSION\" test",
            commands.get(1), "the exact-version Maven check must execute directly and fail closed");
    }

    private static ObjectNode releaseWorkflow() throws IOException {
        return (ObjectNode) new ObjectMapper(new YAMLFactory()).readTree(
            MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/release.yml").toFile());
    }

    private static ObjectNode notesStep(JsonNode workflow) {
        JsonNode steps = workflow.at("/jobs/prepare/steps");
        return (ObjectNode) steps.get(stepIndex(steps, NOTES_STEP));
    }

    private static int stepIndex(JsonNode steps, String name) {
        int found = -1;
        for (int i = 0; i < steps.size(); i++) {
            if (name.equals(steps.get(i).path("name").asText())) {
                assertEquals(-1, found, "duplicate release step: " + name);
                found = i;
            }
        }
        assertTrue(found >= 0, "missing release step: " + name);
        return found;
    }

    static void verify(Path repository, String version) throws IOException {
        require(version != null && version.matches("[0-9]+\\.[0-9]+\\.[0-9]+"),
            "curated notes require an exact release version");
        Path root = repository.toAbsolutePath().normalize();
        Path file = root.resolve("docs/releases/" + version + ".md");
        for (Path current = file; current != null && current.startsWith(root);
                current = current.getParent()) {
            require(!Files.isSymbolicLink(current), "symlink in curated notes path: " + current);
        }
        require(Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS),
            "missing curated release notes: " + file);
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        require(!lines.isEmpty() && ("# Regelsuche " + version).equals(lines.get(0)),
            "curated release notes must begin with the exact version heading: " + file);
        System.out.println("curatedReleaseNotes=VERIFIED version=" + version);
    }

    private static Path fixture(Path root, String version, String contents) throws IOException {
        Path notes = root.resolve("docs/releases/" + version + ".md");
        Files.createDirectories(notes.getParent());
        return Files.writeString(notes, contents, StandardCharsets.UTF_8);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
