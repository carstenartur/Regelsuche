package de.regelsuche.sdk.optimization.networks;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.networks.RegularGraphSearch;
import de.regelsuche.math.algorithms.networks.RegularGraphVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;

/** Typed exact graph synthesis; the candidate limit counts regular graph attempts, while every prefix is charged as work. */
public final class RegularGraphSdk {
    private RegularGraphSdk() {}

    public static RegularGraphSearch.Result search(RegularGraphSearch.Problem source,
            OptimizationBudget budget, CancellationToken cancellation) {
        return RegularGraphSearch.search(source, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    public static RegularGraphSearch.Result certify(RegularGraphSearch.Problem source, List<List<Integer>> adjacency,
            OptimizationBudget budget, CancellationToken cancellation) {
        return RegularGraphSearch.certify(source, adjacency, limits(budget), cancellation::isCancelled);
    }

    public static RegularGraphVerifier.Verification verify(RegularGraphSearch.Problem source,
            RegularGraphSearch.Certificate certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return RegularGraphVerifier.verify(source, certificate, limits(budget), cancellation::isCancelled);
    }

    public static RegularGraphVerifier.Verification verifyOptimality(RegularGraphSearch.Problem source,
            RegularGraphSearch.EnumerationCertificate certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return RegularGraphVerifier.verifyOptimality(source, certificate, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
