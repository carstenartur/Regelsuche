package de.regelsuche.sdk.optimization.signals;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.signals.BinarySignalSearch;
import de.regelsuche.math.algorithms.signals.BinarySignalVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;

/** Typed SDK access to binary-signal synthesis and independent whole-circle verification. */
public final class BinarySignalSdk {
    private BinarySignalSdk() {}

    public static BinarySignalSearch.Result search(BinarySignalSearch.Request source,
            OptimizationBudget budget, CancellationToken cancellation) {
        return BinarySignalSearch.search(source, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static BinarySignalVerifier.Verification verify(BinarySignalSearch.Request source,
            BinarySignalSearch.Certificate certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return BinarySignalVerifier.verify(source, certificate, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
