package de.regelsuche.math.algorithms.linalg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.SolutionClassification;
import de.regelsuche.math.algorithms.linalg.PolynomialBoundaryProblem.Condition;
import de.regelsuche.representation.RepresentationBridge.Budget;
import java.util.List;
import org.junit.jupiter.api.Test;

class PolynomialBoundaryProblemTest {
    private static final Rational Z = Rational.ZERO;
    private static final Rational O = Rational.ONE;
    private static final Condition START = new Condition(0, Z, O);

    private ExactRrefReduction solve(List<Rational> rhs, Condition... conditions) {
        return PolynomialBoundaryProblem.solve(2, rhs, List.of(conditions), new Budget(20000))
            .reduction().orElseThrow();
    }

    @Test void initialAndBoundaryConditions() {
        var rhs = List.of(Rational.of(2));
        var slope = new Condition(1, Z, O);
        var end = new Condition(0, O, Rational.of(3));
        for (var c : List.of(slope, end)) {
            var r = solve(rhs, START, c);
            assertEquals(SolutionClassification.UNIQUE, r.solutionClassification());
            assertEquals(List.of(O,O,O), r.particularSolution().orElseThrow().values());
        }
        assertFalse(PolynomialBoundaryProblem.verifies(List.of(O,Z,O),rhs,List.of(end)));
        assertFalse(PolynomialBoundaryProblem.verifies(List.of(O,O,Z),rhs,List.of(START)));
    }

    @Test void incompleteContradictoryAndOutsideSpace() {
        assertEquals(SolutionClassification.UNDERDETERMINED, solve(List.of(O),START).solutionClassification());
        assertEquals(SolutionClassification.INCONSISTENT,
            solve(List.of(O),START,new Condition(0,Z,Z)).solutionClassification());
        assertEquals(SolutionClassification.INCONSISTENT, solve(List.of(Z,O),START).solutionClassification());
    }

    @Test void reconstructKnownRationalPolynomialsAcrossTheSupportedDegrees() {
        var random = new java.util.Random(20261220);
        for (int degree = 2; degree <= 20; degree++) {
            for (int sample = 0; sample < 10; sample++) {
                var expected = new java.util.ArrayList<Rational>();
                var forcing = new java.util.ArrayList<Rational>();
                Rational atOne = Z;
                for (int j = 0; j <= degree; j++) {
                    var coefficient = new Rational(java.math.BigInteger.valueOf(random.nextInt(-20, 21)),
                        java.math.BigInteger.valueOf(random.nextInt(1, 10)));
                    expected.add(coefficient);
                    atOne = atOne.add(coefficient);
                    if (j >= 2) forcing.add(coefficient.multiply(Rational.of(j * (j - 1))));
                }
                var constraints = List.of(new Condition(0, Z, expected.getFirst()), new Condition(0, O, atOne));
                var solution = PolynomialBoundaryProblem.solve(degree, forcing, constraints, new Budget(100000))
                    .reduction().orElseThrow();
                assertEquals(SolutionClassification.UNIQUE, solution.solutionClassification());
                assertEquals(expected, solution.particularSolution().orElseThrow().values());
            }
        }
    }
}
