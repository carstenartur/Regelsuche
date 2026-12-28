package de.regelsuche.quality.aggregate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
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

    @Test
    @EnabledOnOs(OS.LINUX)
    void pairedReplayAdmissionsRejectHardLinkedRuns(@TempDir Path root) throws Exception {
        assertIndependentReplayPair(root, MavenScriptEvidenceIT.FINITE_SEQUENCE_REPLAY,
            MavenScriptEvidenceIT::finiteSequenceSnapshot);
        assertIndependentReplayPair(root, MavenScriptEvidenceIT.LINEAR_RECURRENCE_REPLAY,
            MavenScriptEvidenceIT::linearRecurrenceSnapshot);
        assertIndependentReplayPair(root, MavenScriptEvidenceIT.RATIONAL_ASSUMPTION_REPLAY,
            MavenScriptEvidenceIT::rationalAssumptionSnapshot);
    }

    private static void assertIndependentReplayPair(Path root, String relative, Snapshot snapshot) throws Exception {
        Path first = root.resolve(relative).resolve("first/run.json");
        Path second = root.resolve(relative).resolve("second/run.json");
        Files.createDirectories(first.getParent());
        Files.createDirectories(second.getParent());
        Files.writeString(first, "{}");
        Files.copy(first, second);
        assertEquals(2, snapshot.read(root, Instant.EPOCH).size());

        Files.delete(second);
        Files.createLink(second, first);
        assertTrue(Files.isSameFile(first, second));
        IOException failure = assertThrows(IOException.class, () -> snapshot.read(root, Instant.EPOCH));
        assertTrue(failure.getMessage().contains("share a physical file"));

        Files.delete(second);
        Files.copy(first, second);
        assertEquals(2, snapshot.read(root, Instant.EPOCH).size());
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
    void domainQualificationReplayRejectsHardLinkedReportsAcrossTrees(@TempDir Path root)
            throws Exception {
        Path first = Files.createDirectory(root.resolve("first"));
        Path second = Files.createDirectory(root.resolve("second"));
        Path report = Files.writeString(first.resolve("report"), "same content");
        Path other = Files.copy(report, first.resolve("other"));
        Path secondReport = Files.copy(report, second.resolve("report"));
        Path secondOther = Files.copy(other, second.resolve("other"));
        assertEquals(2, MavenDomainQualificationReplay.requireIdentical(first, second));

        Files.delete(secondReport);
        Files.createLink(secondReport, report);
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(first, second));

        Files.delete(secondReport);
        Files.copy(report, secondReport);
        Files.delete(secondOther);
        Files.createLink(secondOther, report);
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.requireIdentical(first, second));
    }

    @Test
    void domainQualificationGeneratorsRunInFreshProcesses(@TempDir Path root) throws Exception {
        Path first = root.resolve("first");
        Path second = root.resolve("second");
        Path firstLog = root.resolve("first.log");
        Path secondLog = root.resolve("second.log");
        Duration timeout = Duration.ofSeconds(30);
        MavenDomainQualificationReplay.generate(ReplayProbe.class, first, firstLog, timeout);
        MavenDomainQualificationReplay.generate(ReplayProbe.class, second, secondLog, timeout);
        assertEquals("1", Files.readString(first.resolve("report")));
        assertEquals("1", Files.readString(second.resolve("report")));
        assertEquals(1, MavenDomainQualificationReplay.requireIdentical(first, second));
        long firstPid = Long.parseLong(Files.readString(firstLog).trim());
        long secondPid = Long.parseLong(Files.readString(secondLog).trim());
        assertNotEquals(firstPid, secondPid);
        assertNotEquals(ProcessHandle.current().pid(), firstPid);
        assertNotEquals(ProcessHandle.current().pid(), secondPid);
        assertEquals(0, ReplayProbe.invocations);
    }

    @Test
    void domainQualificationGeneratorRejectsStalePathsAndFailedOrTimedOutProcesses(@TempDir Path root)
            throws Exception {
        Path first = Files.createDirectory(root.resolve("first"));
        Path log = Files.createFile(root.resolve("first.log"));
        Duration timeout = Duration.ofSeconds(30);
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.generate(
            ReplayProbe.class, first, root.resolve("unused.log"), timeout));
        assertThrows(IOException.class, () -> MavenDomainQualificationReplay.generate(
            ReplayProbe.class, root.resolve("stale"), log, timeout));
        Path failureLog = root.resolve("failure.log");
        IOException failed = assertThrows(IOException.class, () -> MavenDomainQualificationReplay.generate(
            ReplayProbe.class, root.resolve("fail"), failureLog, timeout));
        assertTrue(failed.getMessage().contains("failed"));
        assertTrue(Files.readString(failureLog).contains("probe failure"));
        IOException timedOut = assertThrows(IOException.class, () -> MavenDomainQualificationReplay.generate(
            ReplayProbe.class, root.resolve("timeout"), root.resolve("timeout.log"), Duration.ofMillis(300)));
        assertTrue(timedOut.getMessage().contains("timed out"));
        assertEquals(false, Files.exists(root.resolve("timeout/report")));
    }

    public static final class ReplayProbe {
        private static int invocations;

        public static void main(String[] args) throws Exception {
            Path output = Path.of(args[0]);
            System.out.println(ProcessHandle.current().pid());
            if (output.getFileName().toString().equals("fail")) throw new IllegalStateException("probe failure");
            if (output.getFileName().toString().equals("timeout")) Thread.sleep(60_000);
            Files.writeString(output.resolve("report"), Integer.toString(++invocations));
        }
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
