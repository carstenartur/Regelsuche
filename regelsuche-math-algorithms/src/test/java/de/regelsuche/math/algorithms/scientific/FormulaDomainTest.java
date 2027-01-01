package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.FormulaDomain.finiteOn;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FormulaDomainTest {
    private static final ScientificFormula X = input(0);
    private static final ScientificFormula ONE = literal(1);

    private static boolean covers(ScientificFormula formula, double low, double high) {
        return finiteOn(formula, new double[] {low}, new double[] {high});
    }

    @Test void catchesInteriorPolesTinyInvalidIslandsAndClosedEndpoints() {
        var offset = X.subtract(literal(.123456789));
        assertFalse(covers(ONE.divide(offset), 0, 1));
        assertFalse(covers(offset.multiply(offset).subtract(literal(1e-22)).sqrt(), 0, 1));
        assertFalse(covers(X.log(), 0, 1));
        assertFalse(covers(ONE.divide(X.sqrt()), 0, 1));
        assertTrue(covers(X.subtract(ONE).sqrt(), 1, 4));
        assertTrue(covers(ONE.divide(offset.multiply(offset).add(literal(1e-22))), 0, 1));
        assertFalse(covers(ONE.divide(X.add(literal(1e20)).subtract(literal(1e20)).subtract(X)), 1, 2));
    }

    @Test void treatsStructurallyIdenticalFactorsAsSquaresAndChecksIntermediateOverflow() {
        var square = X.sin().multiply(input(0).sin());
        assertTrue(finiteOn(square.sqrt(), new double[] {-5}, new double[] {7}, 0, 1));
        assertFalse(covers(X.multiply(X).tanh(), 0, 1e160));
        assertFalse(covers(X.exp().multiply(literal(0)), 1, 800));
        assertFalse(covers(ONE.divide(X.exp()), -900, -800));
        assertTrue(covers(X.exp().log(), -100, 100));
        assertFalse(covers(X.multiply(literal(Double.NaN)), 1, 2));
    }

    @Test void checksPeriodicExtremaBetweenEndpoints() {
        assertFalse(covers(X.cos().add(literal(.999999)).log(), 0, 2 * Math.PI));
        assertFalse(covers(ONE.subtract(X.sin()).log(), 0, Math.PI));
        assertFalse(covers(X.sin().add(literal(.999999)).sqrt(), -Math.PI, 0));
        assertFalse(covers(X.cos().sqrt(), -1e100, 1e100));
        assertTrue(covers(X.cos().log(), -1, 1));
        assertTrue(covers(X.sin().abs().add(ONE).log(), -100, 100));
        assertTrue(finiteOn(X.tanh(), new double[] {-1e9}, new double[] {1e9}, -1, 1));
    }

    @Test void handlesNegativeBasesEvenPowersAndVariableExponents() {
        assertFalse(covers(X.pow(literal(.5)), -1, 2));
        assertFalse(covers(X.pow(literal(-2)), -1, 1));
        assertFalse(covers(X.pow(literal(2)).log(), -1, 2));
        assertTrue(covers(X.pow(literal(2)).sqrt(), -1, 2));
        assertTrue(covers(X.pow(literal(-3)), -3, -1));
        assertFalse(covers(X.pow(literal(3)).sqrt(), -2, 1));
        assertFalse(covers(X.pow(literal(9)), 1, 1e60));
        var power = X.pow(input(1));
        assertTrue(finiteOn(power, new double[] {.5, -2}, new double[] {2, 3}, 0, 9));
        assertFalse(finiteOn(power, new double[] {.1, -2}, new double[] {2, 3}, 0, 9));
        assertFalse(finiteOn(power, new double[] {-2, 2}, new double[] {2, 3}));
    }

    @Test void checksResponseAndMultiAxisBoundsWithoutSampling() {
        var ratio = X.divide(input(1));
        var lower = new double[] {-4, -4};
        var upper = new double[] {8, -2};
        assertTrue(finiteOn(ratio, lower, upper, -4, 2));
        assertFalse(finiteOn(ratio, lower, upper, -4, 1.99));
        assertFalse(finiteOn(ratio, upper, lower));
        assertFalse(finiteOn(ratio, lower, new double[] {8, 0}));
        assertFalse(covers(ratio, 0, 1));
        assertFalse(covers(X, Double.NaN, 1));
        assertFalse(covers(X, -1, Double.POSITIVE_INFINITY));
        assertFalse(finiteOn(ONE, lower, upper, 2, 1));
    }

    @Test void customEvaluatorsCannotInheritACertificateFromTheDisplayedTree() {
        var overridden = X.withDirectEvaluator(row -> Double.NaN, X.boundedOperationCount());
        assertFalse(covers(overridden, 0, 1));
        assertFalse(covers(overridden.sin().add(ONE), 0, 1));
        assertFalse(covers(ONE.multiply(overridden), 0, 1));
        assertTrue(covers(X.sin().add(ONE), 0, 1));
    }
}
