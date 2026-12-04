package de.regelsuche.sdk.optimization.algebra;

import de.regelsuche.math.algorithms.algebra.OperatorResidualPlans;
import de.regelsuche.math.algorithms.algebra.StructuredOperatorSearch;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.SymbolicLinearSystem.PolynomialMatrix;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;

/** Source-driven block/tensor plan discovery; returned PreparedOperator verifies and executes the whole repair. */
public final class StructuredOperatorSdk {
    private StructuredOperatorSdk() {}
    public static OperatorResidualPlans.Result<StructuredOperatorSearch.Discovery> discover(PolynomialMatrix source,
            StructuredOperatorSearch.Policy policy, OptimizationBudget budget, CancellationToken cancellation) {
        return StructuredOperatorSearch.discover(source,policy,budget.maximumCandidates(),
            new IterationLimits(budget.maximumWork(),budget.maximumStates(),budget.timeoutMillis()),cancellation::isCancelled);
    }
}
