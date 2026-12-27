package de.regelsuche.discovery.representation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

class HeldOutRunSeparationTest {
    @Test
    void distinctDirectoriesWithEqualBytesAreAdmitted(@TempDir Path root) throws Exception {
        Path a = Files.createDirectory(root.resolve("a"));
        Path b = Files.createDirectory(root.resolve("b"));
        Path c = Files.createDirectory(root.resolve("c"));
        for (Path directory : List.of(a, b, c)) {
            Files.writeString(directory.resolve("test.json"), "{}");
        }
        assertDoesNotThrow(() -> HeldOutRunSeparation.requireDistinct(a, b, c, List.of("test.json")));
    }

    @Test
    void rejectsAliasedDirectoriesBeforeReadingEvidence(@TempDir Path root) throws Exception {
        Path a = Files.createDirectory(root.resolve("a"));
        Path b = Files.createDirectory(root.resolve("b"));
        Path c = Files.createDirectory(root.resolve("c"));
        List<String> files = List.of("test.json");
        assertThrows(IllegalArgumentException.class,
            () -> HeldOutRunSeparation.requireDistinct(a, a, c, files));
        assertThrows(IllegalArgumentException.class,
            () -> HeldOutRunSeparation.requireDistinct(a, b, a, files));
        assertThrows(IllegalArgumentException.class,
            () -> HeldOutRunSeparation.requireDistinct(a, b, b, files));
        assertThrows(IllegalArgumentException.class,
            () -> HeldOutRunSeparation.requireDistinct(a, b, a.resolve("../a"), files));
        assertThrows(IllegalArgumentException.class,
            () -> HeldOutRunSeparation.requireDistinct(a, b, root.resolve("missing"), files));
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void rejectsSharedPhysicalFiles(@TempDir Path root) throws Exception {
        Path a = Files.createDirectory(root.resolve("a"));
        Path b = Files.createDirectory(root.resolve("b"));
        Path c = Files.createDirectory(root.resolve("c"));
        Path original = Files.writeString(a.resolve("test.json"), "{}");
        Files.createLink(b.resolve("test.json"), original);
        Files.writeString(c.resolve("test.json"), "{}");
        assertThrows(IllegalArgumentException.class,
            () -> HeldOutRunSeparation.requireDistinct(a, b, c, List.of("test.json")));
    }

    @Test
    void verifierRejectsOnePhysicalRunBeforeReadingArtifacts(@TempDir Path root) throws Exception {
        Path run = Files.createDirectory(root.resolve("run"));
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
            () -> TargetFreeHeldOutContainerReproductionVerifier.verify(
                "0123456789abcdef0123456789abcdef01234567", root,
                run, run, run, root.resolve("unused-dockerfile"), root.resolve("unused-id"),
                "linux/amd64", root.resolve("unused-schema")));
        assertTrue(failure.getMessage().contains("share a physical directory"));
    }
}
