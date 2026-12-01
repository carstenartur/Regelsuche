package de.regelsuche.web;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.discovery.representation.RepresentationDiscoveryRunWorkspace;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NativeSearchOperationsTest {
    @TempDir Path root;
    private static final String REVISION = "a".repeat(40);

    @Test void unavailableSourceRevisionPreventsAdmissionBeforeCreatingAnOperation() throws Exception {
        try (var service = new NativeSearchOperations(root.resolve("runs"), () -> "")) {
            assertThrows(IllegalStateException.class, () -> service.start("x + 0", "small"));
            assertTrue(service.ids().isEmpty());
            assertFalse(Files.exists(root.resolve("runs-operations")));
        }
    }

    @Test void nativeCompletionPublishesTheActualImmutableWorkspaceAndTerminalCounters() throws Exception {
        Path runs = root.resolve("runs");
        String id;
        try (var service = new NativeSearchOperations(runs, () -> REVISION)) {
            var started = service.start("x + 0", "small");
            id = started.operationId();
            var terminal = service.await(id, 20, TimeUnit.SECONDS);
            assertEquals("COMPLETED", terminal.status(), terminal::toString);
            assertTrue(terminal.progress().visited() > 0);
            assertTrue(terminal.progress().generated() >= 1);
            var run = RepresentationDiscoveryRunWorkspace.findRetained(runs,terminal.workspaceRunId()).orElseThrow();
            assertEquals("x + 0",run.input().displayText());
            var artifact = de.regelsuche.discovery.representation.TargetFreeSearchExecution.fromCanonicalBytes(run,
                de.regelsuche.discovery.representation.TargetFreeSearchArtifactStore.read(runs, run).orElseThrow()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            assertEquals(artifact.content().work().generatedTransformations(), terminal.progress().generated());
            assertEquals(artifact.content().states().size(), terminal.progress().visited());
            assertEquals(terminal,service.cancel(id));
        }
        try (var reopened = new NativeSearchOperations(runs, () -> REVISION)) {
            assertEquals("COMPLETED",reopened.find(id).orElseThrow().status());
        }
    }

    @Test void rejectsInvalidPremisesBeforeAdmissionAndPreservesCanonicalContextAcrossCompletionAndReload() throws Exception {
        Path runs = root.resolve("runs");
        String id;
        try (var service = new NativeSearchOperations(runs, () -> REVISION)) {
            assertThrows(IllegalArgumentException.class, () -> service.start("x + 0", "small", false, List.of(" ")));
            assertThrows(IllegalArgumentException.class, () -> service.start("x + 0", "small", false,
                java.util.Collections.nCopies(17, "x != 0")));
            assertThrows(IllegalArgumentException.class, () -> service.start("x + 0", "small", false,
                List.of("x".repeat(252) + "!=0")));
            assertTrue(service.ids().isEmpty());
            assertFalse(Files.exists(root.resolve("runs-operations")));
            var started = service.start("x+0", "small", true, List.of("x≠0", "x != 0"));
            id = started.operationId();
            assertEquals(List.of("x != 0"), started.assumptions());
            assertEquals(started.assumptions(), service.find(id).orElseThrow().assumptions());
            service.control(id, "resume");
            var terminal = service.await(id, 20, TimeUnit.SECONDS);
            assertEquals("COMPLETED", terminal.status(), terminal::toString);
            assertEquals(started.assumptions(), terminal.assumptions());
            var run = RepresentationDiscoveryRunWorkspace.findRetained(runs, terminal.workspaceRunId()).orElseThrow();
            assertEquals("x + 0", run.input().displayText());
            assertEquals(started.assumptions(), run.input().assumptions());
            var artifact = de.regelsuche.discovery.representation.TargetFreeSearchExecution.fromCanonicalBytes(run,
                de.regelsuche.discovery.representation.TargetFreeSearchArtifactStore.read(runs, run).orElseThrow()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            assertEquals(artifact, artifact.replay().artifact());
        }
        try (var reopened = new NativeSearchOperations(runs, () -> REVISION)) {
            assertEquals(List.of("x != 0"), reopened.find(id).orElseThrow().assumptions());
        }
    }

    @Test void foreignPremiseResultCannotPublishACompletedWorkspace() throws Exception {
        Path runs = root.resolve("runs");
        try (var service = new NativeSearchOperations(runs, () -> REVISION, (source,budget,revision,assumptions,observer) -> {
            assertEquals(List.of("x != 0"), assumptions);
            return de.regelsuche.discovery.representation.TargetFreeRepresentationDiscoveryRun.runTargetFree(
                source,budget,revision,List.of("x = 0"),observer);
        })) {
            var started = service.start("x + 0", "small", false, List.of("x != 0"));
            var terminal = service.await(started.operationId(), 20, TimeUnit.SECONDS);
            assertEquals("FAILED", terminal.status(), terminal::toString);
            assertEquals("IllegalStateException", terminal.terminalReason());
            assertEquals(List.of("x != 0"), terminal.assumptions());
            assertNull(terminal.workspaceRunId());
            assertFalse(Files.exists(runs), "a foreign-context result must not create a retained workspace");
            assertEquals(terminal, service.find(started.operationId()).orElseThrow());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"source", "budget", "revision"})
    void foreignExecutionCannotPublishACompletedWorkspace(String changedField) throws Exception {
        Path runs = root.resolve("runs");
        try (var service = new NativeSearchOperations(runs, () -> REVISION, (source,budget,revision,assumptions,observer) ->
                de.regelsuche.discovery.representation.TargetFreeRepresentationDiscoveryRun.runTargetFree(
                    "source".equals(changedField) ? "y + 0" : source,
                    "budget".equals(changedField) ? new de.regelsuche.search.SearchHeuristic(2,11,1,1,8,8) : budget,
                    "revision".equals(changedField) ? "b".repeat(40) : revision, assumptions, observer))) {
            var started = service.start("x + 0", "small", false, List.of("x != 0"));
            var terminal = service.await(started.operationId(), 20, TimeUnit.SECONDS);
            assertEquals("FAILED", terminal.status(), terminal::toString);
            assertEquals("IllegalStateException", terminal.terminalReason());
            assertEquals(started.source(), terminal.source());
            assertEquals(started.budget(), terminal.budget());
            assertEquals(started.repositoryRevision(), terminal.repositoryRevision());
            assertEquals(started.assumptions(), terminal.assumptions());
            assertNull(terminal.workspaceRunId());
            assertFalse(Files.exists(runs), "a foreign execution must not create a retained workspace");
            assertEquals(terminal, service.find(started.operationId()).orElseThrow());
        }
    }

    @Test void restartRecoversLostWorkerAndRejectsTamperedTerminalRecord() throws Exception {
        var runs = root.resolve("runs");
        var store = new NativeSearchOperationStore(runs);
        var id = java.util.UUID.randomUUID().toString();
        var paused = new NativeSearchOperation(id, "x + 0", "small", new de.regelsuche.search.SearchHeuristic(2,12,1,1,8,8),
            REVISION, "PAUSED", "", null, NativeSearchOperation.Progress.initial());
        var lease = store.tryLease();
        try {
            store.save(paused);
            // Empty historical v1 receipts retain their original field set.
            assertFalse(Files.readString(root.resolve("runs-operations").resolve(id + ".json")).contains("\"assumptions\""));
            assertEquals(List.of(), store.find(id).orElseThrow().assumptions());
            try (var observer = new NativeSearchOperations(runs, () -> REVISION)) {
                assertEquals("PAUSED", observer.find(id).orElseThrow().status());
                assertThrows(IllegalStateException.class, () -> observer.cancel(id));
            }
        } finally { NativeSearchOperationStore.release(lease); }
        try (var recovered = new NativeSearchOperations(runs, () -> REVISION)) {
            var receipt = recovered.find(id).orElseThrow();
            assertEquals("INTERRUPTED", receipt.status());
            assertEquals("WORKER_LEASE_ENDED", receipt.terminalReason());
            var file = root.resolve("runs-operations").resolve(id + ".json");
            Files.writeString(file, Files.readString(file).replace("WORKER_LEASE_ENDED", "COMPLETED"));
            assertThrows(java.io.IOException.class, () -> recovered.find(id));
        }
    }

    @Test void hostShutdownAndRunnerFailureRetainTheirOwnTerminalReason() throws Exception {
        Path runs = root.resolve("runs");
        var paused = new NativeSearchOperations(runs, () -> REVISION);
        var started = paused.start("x", "small", true);
        paused.close();
        // Read storage directly: close itself must provide the durability boundary.
        var stopped = new NativeSearchOperationStore(runs).find(started.operationId()).orElseThrow();
        assertEquals("INTERRUPTED", stopped.status());
        assertEquals("HOST_STOP", stopped.terminalReason());
        assertNull(stopped.workspaceRunId());
        // No separate await is needed before reopening the workspace.
        var releasedLease = new NativeSearchOperationStore(runs).tryLease();
        assertNotNull(releasedLease, "close must not return while the old worker owns the file lease");
        NativeSearchOperationStore.release(releasedLease);
        try (var failed = new NativeSearchOperations(runs, () -> REVISION, (source,budget,revision,assumptions,events) -> {
            throw new java.io.IOException("worker unavailable");
        })) {
            var attempt = failed.start("x", "small");
            var terminal = failed.await(attempt.operationId(), 10, TimeUnit.SECONDS);
            assertEquals("FAILED", terminal.status());
            assertEquals("IOException", terminal.terminalReason());
            assertNull(terminal.workspaceRunId());
        }
    }

    @Test void closeWaitsForActiveWorkerAndReleasesItsStorageLease() throws Exception {
        Path runs = root.resolve("runs");
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var closeEntered = new CountDownLatch(1);
        var service = new NativeSearchOperations(runs, () -> REVISION, (source,budget,revision,assumptions,observer) -> {
            entered.countDown();
            release.await(10, TimeUnit.SECONDS);
            return de.regelsuche.discovery.representation.TargetFreeRepresentationDiscoveryRun.runTargetFree(
                source,budget,revision,assumptions,observer);
        });
        try (var closer = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            try {
                var started = service.start("x + 0", "small");
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                var closed = closer.submit(() -> {
                    closeEntered.countDown();
                    service.close();
                });
                assertTrue(closeEntered.await(5, TimeUnit.SECONDS));
                assertThrows(java.util.concurrent.TimeoutException.class, () -> closed.get(100, TimeUnit.MILLISECONDS),
                    "close must not return while the runner can still write");
                release.countDown();
                closed.get(20, TimeUnit.SECONDS);
                var store = new NativeSearchOperationStore(runs);
                var terminal = store.find(started.operationId()).orElseThrow();
                assertEquals("INTERRUPTED", terminal.status());
                assertEquals("HOST_STOP", terminal.terminalReason());
                var lease = store.tryLease();
                assertNotNull(lease);
                NativeSearchOperationStore.release(lease);
            } finally { release.countDown(); }
        } finally { service.close(); }
    }

    @Test void cancellationRemainsAuditableAndNeverCreatesACompletedCandidateRun() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var service = new NativeSearchOperations(root.resolve("runs"), () -> REVISION, (source,budget,revision,assumptions,observer) -> {
            entered.countDown();
            release.await(10,TimeUnit.SECONDS);
            return de.regelsuche.discovery.representation.TargetFreeRepresentationDiscoveryRun.runTargetFree(source,budget,revision,assumptions,observer);
        })) {
            var started = service.start("(x + 0) * 1", "small");
            assertTrue(entered.await(5,TimeUnit.SECONDS));
            assertThrows(IllegalStateException.class, () -> service.start("x","small"));
            assertEquals("CANCELLING",service.cancel(started.operationId()).status());
            release.countDown();
            var end = service.await(started.operationId(),20,TimeUnit.SECONDS);
            assertEquals("CANCELLED",end.status());
            assertNull(end.workspaceRunId());
            assertEquals("OPERATOR_STOP",end.terminalReason());
            assertEquals(end,service.find(started.operationId()).orElseThrow());
        } finally { release.countDown(); }
    }
}
