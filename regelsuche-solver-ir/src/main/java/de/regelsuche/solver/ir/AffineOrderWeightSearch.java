package de.regelsuche.solver.ir;

import de.regelsuche.math.algorithms.linalg.AffineCancellationWeights;
import de.regelsuche.math.algorithms.linalg.ExactMatrixAlgebra;
import de.regelsuche.solver.ir.SolverIr.Expression;
import java.util.List;
import java.util.Optional;

/** Bounded search for positive weights on directed affine differences in one proof. */
public final class AffineOrderWeightSearch {
    private final CoreExpressionIrAdapter expressions = new CoreExpressionIrAdapter();
    private final ExactMatrixAlgebra algebra = new ExactMatrixAlgebra(new ExactMatrixAlgebra.Work(16_384));
    private int attempts;

    /** Provides candidate weights for the caller to check against the original inequalities. */
    public Optional<List<Integer>> infer(List<Expression> differences) {
        if (differences.size() < 2 || differences.size() > AffineCancellationWeights.MAX_FORMS || attempts >= 8) {
            return Optional.empty();
        }
        attempts++;
        try {
            var forms = differences.stream().map(term -> algebra.scalar(expressions.toCore(term))).toList();
            return AffineCancellationWeights.find(forms);
        } catch (ExactMatrixAlgebra.Exhausted | ExactMatrixAlgebra.Unsupported unsupported) {
            return Optional.empty();
        }
    }
}
