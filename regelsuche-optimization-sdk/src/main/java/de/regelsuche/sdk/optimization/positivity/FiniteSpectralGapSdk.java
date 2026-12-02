package de.regelsuche.sdk.optimization.positivity;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGapVerifier;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;

/** SDK entry points for finite positive-spectrum bounds and independent factor verification. */
public final class FiniteSpectralGapSdk {
    private FiniteSpectralGapSdk() {}

    public static FiniteSpectralGap.Result certify(FiniteSpectralGap.Problem problem,
            OptimizationBudget budget, CancellationToken cancellation) {
        return FiniteSpectralGap.certify(problem, limits(budget), cancellation::isCancelled);
    }

    public static FiniteSpectralGap.Result search(List<List<ExactRational>> matrix,
            List<ExactRational> candidates, OptimizationBudget budget, CancellationToken cancellation) {
        return FiniteSpectralGap.search(matrix, candidates, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static FiniteSpectralGapVerifier.Verification verify(FiniteSpectralGap.Problem source,
            FiniteSpectralGap.Certificate certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return FiniteSpectralGapVerifier.verify(source, certificate, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
