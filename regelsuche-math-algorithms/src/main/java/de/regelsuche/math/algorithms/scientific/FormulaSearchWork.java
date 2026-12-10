package de.regelsuche.math.algorithms.scientific;

/** One mutable ledger per invocation; never shared between callers or exposed to providers. */
final class FormulaSearchWork {
    private final EquationCandidateBudget budget;
    private long evaluations;
    private int candidates;
    private boolean exhausted;

    FormulaSearchWork(EquationCandidateBudget budget) { this.budget = budget; }
    long evaluations() { return evaluations; }
    int candidates() { return candidates; }
    boolean exhausted() { return exhausted || evaluations >= budget.maxEvaluations(); }
    boolean cancelled() { return Thread.currentThread().isInterrupted(); }
    boolean stopped() { return exhausted() || cancelled() || candidates >= budget.maxCandidates(); }
    EquationCandidateBudget remaining() { return budget.remaining(candidates, evaluations); }

    boolean candidate() {
        if (stopped()) return false;
        candidates++;
        return true;
    }

    boolean evaluate(long nodes) {
        if (cancelled()) return false;
        if (nodes > budget.maxEvaluations() - evaluations) {
            exhausted = true;
            return false;
        }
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
