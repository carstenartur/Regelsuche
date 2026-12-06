package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class SimpleConstantSearchTest {
    private static final int[] INTERIOR = {0, 1};
    private static final int[] EDGE = {2, 3};

    @Test
    void aTypedVariantCanRemoveNearZeroExponentsAndBindARoot() {
        var x = ScientificFormula.input(0);
        var z = ScientificFormula.input(1);
        var formula = ScientificFormula.literal(.9999999).multiply(x.pow(ScientificFormula.literal(1e-7)))
                .multiply(z.pow(ScientificFormula.literal(.4999998)));
        var model = new EquationModel("example", formula.expression(), 7, 3, formula);
        double[][] measurements = {{.4, 9}, {1.5, 16}, {8, 25}, {2, 36}};
        double[] y = {3, 4, 5, 6};
        var ranked = ModelValidation.rank(List.of(model), measurements, y, INTERIOR, EDGE);
        var bound = SimpleConstantSearch.validate(ranked, measurements, y, INTERIOR, EDGE).orElseThrow().model();
        assertEquals(8, bound.predict(new double[]{-17, 64}));
        assertTrue(Double.isNaN(bound.predict(new double[]{-17, -1})));
        assertTrue(Double.isNaN(model.predict(new double[]{-17, 64})));
        var prepared = ScientificEvaluationPlan.prepare(bound.formula().orElseThrow()).orElseThrow();
        assertEquals(bound.predict(new double[]{.9, 12.5}), prepared.applyAsDouble(new double[]{.9, 12.5}));
        assertTrue(bound.expression().contains("1.0/2.0"));
    }

    @Test
    void anExactlyMeasuredNearUnitEffectSurvivesTheEdgeFold() {
        var x = ScientificFormula.input(0);
        var formula = x.multiply(ScientificFormula.literal(1.0000007));
        var model = new EquationModel("scale", formula.expression(), 3, 1, formula);
        double[][] inputs = {{2}, {3}, {5}, {7}};
        double[] targets = {2, 3, model.predict(inputs[2]), model.predict(inputs[3])};
        var ranked = ModelValidation.rank(List.of(model), inputs, targets, INTERIOR, EDGE);
        assertTrue(SimpleConstantSearch.validate(ranked, inputs, targets, INTERIOR, EDGE).isEmpty());
        var distant = x.pow(ScientificFormula.literal(.50001));
        assertNull(SimpleConstantSearch.variant(new EquationModel("power", distant.expression(), 3, distant)));
    }

    @Test
    void theNativePowerFamilyPreservesItsRawFitAndSignedDomain() {
        double[][] inputs = new double[81][1];
        double[] targets = new double[inputs.length];
        for (int i = 0; i < targets.length; i++) {
            double x = .2 + i / 37.0;
            inputs[i][0] = x;
            targets[i] = 1.0000003 * Math.pow(x, .5 + 2e-7);
        }
        var model = PowerProductSearch.fit(inputs, targets).stream().filter(m -> m.family().equals("power_product"))
                .findFirst().orElseThrow();
        var bound = SimpleConstantSearch.variant(model);
        assertNotNull(bound);
        assertEquals(4, bound.predict(new double[]{16}), 1e-14);
        assertTrue(Double.isNaN(bound.predict(new double[]{-16})));
        assertEquals(0, bound.predict(new double[]{0}));
        assertEquals(0, bound.fittedParameterCount());
        assertNotEquals(bound.expression(), model.expression());
        assertTrue(Arrays.stream(inputs).allMatch(row -> Double.isFinite(model.predict(row))));
    }
}
