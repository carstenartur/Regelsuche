package de.regelsuche.sdk.optimization.reactions;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.Edge;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.Evidence;
import de.regelsuche.math.algorithms.reactions.MassActionRealization;
import de.regelsuche.math.algorithms.reactions.MassActionVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;

/** Finite, bounded search for weakly reversible mass-action realizations with equal stoichiometric span. */
public final class MassActionSdk {
    private MassActionSdk() {}

    public static MassActionRealization.Result discover(MassActionNetwork source, int maxEdges,
            OptimizationBudget budget, CancellationToken cancellation) {
        return MassActionRealization.discover(source, maxEdges, budget.maximumCandidates(),
            limits(budget), cancellation::isCancelled);
    }

    public static MassActionRealization.Result search(MassActionNetwork source, List<List<Edge>> supports,
            OptimizationBudget budget, CancellationToken cancellation) {
        return MassActionRealization.search(source, supports, budget.maximumCandidates(),
            limits(budget), cancellation::isCancelled);
    }

    public static MassActionVerifier.Verification verify(MassActionNetwork source, Evidence witness,
            OptimizationBudget budget, CancellationToken cancellation) {
        return MassActionVerifier.verify(source, witness, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
