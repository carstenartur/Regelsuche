package de.regelsuche.sdk.optimization.reactions;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Certificate;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Request;
import de.regelsuche.math.algorithms.reactions.JumpObservationVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;

/** Typed SDK access to bounded exact jump-generator observation discovery and independent verification. */
public final class JumpObservationSdk {
    private JumpObservationSdk() {}

    public static JumpObservationSearch.Result search(Request request,
            OptimizationBudget budget, CancellationToken cancellation) {
        return JumpObservationSearch.search(request, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static JumpObservationVerifier.Verification verify(Request request, Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return JumpObservationVerifier.verify(request, certificate, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
