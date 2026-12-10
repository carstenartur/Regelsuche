package de.regelsuche.sdk.optimization;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.PairedAllocationSelection;

/** Bounded backend comparison of arbitrary already verified plans; all selection logic is in the core. */
public final class PairedAllocationSdk {
    private PairedAllocationSdk() {}

    public static <T> PairedAllocationSelection.Result<T> choose(T baseline, T proposed, boolean identicalPlans,
            PairedAllocationSelection.Probe<T> probe, OptimizationBudget budget, CancellationToken cancellation) {
        return PairedAllocationSelection.choose(baseline, proposed, identicalPlans, probe, budget.maximumCandidates(),
                new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis()),
                cancellation::isCancelled);
    }
}
