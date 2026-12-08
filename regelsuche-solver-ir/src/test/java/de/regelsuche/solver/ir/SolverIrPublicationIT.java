package de.regelsuche.solver.ir;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SolverIrPublicationIT {
    @TempDir Path temporary;

    @Test
    void publishesOrReplaysTwelveCanonicalFiles() throws Exception {
        Path reference = temporary.resolve("reference");
        SolverIrExampleMain.main(new String[] {reference.toString()});
        String retained = System.getProperty("regelsuche.solverIr.compareArchive");
        if (retained != null) {
            SolverIrArchive.assertMatches(reference, Path.of(retained));
            return;
        }

        Path destination = Path.of(System.getProperty("regelsuche.solverIr.outputDirectory")).toAbsolutePath();
        if (!Files.exists(destination, NOFOLLOW_LINKS)) {
            Files.createDirectories(destination.getParent());
            Path staged = Files.createTempDirectory(destination.getParent(), ".solver-ir-");
            try {
                SolverIrExampleMain.main(new String[] {staged.toString()});
                SolverIrArchive.assertMatches(reference, staged);
                try {
                    Files.move(staged, destination);
                } catch (FileAlreadyExistsException | DirectoryNotEmptyException concurrentPublication) {
                    // The other publisher's complete output must pass the same byte comparison below.
                }
            } finally {
                if (Files.exists(staged)) {
                    try (var paths = Files.walk(staged)) {
                        for (Path entry : paths.sorted(Comparator.reverseOrder()).toList()) {
                            Files.delete(entry);
                        }
                    }
                }
            }
        }
        SolverIrArchive.assertMatches(reference, destination);
    }

    @Test
    void rejectsChangedMissingAndAdditionalEvidence() throws Exception {
        Path reference = temporary.resolve("reference");
        Path archive = temporary.resolve("archive");
        SolverIrExampleMain.main(new String[] {reference.toString()});
        SolverIrExampleMain.main(new String[] {archive.toString()});
        Path manifest = archive.resolve("manifest.json");
        Files.writeString(manifest, "{}");
        assertThrows(AssertionError.class, () -> SolverIrArchive.assertMatches(reference, archive));
        Files.delete(manifest);
        assertThrows(AssertionError.class, () -> SolverIrArchive.assertMatches(reference, archive));
        Files.copy(reference.resolve("manifest.json"), manifest);
        Files.writeString(archive.resolve("extra.json"), "{}");
        assertThrows(AssertionError.class, () -> SolverIrArchive.assertMatches(reference, archive));
    }
}
