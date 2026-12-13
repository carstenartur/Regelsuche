package de.regelsuche.math.algorithms.scientific;

/** Invocation-local shared accounting and reservations; never exposed to provider callbacks. */
final class FormulaSearchWork {
    private final EquationCandidateBudget budget;
    private final long generationLimit;
    private final FormulaSearchWork shared;
    private final EquationSearchDeadline deadline;
    private long evaluations;
    private int candidates;
    private long reservedEvaluations;
    private long generationEvaluations;
    private long reservedGenerationEvaluations;
    private int reservedCandidates;
    private boolean exhausted;
    private boolean interactiveGrants;
    private boolean fixedReservations;

    FormulaSearchWork(EquationCandidateBudget budget) { this(EquationCandidateWorkBudget.from(budget)); }

    FormulaSearchWork(EquationCandidateWorkBudget budget) {
        this(budget, EquationSearchDeadline.unlimited());
    }

    FormulaSearchWork(EquationCandidateWorkBudget budget, EquationSearchDeadline deadline) {
        this(budget.fitting(), null, budget.maxGenerationEvaluations(), deadline);
    }

    private FormulaSearchWork(EquationCandidateBudget budget, FormulaSearchWork shared, long generationLimit,
                              EquationSearchDeadline deadline) {
        this.budget = budget;
        this.shared = shared;
        this.generationLimit = generationLimit;
        this.deadline = java.util.Objects.requireNonNull(deadline, "deadline");
    }

    /**
     * Reserve disjoint shares before executing any work. The parent records actual charges;
     * the child enforces its reservation. An unused share stays reserved for this invocation.
     */
    FormulaSearchWork reserve(int candidateShare, long evaluationShare) {
        return reserve(candidateShare, evaluationShare, 0);
    }

    FormulaSearchWork reserve(int candidateShare, long evaluationShare, long generationShare) {
        if (shared != null || interactiveGrants || candidates != 0 || evaluations != 0 || generationEvaluations != 0) {
            throw new IllegalStateException("reserve all shares before executing work");
        }
        if (candidateShare < 0 || evaluationShare < 0
                || candidateShare > budget.maxCandidates() - reservedCandidates
                || evaluationShare > budget.maxEvaluations() - reservedEvaluations || generationShare < 0
                || generationShare > generationLimit - reservedGenerationEvaluations) {
            throw new IllegalArgumentException("reservation exceeds the global allowance");
        }
        reservedCandidates += candidateShare;
        reservedEvaluations += evaluationShare;
        reservedGenerationEvaluations += generationShare;
        fixedReservations = true;
        return new FormulaSearchWork(budget.allowance(candidateShare, evaluationShare), this, generationShare, deadline);
    }

    /**
     * A sequential grant from actual remaining work. Unlike fixed reservations, an unused
     * grant does not withhold work from the next stage. Every actual charge still reaches
     * this parent, so even an accidentally retained child cannot exceed the global ledger.
     */
    FormulaSearchWork interactiveShare(int stagesLeft) {
        if (shared != null || fixedReservations) {
            throw new IllegalStateException("interactive grants cannot mix with fixed reservations");
        }
        if (stagesLeft < 1) throw new IllegalArgumentException("expected a remaining stage");
        var left = remaining();
        int candidateShare = (int) ceilingShare(left.maxCandidates(), stagesLeft);
        long evaluationShare = ceilingShare(left.maxEvaluations(), stagesLeft);
        long generationShare = ceilingShare(generationRemaining(), stagesLeft);
        interactiveGrants = true;
        return new FormulaSearchWork(budget.allowance(candidateShare, evaluationShare), this, generationShare, deadline);
    }

    private static long ceilingShare(long remaining, int stages) {
        return remaining / stages + (remaining % stages == 0 ? 0 : 1);
    }

    long evaluations() { return evaluations; }
    EquationSearchDeadline deadline() { return deadline; }
    long generationEvaluations() { return generationEvaluations; }
    int candidates() { return candidates; }
    boolean exhausted() { return exhausted || evaluations >= budget.maxEvaluations()
            || shared != null && shared.exhausted(); }
    boolean cancelled() { return Thread.currentThread().isInterrupted(); }
    boolean stopped() { return deadline.stopRequested() || exhausted() || cancelled() || candidates >= budget.maxCandidates()
            || shared != null && shared.stopped(); }
    EquationCandidateBudget remaining() {
        return budget.remaining(candidates, evaluations);
    }

    long generationRemaining() { return generationLimit - generationEvaluations; }
    long generationLimit() { return generationLimit; }

    /** Charges returned, cooperatively measured generation work; never adds unlike units to fitting work. */
    void generated(long units) {
        if (units < 0 || units > generationLimit - generationEvaluations) {
            throw new IllegalArgumentException("provider generation exceeds its reservation");
        }
        if (shared != null) shared.generated(units);
        generationEvaluations += units;
    }

    boolean candidate() {
        if (stopped()) return false;
        if (shared != null && !shared.candidate()) return false;
        candidates++;
        return true;
    }

    boolean evaluate(long nodes) {
        if (nodes < 0) throw new IllegalArgumentException("evaluation charge must be nonnegative");
        if (deadline.stopRequested() || cancelled()) return false;
        if (nodes > budget.maxEvaluations() - evaluations) {
            exhausted = true;
            return false;
        }
        if (shared != null && !shared.evaluate(nodes)) return false;
        evaluations += nodes;
        return true;
    }

    EquationSearchDiagnostics.Termination termination() {
        if (deadline.stopRequested()) return deadline.termination();
        if (cancelled()) return EquationSearchDiagnostics.Termination.CANCELLED;
        if (exhausted()) return EquationSearchDiagnostics.Termination.EVALUATION_LIMIT;
        if (candidates >= budget.maxCandidates()) return EquationSearchDiagnostics.Termination.CANDIDATE_LIMIT;
        return EquationSearchDiagnostics.Termination.COMPLETED;
    }
}
