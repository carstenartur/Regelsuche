package de.regelsuche.sdk.optimization;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;

/** Thin access to value reuse with retained effects and explicit mutable-state snapshots. */
public final class EffectPreservingReuseSdk {
    private EffectPreservingReuseSdk() { }
    public static EffectPreservingReuse.Result search(EffectPreservingReuse.Program source,
            OptimizationBudget budget, CancellationToken cancellation) {
        return EffectPreservingReuse.search(source, limits(budget), cancellation::isCancelled);
    }
    public static EffectPreservingReuse.Result verify(EffectPreservingReuse.Program source,
            EffectPreservingReuse.Program target, OptimizationBudget budget, CancellationToken cancellation) {
        return EffectPreservingReuse.verify(source, target, limits(budget), cancellation::isCancelled);
    }
    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
