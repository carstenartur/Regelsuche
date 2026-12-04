package de.regelsuche.sdk.optimization.quantum;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.quantum.LocalProjectorChains;
import de.regelsuche.math.algorithms.quantum.LocalProjectorChainVerifier;
import de.regelsuche.math.algorithms.quantum.MatrixProductStates;
import de.regelsuche.math.algorithms.quantum.MatrixProductStateVerifier;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;

/** Exact local-to-uniform gap proofs and executable matrix-product-state synthesis and verification. */
public final class QuantumChainSdk {
    private QuantumChainSdk() {}
    public static LocalProjectorChains.Result searchGap(LocalProjectorChains.Source source, List<Integer> clusterSizes,
            List<ExactRational> candidateGaps, OptimizationBudget budget, CancellationToken cancellation) {
        return LocalProjectorChains.search(source, clusterSizes, candidateGaps, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }
    public static LocalProjectorChainVerifier.Verification verifyGap(LocalProjectorChains.Source source, LocalProjectorChains.Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return LocalProjectorChainVerifier.verify(source, certificate, limits(budget), cancellation::isCancelled);
    }
    public static MatrixProductStates.Result analyze(MatrixProductStates.Problem source, OptimizationBudget budget, CancellationToken cancellation) {
        return MatrixProductStates.analyze(source, limits(budget), cancellation::isCancelled);
    }
    public static MatrixProductStates.SearchResult searchState(MatrixProductStates.Request request, OptimizationBudget budget, CancellationToken cancellation) {
        return MatrixProductStates.search(request, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }
    public static MatrixProductStateVerifier.Verification verifyState(MatrixProductStates.Problem source, MatrixProductStates.Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return MatrixProductStateVerifier.verify(source, certificate, limits(budget), cancellation::isCancelled);
    }
    public static MatrixProductStates.FamilyResult findGroundFamily(LocalProjectorChains.Source source, MatrixProductStates.State state,
            int maximumPrefixLength, OptimizationBudget budget, CancellationToken cancellation) {
        return MatrixProductStates.findGroundFamily(source, state, maximumPrefixLength, budget.maximumCandidates(), limits(budget), cancellation::isCancelled);
    }
    public static MatrixProductStateVerifier.Verification verifyGroundFamily(LocalProjectorChains.Source source, MatrixProductStates.State state,
            MatrixProductStates.GroundFamily certificate, OptimizationBudget budget, CancellationToken cancellation) {
        return MatrixProductStateVerifier.verifyGroundFamily(source, state, certificate, limits(budget), cancellation::isCancelled);
    }
    private static IterationLimits limits(OptimizationBudget budget) { return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis()); }
}
