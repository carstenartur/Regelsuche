package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

/**
 * Cooperative wall or CPU allowance shared by one invocation or sequential folds.
 * Checks occur between candidate families, inside the common formula fitting ledger and
 * around optional post-search work. A running family, caller callback, data preparation
 * and mandatory validation of completed candidates are cooperative:
 * this is not a hard process deadline. Completed candidates are still independently validated.
 * Callers must reserve time for those operations, startup, transport and export, and retain
 * any external hard limit. This runtime control is separate from deterministic search settings.
 */
public final class EquationSearchDeadline {
    // Browser fits use deadlines without ever loading the JVM management classes.
    // The installed probe reads the calling thread's current scope on every check.
    private static volatile BooleanSupplier allocationStop = () -> false;

    static void registerAllocationProbe(BooleanSupplier probe) {
        allocationStop = Objects.requireNonNull(probe);
    }

    private final long maximumNanos;
    private final LongSupplier clock;
    private final long started;
    private final EquationSearchDeadline concurrent;
    private final AtomicReference<EquationSearchDiagnostics.Termination> termination =
            new AtomicReference<>(EquationSearchDiagnostics.Termination.COMPLETED);

    private EquationSearchDeadline() {
        maximumNanos = -1;
        clock = () -> 0;
        started = 0;
        concurrent = null;
    }

    EquationSearchDeadline(long milliseconds, LongSupplier clock) {
        if (milliseconds < 0 || milliseconds > 3_600_000) {
            throw new IllegalArgumentException("search milliseconds must be 0 to 3600000");
        }
        maximumNanos = milliseconds * 1_000_000L;
        concurrent = null;
        this.clock = Objects.requireNonNull(clock, "clock");
        started = clock.getAsLong();
    }

    EquationSearchDeadline(long nanos, LongSupplier clock, EquationSearchDeadline concurrent) {
        if (nanos < 0) throw new IllegalArgumentException("negative time allowance");
        this.maximumNanos = nanos;
        this.clock = Objects.requireNonNull(clock);
        this.started = clock.getAsLong();
        this.concurrent = concurrent;
    }

    /** Starts the allowance now; zero requests only the validated fitting-fold mean. */
    public static EquationSearchDeadline afterMillis(long milliseconds) {
        return new EquationSearchDeadline(milliseconds, System::nanoTime);
    }

    /** Searches the full portfolio unless interrupted or explicitly cancelled. */
    public static EquationSearchDeadline unlimited() { return new EquationSearchDeadline(); }

    public boolean limited() { return maximumNanos >= 0; }

    /** Last observed stop reason. Reading it does not start, extend or resample the allowance. */
    public EquationSearchDiagnostics.Termination termination() { return termination.get(); }

    /** May be called from another thread; the first observed stop reason remains authoritative. */
    public void cancel() {
        stop(EquationSearchDiagnostics.Termination.CANCELLED);
    }

    /** Observes interruption without clearing it, including for an unlimited invocation. */
    public boolean stopRequested() {
        if (termination() != EquationSearchDiagnostics.Termination.COMPLETED) return true;
        if (Thread.currentThread().isInterrupted() || allocationStop.getAsBoolean()) cancel();
        else if (concurrent != null && concurrent.stopRequested()) stop(concurrent.termination());
        else if (limited() && clock.getAsLong() - started >= maximumNanos) {
            stop(EquationSearchDiagnostics.Termination.TIME_LIMIT);
        }
        return termination() != EquationSearchDiagnostics.Termination.COMPLETED;
    }

    /**
     * Remaining time for a cooperative consumer, zero after a stop and Long.MAX_VALUE
     * for an active unlimited invocation. Reading this value never starts a new allowance.
     */
    public long remainingNanos() {
        if (stopRequested()) return 0;
        if (!limited()) return Long.MAX_VALUE;
        long remaining = maximumNanos - (clock.getAsLong() - started);
        if (remaining <= 0) {
            stop(EquationSearchDiagnostics.Termination.TIME_LIMIT);
            return 0;
        }
        return concurrent == null ? remaining : Math.min(remaining, concurrent.remainingNanos());
    }

    private void stop(EquationSearchDiagnostics.Termination reason) {
        termination.compareAndSet(EquationSearchDiagnostics.Termination.COMPLETED, reason);
    }
}
