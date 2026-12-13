package de.regelsuche.quality.aggregate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MavenScriptEvidenceAdmissionTest {
    @Test
    void oldOrMissingEvidenceCannotBePromotedIntoCurrentVerification(@TempDir Path root) throws Exception {
        Instant start = Instant.parse("2026-12-13T00:00:00Z");
        Path relative = Path.of("module/build/reports/current");
        assertThrows(IOException.class, () -> MavenScriptEvidenceIT.freshSnapshot(root, relative, start));
        Path directory = Files.createDirectories(root.resolve(relative));
        assertThrows(IOException.class, () -> MavenScriptEvidenceIT.freshSnapshot(root, relative, start));
        Path report = Files.writeString(directory.resolve("report.json"), "{}");
        Files.setLastModifiedTime(report, FileTime.from(start.minusSeconds(1)));
        assertThrows(IOException.class, () -> MavenScriptEvidenceIT.freshSnapshot(root, relative, start));
        Files.setLastModifiedTime(report, FileTime.from(start.plusSeconds(1)));
        assertEquals(1, MavenScriptEvidenceIT.freshSnapshot(root, relative, start).size());
        Files.writeString(report, "");
        assertThrows(IOException.class, () -> MavenScriptEvidenceIT.freshSnapshot(root, relative, start));
    }

    @Test
    void symlinkedEvidenceIsNeverFollowed(@TempDir Path root) throws Exception {
        Path actual = Files.createDirectories(root.resolve("actual"));
        Files.writeString(actual.resolve("report.json"), "{}");
        Files.createSymbolicLink(root.resolve("alias"), actual);
        assertThrows(IOException.class, () -> MavenScriptEvidenceIT.freshSnapshot(root, Path.of("alias"), Instant.EPOCH));
        assertThrows(IOException.class, () -> MavenScriptEvidenceIT.freshDirectory(root.resolve("alias")));
        assertEquals("{}", Files.readString(actual.resolve("report.json")));
    }
}
