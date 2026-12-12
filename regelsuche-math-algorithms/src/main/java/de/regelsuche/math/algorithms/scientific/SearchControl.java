package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.util.function.LongSupplier;

/** Thread-confined controller for additional work; never consumes or clears an interrupt. */
final class SearchControl {
    private final EquationSearchBudget budget;
    private final LongSupplier clock;
    private final EquationSearchDeadline deadline;
    private final long started;
    private int refits;
    private EquationSearchDiagnostics.Termination termination = EquationSearchDiagnostics.Termination.COMPLETED;

    SearchControl(EquationSearchBudget budget) {
        this(budget, System::nanoTime, EquationSearchDeadline.unlimited());
    }

    SearchControl(EquationSearchBudget budget, EquationSearchDeadline deadline) {
        this(budget, System::nanoTime, deadline);
    }

    SearchControl(EquationSearchBudget budget, LongSupplier clock) {
        this(budget, clock, EquationSearchDeadline.unlimited());
    }

    private SearchControl(EquationSearchBudget budget, LongSupplier clock, EquationSearchDeadline deadline) {
        this.budget = Objects.requireNonNull(budget, "budget");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.deadline = Objects.requireNonNull(deadline, "deadline");
        started = clock.getAsLong();
    }

    boolean stopped() {
        if (termination != EquationSearchDiagnostics.Termination.COMPLETED) return true;
        if (deadline.stopRequested()) {
            termination = deadline.termination();
        } else if (Thread.currentThread().isInterrupted()) {
            termination = EquationSearchDiagnostics.Termination.CANCELLED;
        } else if (clock.getAsLong() - started >= budget.maxMillis() * 1_000_000L) {
            termination = EquationSearchDiagnostics.Termination.TIME_LIMIT;
        } else if (budget.maxRefits() == 0) {
            termination = EquationSearchDiagnostics.Termination.REFIT_LIMIT;
        }
        return termination != EquationSearchDiagnostics.Termination.COMPLETED;
    }

    boolean tryRefit() {
        if (!canStartRefits(1)) return false;
        refits++;
        return true;
    }

    /** Check a complete pilot without consuming its individual, subsequently counted fits. */
    boolean canStartRefits(int needed) {
        if (stopped()) return false;
        if (needed > remainingRefits()) {
            termination = EquationSearchDiagnostics.Termination.REFIT_LIMIT;
            return false;
        }
        return true;
    }

    int maxCoordinates() { return budget.maxCoordinates(); }
    int maxLevels() { return budget.maxLevels(); }
    int refits() { return refits; }
    int remainingRefits() { return budget.maxRefits() - refits; }

    EquationSearchDiagnostics.Termination termination() {
        stopped();
        return termination;
    }
}
