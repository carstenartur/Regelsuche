package de.regelsuche.benchmarks;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Objects;
import java.util.function.LongSupplier;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.Timespan;

/** Aggregate diagnostics only. Timed inner loops keep their own nanoTime deadlines. */
public final class BenchmarkTiming {
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
    // Policy for aggregated observations, not a guarantee of clock accuracy.
    static final long MIN_USER_CPU_NANOS = 100_000_000L;

    private BenchmarkTiming() {}

    public enum Scope { CURRENT_THREAD, PROCESS }

    /** Null denotes missing, invalid or deliberately suppressed counters. */
    public record Result(Scope scope, long elapsedNanos, Long threadCpuNanos, Long processCpuNanos,
                         Long threadUserNanos, Long linuxThreadSystemNanos,
                         Long compilationMillis, Long collections, Long collectionMillis) {}

    record Counters(long thread, long process, long user, long system, long jit, long gc, long gcMillis) {}

    @Name("de.regelsuche.BenchmarkWindow")
    @Label("Regelsuche benchmark window")
    static final class Window extends Event {
        String scope;
        @Timespan(Timespan.NANOSECONDS) long elapsed;
    }

    /** Run on the caller. A parallel workload must join all workers before it returns. */
    public static Result measure(Scope scope, Runnable workload) {
        return measure(scope, workload, () -> -1L);
    }

    /** The optional Linux probe returns cumulative RUSAGE_THREAD system nanoseconds or -1. */
    public static Result measure(Scope scope, Runnable workload, LongSupplier linuxSystemClock) {
        Objects.requireNonNull(scope);
        Objects.requireNonNull(workload);
        Objects.requireNonNull(linuxSystemClock);
        var event = new Window();
        event.scope = scope.name();
        var before = read(scope, linuxSystemClock);
        event.begin();
        long start = System.nanoTime();
        workload.run();
        long elapsed = System.nanoTime() - start;
        event.end();
        var after = read(scope, linuxSystemClock);
        event.elapsed = elapsed;
        event.commit();
        return difference(scope, elapsed, before, after);
    }

    private static Counters read(Scope scope, LongSupplier linuxSystemClock) {
        var compiler = ManagementFactory.getCompilationMXBean();
        long jit = compiler != null && compiler.isCompilationTimeMonitoringSupported()
                ? compiler.getTotalCompilationTime() : -1;
        var collectors = ManagementFactory.getGarbageCollectorMXBeans();
        long count = collectors.isEmpty() ? -1 : 0;
        long millis = count;
        for (var collector : collectors) {
            long c = collector.getCollectionCount();
            long t = collector.getCollectionTime();
            count = c < 0 || count < 0 ? -1 : count + c;
            millis = t < 0 || millis < 0 ? -1 : millis + t;
        }
        long process = ManagementFactory.getOperatingSystemMXBean()
                instanceof com.sun.management.OperatingSystemMXBean os ? os.getProcessCpuTime() : -1;
        boolean single = scope == Scope.CURRENT_THREAD && !Thread.currentThread().isVirtual();
        boolean enabled = single && THREADS.isCurrentThreadCpuTimeSupported() && THREADS.isThreadCpuTimeEnabled();
        return new Counters(enabled ? THREADS.getCurrentThreadCpuTime() : -1, process,
                enabled ? THREADS.getCurrentThreadUserTime() : -1,
                single ? linuxSystemClock.getAsLong() : -1, jit, count, millis);
    }

    private static Long delta(long start, long end) {
        return start < 0 || end < start ? null : Long.valueOf(end - start);
    }

    static Result difference(Scope scope, long elapsed, Counters a, Counters b) {
        boolean single = scope == Scope.CURRENT_THREAD;
        Long thread = single ? delta(a.thread, b.thread) : null;
        Long user = delta(a.user, b.user);
        if (thread == null || thread < MIN_USER_CPU_NANOS || user == null || user > thread) {
            user = null;
        }
        return new Result(scope, elapsed, thread, delta(a.process, b.process), user,
                single ? delta(a.system, b.system) : null, delta(a.jit, b.jit),
                delta(a.gc, b.gc), delta(a.gcMillis, b.gcMillis));
    }
}
