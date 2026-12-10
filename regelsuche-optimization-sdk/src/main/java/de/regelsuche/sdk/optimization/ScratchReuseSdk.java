package de.regelsuche.sdk.optimization;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.ScratchReuse;
import java.util.List;

/** Thin access to bounded scratch initialization proofs; ownership and lifetime remain source obligations. */
public final class ScratchReuseSdk {
    private ScratchReuseSdk() {}

    public static ScratchReuse.Result search(int cells, List<ScratchReuse.Borrower> borrowers,
            OptimizationBudget budget, CancellationToken cancellation) {
        return ScratchReuse.search(cells, borrowers, limits(budget), cancellation::isCancelled);
    }

    public static ScratchReuse.Result verify(ScratchReuse.Plan plan, List<ScratchReuse.Borrower> borrowers,
            OptimizationBudget budget, CancellationToken cancellation) {
        return ScratchReuse.verify(plan, borrowers, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
