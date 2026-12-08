package de.regelsuche.solver.ir;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

final class SolverIrArchive {
    private static final Set<String> FILES = Set.of(
        "obligation.json", "assumption-obligation.json", "manifest.json",
        "regelsuche-search-result.json", "polynomial-normal-form-result.json", "unsupported-result.json",
        "regelsuche-search-translation.json", "polynomial-normal-form-translation.json", "unsupported-translation.json",
        "regelsuche-search-execution.json", "polynomial-normal-form-execution.json", "unsupported-execution.json");

    private SolverIrArchive() {}

    static void assertMatches(Path reference, Path archive) throws IOException {
        assertContents(reference);
        assertContents(archive);
        for (String name : FILES) {
            assertEquals(-1L, Files.mismatch(reference.resolve(name), archive.resolve(name)),
                "Solver IR file differs: " + name);
        }
    }

    private static void assertContents(Path directory) throws IOException {
        assertTrue(Files.isDirectory(directory, NOFOLLOW_LINKS), "Expected Solver IR directory: " + directory);
        try (var entries = Files.list(directory)) {
            assertEquals(FILES, entries.map(path -> path.getFileName().toString()).collect(Collectors.toSet()),
                "Unexpected Solver IR file inventory at " + directory);
        }
        for (String name : FILES) {
            assertTrue(Files.isRegularFile(directory.resolve(name), NOFOLLOW_LINKS),
                "Expected regular Solver IR file: " + name);
        }
    }
}
