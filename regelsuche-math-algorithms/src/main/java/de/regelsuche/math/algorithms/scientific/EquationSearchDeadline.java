package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Explicit, thread-confined wall-clock allowance shared by one invocation or sequential folds.
 * Checks occur between candidate families and inside the common formula fitting ledger.
 * A running family, caller callback, data preparation and final validation are cooperative:
 * this is not a hard process deadline. Completed candidates are still independently validated.
 * Callers must reserve time for those operations, startup, transport and export, and retain
 * any external hard limit. This runtime control is separate from deterministic search settings.
 */
public final class EquationSearchDeadline {
    private final long maximumNanos;
    private final LongSupplier clock;
    private final long started;
    private EquationSearchDiagnostics.Termination termination = EquationSearchDiagnostics.Termination.COMPLETED;

    private EquationSearchDeadline() {
        maximumNanos = -1;
        clock = () -> 0;
        started = 0;
    }

    EquationSearchDeadline(long milliseconds, LongSupplier clock) {
        if (milliseconds < 0 || milliseconds > 3_600_000) {
            throw new IllegalArgumentException("search milliseconds must be 0 to 3600000");
        }
        maximumNanos = milliseconds * 1_000_000L;
        this.clock = Objects.requireNonNull(clock, "clock");
        started = clock.getAsLong();
    }

    /** Starts the allowance now; zero requests only the validated fitting-fold mean. */
    public static EquationSearchDeadline afterMillis(long milliseconds) {
        return new EquationSearchDeadline(milliseconds, System::nanoTime);
    }

    /** Preserves the existing full-portfolio contract, including its legacy interruption behavior. */
    public static EquationSearchDeadline unlimited() { return new EquationSearchDeadline(); }

    public boolean limited() { return maximumNanos >= 0; }

    /** Last observed stop reason. Reading it does not start, extend or resample the allowance. */
    public EquationSearchDiagnostics.Termination termination() { return termination; }

    boolean stopRequested() {
        if (!limited()) return false;
        if (termination != EquationSearchDiagnostics.Termination.COMPLETED) return true;
        if (Thread.currentThread().isInterrupted()) termination = EquationSearchDiagnostics.Termination.CANCELLED;
        else if (clock.getAsLong() - started >= maximumNanos) termination = EquationSearchDiagnostics.Termination.TIME_LIMIT;
        return termination != EquationSearchDiagnostics.Termination.COMPLETED;
    }
}
