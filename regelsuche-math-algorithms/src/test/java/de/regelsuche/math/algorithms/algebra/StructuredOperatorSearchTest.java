package de.regelsuche.math.algorithms.algebra;

import static de.regelsuche.scalar.ExactRational.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.ExactMatrixAlgebra;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class StructuredOperatorSearchTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000_000,1_000_000,30_000);
    private static final ExactMatrixAlgebra MATRIX = new ExactMatrixAlgebra(new ExactMatrixAlgebra.Work(5_000_000));
    @Test void discoversTensorFactorsAndRepairsResidualWithoutSuppliedBasis() {
        long[][] a = {{2,3},{5,7}};
        long[][] b = {{1,11,13,17},{19,23,29,31},{37,41,43,47},{53,59,61,67}};
        for (int repair : List.of(0,17)) {
            var source = MATRIX.matrix(8,8,(i,j) -> Polynomial.constant(Rational.of(a[i/4][j/4]*b[i%4][j%4]+(i==7&&j==7?repair:0))));
            var result = StructuredOperatorSearch.discover(source,StructuredOperatorSearch.Policy.defaults(8,4),100,LIMITS,() -> false);
            assertEquals(OperatorResidualPlans.Status.VERIFIED,result.status(),result.detail());
            var prepared = result.requireValue().operator();
            assertTrue(prepared.cost().total()<prepared.directCost().total());
            assertTrue(result.requireValue().candidates().stream().anyMatch(x -> x.proposal().kind()==StructuredOperatorSearch.Kind.KRONECKER));
            assertEquals(OperatorResidualPlans.Status.VERIFIED,OperatorResidualPlans.verify(source,prepared.plan(),LIMITS,() -> false).status());
            for (int sample = 0; sample < 8; sample++) {
                var input = new ArrayList<de.regelsuche.scalar.ExactRational>();
                for (int j = 0; j < 8; j++) input.add(integer((sample+2L*j)%9-4));
                var expected = new ArrayList<de.regelsuche.scalar.ExactRational>();
                for (int i = 0; i < 8; i++) { var sum=ZERO; for (int j = 0; j < 8; j++) sum=sum.add(integer(a[i/4][j/4]*b[i%4][j%4]+(i==7&&j==7?repair:0)).multiply(input.get(j))); expected.add(sum); }
                assertEquals(expected,prepared.apply(input,LIMITS,() -> false).requireValue());
            }
        }
    }
    @Test void unknownSourcesNeverLoseToSparseDirectCostAndStopDoesNotMeanComplete() {
        var random = new Random(410379);
        for (int trial = 0; trial < 8; trial++) {
            var source = MATRIX.matrix(6,6,(i,j) -> Polynomial.constant(Rational.of(random.nextInt(19)-9)));
            var result=StructuredOperatorSearch.discover(source,StructuredOperatorSearch.Policy.defaults(6,3),100,LIMITS,() -> false);
            var operator=result.requireValue().operator();
            assertTrue(operator.cost().total()<=operator.directCost().total());
            assertEquals(OperatorResidualPlans.Status.VERIFIED,OperatorResidualPlans.verify(source,operator.plan(),LIMITS,() -> false).status());
        }
        var source=MATRIX.identity(8);
        var policy=StructuredOperatorSearch.Policy.defaults(8,4);
        assertEquals(OperatorResidualPlans.Status.STOPPED,StructuredOperatorSearch.discover(source,policy,1,LIMITS,() -> false).status());
        assertEquals(OperatorResidualPlans.Status.STOPPED,StructuredOperatorSearch.discover(source,policy,100,LIMITS,() -> true).status());
    }
}
