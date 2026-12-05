package de.regelsuche.sdk.optimization.linalg;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.AffineImplication;
import de.regelsuche.math.algorithms.linalg.AffineImplicationVerifier;
import de.regelsuche.math.algorithms.linalg.FarkasSparsifier;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Certificate;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Infeasible;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Problem;
import de.regelsuche.math.algorithms.linalg.LinearProgramReconstruction;
import de.regelsuche.math.algorithms.linalg.LinearProgramSearch;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;

/** SDK entry points for exact LP search, affine implication and checked certificates. */
public final class LinearProgramSdk {
    private LinearProgramSdk() {}

    public static LinearProgramSearch.Result search(Problem problem,
            OptimizationBudget budget, CancellationToken cancellation) {
        return LinearProgramSearch.search(problem, limits(budget), cancellation::isCancelled);
    }

    /**
     * Reconstructs and checks an optimality certificate from approximate primal variables
     * and nonnegative dual multipliers, in original column and row order respectively.
     * The denominator limit applies to each reconstructed component. One candidate
     * from the budget is used for each attempted primal-dual certificate.
     */
    public static LinearProgramSearch.Result reconstructOptimal(Problem problem, List<Double> primal,
            List<Double> dual, int maxDenominator, OptimizationBudget budget, CancellationToken cancellation) {
        return LinearProgramReconstruction.optimal(problem, primal, dual, maxDenominator, budget.maximumCandidates(),
            limits(budget), cancellation::isCancelled);
    }

    /**
     * Reconstructs and checks an infeasibility certificate from approximate nonnegative
     * Farkas multipliers in original row order, up to the given denominator limit.
     * Each attempted certificate consumes one candidate from the budget.
     */
    public static LinearProgramSearch.Result reconstructInfeasible(Problem problem, List<Double> dual,
            int maxDenominator, OptimizationBudget budget, CancellationToken cancellation) {
        return LinearProgramReconstruction.infeasible(problem, dual, maxDenominator, budget.maximumCandidates(),
            limits(budget), cancellation::isCancelled);
    }

    public static AffineImplication.Result imply(AffineImplication.Request request,
            OptimizationBudget budget, CancellationToken cancellation) {
        return AffineImplication.search(request, limits(budget), cancellation::isCancelled);
    }

    public static LinearProgramVerifier.Verification verifyImplication(AffineImplication.Request request,
            AffineImplication.Evidence evidence, OptimizationBudget budget, CancellationToken cancellation) {
        return AffineImplicationVerifier.verify(request, evidence, limits(budget), cancellation::isCancelled);
    }

    public static LinearProgramVerifier.Verification verify(Problem problem, Certificate certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return LinearProgramVerifier.verify(problem, certificate, limits(budget), cancellation::isCancelled);
    }

    public static FarkasSparsifier.Result sparsify(Problem problem, Infeasible certificate,
            OptimizationBudget budget, CancellationToken cancellation) {
        return FarkasSparsifier.sparsify(problem, certificate, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
