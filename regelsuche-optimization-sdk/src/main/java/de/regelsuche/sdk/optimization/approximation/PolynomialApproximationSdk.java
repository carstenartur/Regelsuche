package de.regelsuche.sdk.optimization.approximation;

import de.regelsuche.math.algorithms.approximation.PolynomialApproximationSearch;
import de.regelsuche.math.algorithms.approximation.PolynomialApproximationVerifier;
import de.regelsuche.math.algorithms.approximation.RationalHornerPlan;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;

/** Typed SDK access to bounded polynomial proposal search, independent checking and rational execution. */
public final class PolynomialApproximationSdk {
    private PolynomialApproximationSdk() {}

    public static PolynomialApproximationSearch.Result search(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.SearchSpace space, OptimizationBudget budget, CancellationToken cancellation) {
        return PolynomialApproximationSearch.search(source, space, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static PolynomialApproximationVerifier.Verification verify(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.Certificate certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return PolynomialApproximationVerifier.verify(source, certificate, limits(budget), cancellation::isCancelled);
    }

    public static PolynomialApproximationVerifier.Preparation prepare(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.Certificate certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return PolynomialApproximationVerifier.prepare(source, certificate, limits(budget), cancellation::isCancelled);
    }

    public static RationalHornerPlan.Application apply(RationalHornerPlan plan, List<List<ExactRational>> matrix,
            List<ExactRational> vector, OptimizationBudget budget, CancellationToken cancellation) {
        return plan.apply(matrix, vector, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
