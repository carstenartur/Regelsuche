package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class OutputPowerSearchTest {
    private final EquationModel linear = new EquationModel("test", "x0", 1, 0, x -> x[0]);

    @Test
    void aRealSquareRootAdmitsZeroAndExposesAnUndefinedRadicand() {
        var root = OutputPowerSearch.wrap(linear, -1, true);
        assertEquals("sqrt_additive", root.family());
        assertEquals("-sqrt(x0)", root.expression());
        assertEquals(4, root.complexity());
        assertEquals(0, root.fittedParameterCount());
        assertEquals(-2, root.predict(new double[] {4}));
        assertEquals(-0.0, root.predict(new double[] {0}));
        assertTrue(Double.isNaN(root.predict(new double[] {-1})));
        assertTrue(Double.isNaN(root.predict(new double[] {Double.POSITIVE_INFINITY})));
    }

    @Test
    void aSquaredExpressionAcceptsNegativeInnerValuesAndRequiresARepresentableResult() {
        var square = OutputPowerSearch.wrap(linear, 1, false);
        assertEquals("squared_additive", square.family());
        assertEquals("(x0)**2", square.expression());
        assertEquals(4, square.complexity());
        assertEquals(0, square.fittedParameterCount());
        assertEquals(9, square.predict(new double[] {-3}));
        assertEquals(0.0, square.predict(new double[] {-0.0}));
        assertEquals(Double.MIN_VALUE, square.predict(new double[] {Math.scalb(1.0, -537)}));
        for (double x : new double[] {Double.MIN_VALUE, Double.MAX_VALUE, Double.NaN}) {
            assertTrue(Double.isNaN(square.predict(new double[] {x})));
        }
    }

    @Test
    void fitSignAllowsZeroAndRejectsMixedSignsOrAllZero() {
        double[][] x = new double[96][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i / 32.0;
            y[i] = x[i][0] * x[i][0];
        }
        assertTrue(fit(x, y).stream().anyMatch(m -> m.family().equals("squared_additive")));
        y[0] = -1;
        assertTrue(fit(x, y).isEmpty());
        Arrays.fill(y, 0);
        assertTrue(fit(x, y).isEmpty());
    }

    @Test
    void anUnrepresentableTransformedTrainingTargetExcludesAllRootCandidates() {
        double[][] x = new double[96][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i / 32.0;
            y[i] = 1 + x[i][0];
        }
        for (double extreme : List.of(Double.MIN_VALUE, Double.MAX_VALUE)) {
            y[0] = extreme;
            assertTrue(fit(x, y).stream().noneMatch(m -> m.family().equals("sqrt_additive")));
        }
    }

    private static List<EquationModel> fit(double[][] x, double[] y) {
        return OutputPowerSearch.fit(x, y, (free, restricted) -> {});
    }
}
