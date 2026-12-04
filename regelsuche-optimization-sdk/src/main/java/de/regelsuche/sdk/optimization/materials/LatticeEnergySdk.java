package de.regelsuche.sdk.optimization.materials;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.materials.LatticeEnergySearch;
import de.regelsuche.math.algorithms.materials.LatticeEnergyVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;

/** Infinite-sum energy enclosures and finite coefficient-grammar design. */
public final class LatticeEnergySdk {
    private LatticeEnergySdk() {}
    public static LatticeEnergySearch.Result certify(LatticeEnergySearch.Problem source, OptimizationBudget budget, CancellationToken cancellation) {
        return LatticeEnergySearch.certify(source, limits(budget), cancellation::isCancelled);
    }
    public static LatticeEnergySearch.SearchResult search(LatticeEnergySearch.Request request, OptimizationBudget budget, CancellationToken cancellation) {
        return LatticeEnergySearch.search(request, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }
    public static LatticeEnergyVerifier.Verification verify(LatticeEnergySearch.Problem source, LatticeEnergySearch.Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return LatticeEnergyVerifier.verify(source, certificate, limits(budget), cancellation::isCancelled);
    }
    public static LatticeEnergyVerifier.Verification verifyDesign(LatticeEnergySearch.Request source, LatticeEnergySearch.Design certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return LatticeEnergyVerifier.verifyDesign(source, certificate, limits(budget), cancellation::isCancelled);
    }
    public static LatticeEnergySearch.ClassResult triangularObstruction(LatticeEnergySearch.Potential potential,
            OptimizationBudget budget, CancellationToken cancellation) {
        return LatticeEnergySearch.triangularObstruction(potential, limits(budget), cancellation::isCancelled);
    }
    public static LatticeEnergyVerifier.Verification verifyObstruction(LatticeEnergySearch.Potential source,
            LatticeEnergySearch.ConditionalObstruction certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return LatticeEnergyVerifier.verifyObstruction(source, certificate, limits(budget), cancellation::isCancelled);
    }
    private static IterationLimits limits(OptimizationBudget budget) { return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis()); }
}
