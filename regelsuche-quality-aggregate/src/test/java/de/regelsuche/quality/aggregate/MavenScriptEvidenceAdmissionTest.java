package de.regelsuche.quality.aggregate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.Map;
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
    void finiteSequenceReplayRequiresBothCurrentMatchingFilesAndNoExtras(@TempDir Path root) throws Exception {
        assertFreshReplayPair(root, MavenScriptEvidenceIT.FINITE_SEQUENCE_REPLAY, MavenScriptEvidenceIT::finiteSequenceSnapshot);
    }

    @Test
    void linearRecurrenceReplayRequiresBothCurrentMatchingFilesAndNoExtras(@TempDir Path root) throws Exception {
        assertFreshReplayPair(root, MavenScriptEvidenceIT.LINEAR_RECURRENCE_REPLAY, MavenScriptEvidenceIT::linearRecurrenceSnapshot);
    }

    @Test
    void rationalAssumptionReplayRequiresBothCurrentMatchingFilesAndNoExtras(@TempDir Path root) throws Exception {
        assertFreshReplayPair(root, MavenScriptEvidenceIT.RATIONAL_ASSUMPTION_REPLAY, MavenScriptEvidenceIT::rationalAssumptionSnapshot);
    }

    @FunctionalInterface
    private interface Snapshot {
        Map<String, String> read(Path root, Instant start) throws Exception;
    }

    private static void assertFreshReplayPair(Path root, String relative, Snapshot snapshot) throws Exception {
        Path replay = root.resolve(relative);
        Path first = replay.resolve("first/run.json");
        Path second = replay.resolve("second/run.json");
        Files.createDirectories(first.getParent());
        Files.createDirectories(second.getParent());
        Files.writeString(first, "{}");
        assertThrows(IOException.class, () -> snapshot.read(root, Instant.EPOCH));
        Files.writeString(second, "{\"different\":true}");
        assertThrows(IOException.class, () -> snapshot.read(root, Instant.EPOCH));
        Files.writeString(second, "{}");
        assertEquals(2, snapshot.read(root, Instant.EPOCH).size());
        Path extra = Files.writeString(replay.resolve("extra.json"), "{}");
        assertThrows(IOException.class, () -> snapshot.read(root, Instant.EPOCH));
        Files.delete(extra);
        Files.setLastModifiedTime(second, FileTime.from(Instant.EPOCH));
        assertThrows(IOException.class, () -> snapshot.read(root, Instant.EPOCH.plusSeconds(1)));
    }

    @Test
    void domainQualificationReplayRequiresDistinctCompleteByteIdenticalTrees(@TempDir Path root)
            throws Exception {
        Path first = Files.createDirectory(root.resolve("first"));
        Path second = Files.createDirectory(root.resolve("second"));
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(first, second));
        Path a = Files.write(first.resolve("report"), new byte[] {0, 1, -1});
        Path b = Files.write(second.resolve("report"), new byte[] {0, 1, -1});
        Files.createDirectory(first.resolve("empty"));
        Files.createDirectory(second.resolve("empty"));
        assertEquals(1, MavenDomainQualificationReplay.requireIdentical(first, second));
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(first, first));
        Files.write(b, new byte[] {0, 1, 1});
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(first, second));
        Files.delete(b);
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(first, second));
        Files.copy(a, b);
        Path extra = Files.createDirectory(second.resolve("extra"));
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(first, second));
        Files.delete(extra);
        Files.delete(b);
        Files.createDirectory(b);
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(first, second));
        Files.delete(b);
        Files.createSymbolicLink(b, a);
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(first, second));
        Path alias = Files.createSymbolicLink(root.resolve("alias"), first);
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(alias, first));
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
