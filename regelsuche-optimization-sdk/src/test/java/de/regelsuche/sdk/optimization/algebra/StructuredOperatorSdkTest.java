package de.regelsuche.sdk.optimization.algebra;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.algebra.OperatorResidualPlans;
import de.regelsuche.math.algorithms.algebra.StructuredOperatorSearch;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.linalg.ExactMatrixAlgebra;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import org.junit.jupiter.api.Test;

class StructuredOperatorSdkTest {
    @Test void exposesSourceDrivenGrammarAndHonorsCancellation() {
        var matrix = new ExactMatrixAlgebra(new ExactMatrixAlgebra.Work(100_000)).matrix(4,4,
            (i,j) -> Polynomial.constant(Rational.of((i / 2 + 2L * (j / 2) + 1) * (i % 2 + 3L * (j % 2) + 2))));
        var budget = new OptimizationBudget(10_000_000,100_000,100,10_000);
        var policy = StructuredOperatorSearch.Policy.defaults(4,2);
        var result = StructuredOperatorSdk.discover(matrix,policy,budget,() -> false);
        assertEquals(OperatorResidualPlans.Status.VERIFIED,result.status(),result.detail());
        assertTrue(result.requireValue().operator().cost().total()<=result.requireValue().operator().directCost().total());
        assertEquals(OperatorResidualPlans.Status.STOPPED,StructuredOperatorSdk.discover(matrix,policy,budget,() -> true).status());
    }
}
