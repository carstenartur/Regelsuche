package de.regelsuche.benchmarks;

import static de.regelsuche.benchmarks.BenchmarkTiming.Scope.CURRENT_THREAD;
import static de.regelsuche.benchmarks.BenchmarkTiming.Scope.PROCESS;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.benchmarks.BenchmarkTiming.Counters;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class BenchmarkTimingTest {
    private static final Counters START = new Counters(0, 0, 0, 0, 0, 0, 0);

    @Test
    void shortAndInconsistentUserReadingsDoNotCreateSyntheticSystemTime() {
        for (long cpu : new long[]{1_000_000, 110_000_000}) {
            var end = new Counters(cpu, cpu, cpu + 4_000_000, -1, 0, 0, 0);
            var result = BenchmarkTiming.difference(CURRENT_THREAD, cpu, START, end);
            assertNull(result.threadUserNanos());
            assertNull(result.linuxThreadSystemNanos());
        }
        var end = new Counters(99_999_999, 0, 50_000_000, 200, 1, 2, 3);
        var shortWindow = BenchmarkTiming.difference(CURRENT_THREAD, 500_000_000, START, end);
        assertNull(shortWindow.threadUserNanos());
        assertEquals(200L, shortWindow.linuxThreadSystemNanos());
    }

    @Test
    void independentSourcesAndUnavailableCounters() {
        var before = new Counters(100, -1, 10, 4, 25, 1, 2);
        var after = new Counters(100_000_100, 50, 80_000_010, 9, 20, 2, 4);
        var measured = BenchmarkTiming.difference(CURRENT_THREAD, 110_000_000, before, after);
        assertEquals(80_000_000L, measured.threadUserNanos());
        assertEquals(5L, measured.linuxThreadSystemNanos());
        assertNull(measured.processCpuNanos());
        assertNull(measured.compilationMillis());
        assertEquals(1L, measured.collections());
        assertEquals(2L, measured.collectionMillis());
    }

    @Test
    void parallelProcessCanExceedWallTimeAndDoesNotReadCallerClock() {
        var end = new Counters(130, 180, 90, 0, 0, 0, 0);
        var result = BenchmarkTiming.difference(PROCESS, 100, START, end);
        assertEquals(180L, result.processCpuNanos());
        var calls = new AtomicInteger();
        var observed = BenchmarkTiming.measure(PROCESS, calls::incrementAndGet, () -> fail("caller only"));
        assertEquals(1, calls.get());
        assertNull(observed.threadCpuNanos());
        assertNull(observed.linuxThreadSystemNanos());
        assertTrue(observed.elapsedNanos() >= 0);
    }

    @Test
    void virtualThreadDoesNotClaimItsCarrierTime() throws InterruptedException {
        var ref = new AtomicReference<BenchmarkTiming.Result>();
        Thread.startVirtualThread(() -> ref.set(BenchmarkTiming.measure(CURRENT_THREAD, () -> {},
                () -> fail("carrier only")))).join();
        assertNull(ref.get().threadCpuNanos());
        assertNull(ref.get().threadUserNanos());
    }

    @Test
    void exceptionsArePreserved() {
        var failure = new IllegalStateException();
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> BenchmarkTiming.measure(PROCESS, () -> { throw failure; })));
    }
}
