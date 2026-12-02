package de.regelsuche.sdk.optimization.information;

import de.regelsuche.math.algorithms.information.FiniteInformation;
import de.regelsuche.math.algorithms.information.FiniteInformation.Evidence;
import de.regelsuche.math.algorithms.information.FiniteInformation.Observation;
import de.regelsuche.math.algorithms.information.FiniteInformation.Source;
import de.regelsuche.math.algorithms.information.FiniteInformationVerifier;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;

/** Bounded, source-bound rational enclosures for Boolean observations of a finite source. */
public final class FiniteInformationSdk {
    private FiniteInformationSdk() {}

    public static FiniteInformation.Result analyze(Source source, Observation observation, int terms,
            OptimizationBudget budget, CancellationToken cancellation) {
        return FiniteInformation.analyze(source, observation, terms, limits(budget), cancellation::isCancelled);
    }

    public static FiniteInformation.Comparison compare(Source source, Observation left, Observation right,
            int terms, OptimizationBudget budget, CancellationToken cancellation) {
        return FiniteInformation.compare(source, left, right, terms, limits(budget), cancellation::isCancelled);
    }

    public static FiniteInformationVerifier.Verification verify(Source source, Observation observation,
            Evidence evidence, OptimizationBudget budget, CancellationToken cancellation) {
        return FiniteInformationVerifier.verify(source, observation, evidence, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
