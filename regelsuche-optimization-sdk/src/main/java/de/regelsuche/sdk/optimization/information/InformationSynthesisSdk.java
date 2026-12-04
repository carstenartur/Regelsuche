package de.regelsuche.sdk.optimization.information;

import de.regelsuche.math.algorithms.information.InformationSynthesis;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Certificate;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Request;
import de.regelsuche.math.algorithms.information.InformationSynthesisVerifier;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;

/** Exhaustive small-source Boolean synthesis with certified bounds over the complete requested class. */
public final class InformationSynthesisSdk {
    private InformationSynthesisSdk() {}

    public static InformationSynthesis.Result search(Request request,
            OptimizationBudget budget, CancellationToken cancellation) {
        return InformationSynthesis.search(request, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static InformationSynthesisVerifier.Verification verify(Request request, Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return InformationSynthesisVerifier.verify(request, certificate, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
