package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class StructuredHornerFormulaTest {
    @Test void typedLoopAndPortableReplayPreserveOriginalNormalizedHornerArithmetic() {
        var random = new Random(0x484f524e45524cL);
        double[] special = {0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE,
                Double.MAX_VALUE, -Double.MAX_VALUE, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, Double.NaN, .5, Math.nextUp(.5), Math.nextDown(.5)};
        for (int degree = 1; degree <= 3; degree++) {
            for (double origin : new double[]{0, -0.0, .5, -12.75, 1e100}) {
                double scale = origin == 1e100 ? 1e99 : .4365079365079365;
                double[] coefficients = new double[degree + 1];
                for (int j = 0; j <= degree; j++) coefficients[j] = random.nextDouble(-4, 4);
                var formula = ScientificFormula.horner(ScientificFormula.normalizedInput(0, origin, scale), coefficients);
                var replay = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 1);
                assertEquals(2 + 2 * degree, formula.directOperationCount());
                for (int i = 0; i < 512 + special.length; i++) {
                    double argument = i < special.length ? special[i] : Double.longBitsToDouble(random.nextLong());
                    double t = (argument - origin) / scale;
                    double expected = coefficients[degree];
                    for (int j = degree - 1; j >= 0; j--) expected = expected * t + coefficients[j];
                    assertSameValue(expected, formula.applyAsDouble(new double[]{argument}));
                    assertSameValue(expected, replay.applyAsDouble(new double[]{argument}));
                }
            }
        }
    }

    @Test void coefficientsAreCopiedAndOpaqueCoordinatesDoNotGainTransportAuthority() {
        double[] coefficients = {1, 2, 3};
        var formula = ScientificFormula.horner(ScientificFormula.input(0), coefficients);
        coefficients[0] = 100;
        assertEquals(17, formula.applyAsDouble(new double[]{2}));
        var calls = new AtomicInteger();
        var opaque = ScientificFormula.input(0).withDirectEvaluator(row -> {
            calls.incrementAndGet();
            return row[0] + 1;
        }, 1);
        var opaquePolynomial = ScientificFormula.horner(opaque, new double[]{1, 2, 3});
        assertEquals(34, opaquePolynomial.applyAsDouble(new double[]{2}));
        assertEquals(1, calls.get());
        assertFalse(opaquePolynomial.portableTree().isPresent());
        assertTrue(ScientificFormula.horner(opaque, new double[]{1}).portableTree().isPresent());
        assertThrows(IllegalArgumentException.class,
                () -> ScientificFormula.horner(ScientificFormula.input(0), new double[0]));
        assertThrows(IllegalArgumentException.class,
                () -> ScientificFormula.horner(ScientificFormula.input(0), new double[33]));
    }

    private static void assertSameValue(double expected, double actual) {
        if (Double.isNaN(expected)) assertTrue(Double.isNaN(actual));
        else assertEquals(Double.doubleToRawLongBits(expected), Double.doubleToRawLongBits(actual));
    }
}
