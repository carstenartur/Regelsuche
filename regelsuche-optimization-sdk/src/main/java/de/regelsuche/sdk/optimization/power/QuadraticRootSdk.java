package de.regelsuche.sdk.optimization.power;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.modular.QuadraticRootContract;
import de.regelsuche.math.algorithms.modular.QuadraticRootEvaluation;
import de.regelsuche.math.algorithms.modular.QuadraticRootNormalization;
import de.regelsuche.math.algorithms.modular.QuadraticRootObservation;
import de.regelsuche.math.algorithms.modular.QuadraticRootSearch;
import de.regelsuche.math.algorithms.modular.QuadraticRootVerifier;
import de.regelsuche.math.algorithms.modular.SharedPowerPlan;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.math.BigInteger;

/** Budget adapter for source-bound quadratic-root programs. */
public final class QuadraticRootSdk {
    private QuadraticRootSdk() {}

    public static QuadraticRootSearch.Result search(QuadraticRootContract expected, SharedPowerPlan.Weights weights,
            OptimizationBudget budget, CancellationToken cancellation) {
        return QuadraticRootSearch.search(expected, weights, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    /** Verified alternatives for consumers that price the complete emitted program themselves. */
    public static QuadraticRootSearch.Portfolio portfolio(QuadraticRootContract expected, SharedPowerPlan.Weights weights,
            OptimizationBudget budget, CancellationToken cancellation) {
        return QuadraticRootSearch.portfolio(expected, weights, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static QuadraticRootVerifier.Result verify(QuadraticRootContract expected, QuadraticRootSearch.Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return QuadraticRootVerifier.verify(expected, certificate, limits(budget), cancellation::isCancelled);
    }

    /** Replay the root and its downstream exact normalized observation with a single budget. */
    public static QuadraticRootVerifier.Result verifyNormalized(QuadraticRootContract expectedRoot,
            QuadraticRootNormalization.Contract expectedNormalizer, QuadraticRootNormalization.Certificate supplied,
            OptimizationBudget budget, CancellationToken cancellation) {
        return QuadraticRootNormalization.verifyNormalized(expectedRoot, expectedNormalizer, supplied, limits(budget),
                cancellation::isCancelled);
    }

    /** Prepare the runtime agreement guard for a source-bound opaque continuation. */
    public static QuadraticRootObservation.Preparation prepareObservation(QuadraticRootContract expectedRoot,
            String expectedObserver, QuadraticRootObservation.Certificate supplied,
            OptimizationBudget budget, CancellationToken cancellation) {
        return QuadraticRootObservation.prepare(expectedRoot, expectedObserver, supplied, limits(budget),
                cancellation::isCancelled);
    }

    public static QuadraticRootEvaluation.Preparation prepare(QuadraticRootContract expected, QuadraticRootSearch.Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return QuadraticRootEvaluation.prepare(expected, certificate, limits(budget), cancellation::isCancelled);
    }

    public static QuadraticRootEvaluation.Result evaluate(QuadraticRootEvaluation.Prepared plan,
            BigInteger a, BigInteger b, BigInteger g, OptimizationBudget budget, CancellationToken cancellation) {
        return plan.evaluate(a, b, g, limits(budget), cancellation::isCancelled);
    }

    public static QuadraticRootEvaluation.Result evaluate(QuadraticRootContract expected, QuadraticRootSearch.Certificate certificate,
            BigInteger a, BigInteger b, BigInteger g, OptimizationBudget budget, CancellationToken cancellation) {
        return QuadraticRootEvaluation.evaluate(expected, certificate, a, b, g, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
