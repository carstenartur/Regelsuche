package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class AdaptiveSearchDecisionTest {
    @Test void agreesOnAnAccurateSimpleLaw() {
        var formula = input(0).add(ScientificFormula.literal(2));
        var model = new EquationModel("linear", formula.expression(), 2, 1, formula);
        double[][] x = {{0}, {0.25}, {0.5}, {0.75}, {1}};
        double[] y = {2, 2.25, 2.5, 2.75, 3};
        assertFalse(AdaptiveSearchDecision.needsMore(List.of(model), x, y));
    }

    @Test void agreesOnObservationsButDetectsDisagreementBetweenThem() {
        var linear = input(0);
        var square = linear.multiply(linear);
        var models = List.of(new EquationModel("linear", "x0", 1, 0, linear),
                new EquationModel("square", square.expression(), 2, 0, square));
        assertTrue(AdaptiveSearchDecision.needsMore(models, new double[][]{{0}, {1}}, new double[]{0, 1}));
    }

    @Test void aSingleContradictoryRowPreventsPrematureStopping() {
        var model = new EquationModel("linear", "x0", 1, 0, input(0));
        var x = new double[129][1];
        var y = new double[129];
        for (int i = 0; i < x.length; i++) { x[i][0] = i / 128.0; y[i] = x[i][0]; }
        y[63] += 0.1;
        assertTrue(AdaptiveSearchDecision.needsMore(List.of(model), x, y));
        assertTrue(AdaptiveSearchDecision.needsMore(List.of(), x, y));
    }

    @Test void roundingAllowanceCannotEraseAnEntireSubnormalSignal() {
        var zero = ScientificFormula.literal(0);
        var model = new EquationModel("zero", zero.expression(), 1, 0, zero);
        assertTrue(AdaptiveSearchDecision.needsMore(List.of(model),
                new double[][]{{0}, {1}}, new double[]{Double.MIN_VALUE, 2 * Double.MIN_VALUE}));
    }

    @Test void apparentTrainingAgreementCannotHideAnInternalPole() {
        var formula = ScientificFormula.literal(1).divide(input(0));
        var model = new EquationModel("pole", formula.expression(), 1, 0, formula);
        assertTrue(AdaptiveSearchDecision.needsMore(List.of(model), new double[][]{{-1}, {1}}, new double[]{-1, 1}));
    }
}
