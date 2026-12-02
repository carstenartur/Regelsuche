package de.regelsuche.sdk.optimization.transport;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.transport.FiniteTransport;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Certificate;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Problem;
import de.regelsuche.math.algorithms.transport.FiniteTransportVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;

/** Exact finite transport search, independent checking and bounded comparison with first-marginal maps. */
public final class FiniteTransportSdk {
    private FiniteTransportSdk() {}

    public static FiniteTransport.Result search(Problem problem, OptimizationBudget budget,
                                                CancellationToken cancellation) {
        return FiniteTransport.search(problem, limits(budget), cancellation::isCancelled);
    }

    public static FiniteTransportVerifier.Verification verify(Problem problem, Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return FiniteTransportVerifier.verify(problem, certificate, limits(budget), cancellation::isCancelled);
    }

    public static FiniteTransportVerifier.DeterministicComparison compareDeterministic(Problem problem,
            Certificate certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return FiniteTransportVerifier.compareDeterministic(problem, certificate, budget.maximumCandidates(),
            limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
