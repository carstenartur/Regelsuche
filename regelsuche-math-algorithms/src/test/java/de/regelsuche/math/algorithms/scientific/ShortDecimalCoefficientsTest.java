package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static de.regelsuche.math.algorithms.scientific.ShortDecimalCoefficients.compatible;
import static de.regelsuche.math.algorithms.scientific.ShortDecimalCoefficients.variant;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShortDecimalCoefficientsTest {
    private static final double FITTED = -7.280560000000002;
    private static final double CLEAN = -7.28056;

    private static EquationModel model(ScientificFormula formula) {
        return new EquationModel("example", formula.expression(), formula.boundedOperationCount() + 1, 1, formula);
    }

    @Test
    void recoversSignedNonintegerAndRetainsFitMetadataAndOriginalModel() {
        var raw = model(literal(FITTED).multiply(input(0)));
        var rounded = variant(raw);
        assertEquals("short_decimal_example", rounded.family());
        assertEquals(raw.fittedParameterCount(), rounded.fittedParameterCount());
        assertEquals(raw.complexity(), rounded.complexity());
        assertEquals(FITTED, raw.predict(new double[]{1}));
        assertEquals(CLEAN, rounded.predict(new double[]{1}));
        assertNull(variant(rounded));
        assertTrue(compatible(raw, rounded, new double[][]{{1}, {-2}}, new double[]{FITTED, -2 * CLEAN},
                new int[]{0, 1}));
    }

    @Test
    void observesTheSignificantDigitLimitAndActualRepresentableDistances() {
        double tenDigits = 1.234567891;
        assertEquals(tenDigits, variant(model(literal(Math.nextUp(tenDigits)))).predict(new double[0]));
        assertNull(variant(model(literal(Math.nextUp(1.2345678912)))));
        double nearOne = 1;
        for (int i = 0; i < 16; i++) nearOne = Math.nextDown(nearOne);
        assertEquals(1.0, variant(model(literal(nearOne))).predict(new double[0]));
        assertNull(variant(model(literal(Math.nextDown(nearOne)))));
        assertNull(variant(model(literal(10_000_000_000_000_002d))));
    }

    @Test
    void preservesExponentSubtreesAndTinyOffsetsWithoutCancellingTerms() {
        var exponent = literal(Math.nextUp(2.0)).add(input(1));
        var powered = input(0).pow(exponent);
        assertNull(variant(model(powered)));
        var raw = model(literal(FITTED).multiply(powered).add(literal(Double.MIN_VALUE)));
        var rounded = variant(raw);
        var expected = literal(CLEAN).multiply(powered).add(literal(Double.MIN_VALUE));
        assertEquals(expected.expression(), rounded.expression());
        assertTrue(Double.isNaN(rounded.predict(new double[]{-1, 0})));
        assertEquals(Double.MIN_VALUE, rounded.predict(new double[]{0, 0}));
        assertNull(variant(model(literal(-0.0))));
        assertNull(variant(model(literal(1e-18))));
    }

    @Test
    void skipsUnfittedOpaqueAndSignalModels() {
        var f = literal(FITTED).multiply(input(0));
        assertNull(variant(new EquationModel("exact", f.expression(), 2, 0, f)));
        assertNull(variant(new EquationModel("unknown", f.expression(), 2, f)));
        assertNull(variant(new EquationModel("opaque", f.expression(), 2, 1, f::applyAsDouble)));
        assertNull(variant(new EquationModel("signal", f.expression(), 2, 1, f,
                new SignalComponent.Power(0, 1, 2, 1))));
    }

    @Test
    void rejectsCancellationAndAmplificationEvenIfTheChangedOutputMatchesTheTarget() {
        var difference = input(0).add(literal(FITTED));
        var raw = model(difference);
        var rounded = variant(raw);
        double[][] x = {{0}, {-CLEAN}, {Math.nextUp(-CLEAN)}, {-CLEAN + 1e-10}};
        double[] y = {CLEAN, 0, 1, rounded.predict(x[3])};
        assertTrue(compatible(raw, rounded, x, y, new int[]{0}));
        assertFalse(compatible(raw, rounded, x, y, new int[]{0, 1}));
        assertFalse(compatible(raw, rounded, x, y, new int[]{2}));
        assertTrue(raw.predict(x[3]) > 0 && rounded.predict(x[3]) > 0);
        assertFalse(compatible(raw, rounded, x, y, new int[]{3}));
        var inverse = model(literal(1).divide(difference));
        var revised = variant(inverse);
        assertFalse(compatible(inverse, revised, x, y, new int[]{1}));
        assertFalse(compatible(inverse, revised, x, y, new int[]{2}));
    }

    @Test
    void rejectsNonfiniteErrorsAndWorseningOnTinyTargets() {
        var raw = model(literal(Math.nextDown(1.0)));
        var rounded = variant(raw);
        double[][] x = {{}};
        int[] first = {0};
        assertFalse(compatible(raw, rounded, x, new double[]{0}, first));
        assertFalse(compatible(raw, rounded, x, new double[]{1e-200}, first));
        assertFalse(compatible(raw, rounded, x, new double[]{Double.NaN}, first));
        assertFalse(compatible(raw, rounded, x, new double[]{1}, new int[0]));
        var largest = model(literal(Double.MAX_VALUE));
        assertFalse(compatible(largest, largest, x, new double[]{-Double.MAX_VALUE}, first));
    }
}
