package de.regelsuche.sdk.optimization.sampling;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler;
import de.regelsuche.math.algorithms.sampling.SelectionAwareNullTest;
import de.regelsuche.math.algorithms.sampling.SelectionAwareNullVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;

/** Exact finite selected-maximum tails and separately labeled empirical sample frequencies. */
public final class SelectionAwareNullSdk {
    private SelectionAwareNullSdk() {}

    public static SelectionAwareNullTest.Result compare(SelectionAwareNullTest.Problem source,
            OptimizationBudget budget, CancellationToken cancellation) {
        return SelectionAwareNullTest.compare(source, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static SelectionAwareNullVerifier.Verification verify(SelectionAwareNullTest.Problem source,
            SelectionAwareNullTest.Certificate certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return SelectionAwareNullVerifier.verify(source, certificate, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static SelectionAwareNullTest.EmpiricalResult summarizeSamples(SelectionAwareNullTest.Problem source,
            List<ConditionalCountSampler.Certificate> samples, OptimizationBudget budget, CancellationToken cancellation) {
        return SelectionAwareNullTest.summarizeSamples(source, samples, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
