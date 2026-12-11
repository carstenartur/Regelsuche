package de.regelsuche.math.algorithms.scientific;

/** Invocation-local shared accounting and reservations; never exposed to provider callbacks. */
final class FormulaSearchWork {
    private final EquationCandidateBudget budget;
    private final FormulaSearchWork shared;
    private long evaluations;
    private int candidates;
    private long reservedEvaluations;
    private int reservedCandidates;
    private boolean exhausted;

    FormulaSearchWork(EquationCandidateBudget budget) { this(budget, null); }

    private FormulaSearchWork(EquationCandidateBudget budget, FormulaSearchWork shared) {
        this.budget = budget;
        this.shared = shared;
    }

    /**
     * Reserve disjoint shares before executing any work. The parent records actual charges;
     * the child enforces its reservation. An unused share stays reserved for this invocation.
     */
    FormulaSearchWork reserve(int candidateShare, long evaluationShare) {
        if (shared != null || candidates != 0 || evaluations != 0) {
            throw new IllegalStateException("reserve all shares before executing work");
        }
        if (candidateShare < 0 || evaluationShare < 0
                || candidateShare > budget.maxCandidates() - reservedCandidates
                || evaluationShare > budget.maxEvaluations() - reservedEvaluations) {
            throw new IllegalArgumentException("reservation exceeds the global allowance");
        }
        reservedCandidates += candidateShare;
        reservedEvaluations += evaluationShare;
        return new FormulaSearchWork(budget.allowance(candidateShare, evaluationShare), this);
    }

    long evaluations() { return evaluations; }
    int candidates() { return candidates; }
    boolean exhausted() { return exhausted || evaluations >= budget.maxEvaluations()
            || shared != null && shared.exhausted(); }
    boolean cancelled() { return Thread.currentThread().isInterrupted(); }
    boolean stopped() { return exhausted() || cancelled() || candidates >= budget.maxCandidates()
            || shared != null && shared.stopped(); }
    EquationCandidateBudget remaining() { return budget.remaining(candidates, evaluations); }

    boolean candidate() {
        if (stopped()) return false;
        if (shared != null && !shared.candidate()) return false;
        candidates++;
        return true;
    }

    boolean evaluate(long nodes) {
        if (nodes < 0) throw new IllegalArgumentException("evaluation charge must be nonnegative");
        if (cancelled()) return false;
        if (nodes > budget.maxEvaluations() - evaluations) {
            exhausted = true;
            return false;
        }
        if (shared != null && !shared.evaluate(nodes)) return false;
        evaluations += nodes;
        return true;
    }

    EquationSearchDiagnostics.Termination termination() {
        if (cancelled()) return EquationSearchDiagnostics.Termination.CANCELLED;
        if (exhausted()) return EquationSearchDiagnostics.Termination.EVALUATION_LIMIT;
        if (candidates >= budget.maxCandidates()) return EquationSearchDiagnostics.Termination.CANDIDATE_LIMIT;
        return EquationSearchDiagnostics.Termination.COMPLETED;
    }
}
