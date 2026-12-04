package de.regelsuche.sdk.optimization.trees;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.trees.RecursiveTreeCapacity;
import de.regelsuche.math.algorithms.trees.RecursiveTreeCapacityVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;

/** Bounded tree design with all-depth conserved-flow certificates. */
public final class RecursiveTreeSdk {
    private RecursiveTreeSdk() {}
    public static RecursiveTreeCapacity.Result search(RecursiveTreeCapacity.Request request, OptimizationBudget budget, CancellationToken cancellation) {
        return RecursiveTreeCapacity.search(request, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }
    public static RecursiveTreeCapacity.Result certify(RecursiveTreeCapacity.Family source, OptimizationBudget budget, CancellationToken cancellation) {
        return RecursiveTreeCapacity.certify(source, limits(budget), cancellation::isCancelled);
    }
    public static RecursiveTreeCapacityVerifier.Verification verify(RecursiveTreeCapacity.Family source, RecursiveTreeCapacity.Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return RecursiveTreeCapacityVerifier.verify(source, certificate, limits(budget), cancellation::isCancelled);
    }
    private static IterationLimits limits(OptimizationBudget budget) { return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis()); }
}
