package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LocalPolynomialDerivativesTest {
    @Test void sortedIrregularLocalFitsRecoverPolynomialDerivativesIncludingBoundaries() {
        int rows = 35;
        var x = new double[rows][1];
        var y = new double[rows];
        for (int i = 0; i < rows; i++) {
            double v = -1.3 + 0.04 * i + 0.0015 * i * i;
            x[rows - 1 - i][0] = v;
            y[rows - 1 - i] = 4 - 2 * v + 3 * v * v - 0.75 * v * v * v;
        }
        for (int order = 1; order <= 2; order++) {
            var result = LocalPolynomialDerivatives.estimate(x, y, order, LocalPolynomialDerivatives.Limits.defaults());
            assertEquals(LocalPolynomialDerivatives.Status.ESTIMATED, result.status());
            var estimates = result.estimates().orElseThrow();
            var sorted = estimates.measurements();
            var derivative = estimates.targets();
            for (int i = 0; i < rows; i++) {
                double v = sorted[i][0];
                assertEquals(order == 1 ? -2 + 6 * v - 2.25 * v * v : 6 - 4.5 * v, derivative[i], 2e-10);
                if (i > 0) assertTrue(v > sorted[i - 1][0]);
            }
            assertEquals(rows, result.diagnostics().localFits());
            assertEquals(rows * 9L * 5, result.diagnostics().designCells());
            assertEquals(rows * 9L, result.diagnostics().responseSamples());
            derivative[0] = Double.NaN;
            assertTrue(Double.isFinite(estimates.targets()[0]));
        }
    }

    @Test void boundedEstimationRejectsDuplicateMultivariateAndNonfiniteInputs() {
        var x = new double[][]{{0}, {1}, {2}, {2}, {4}};
        var y = new double[]{0, 1, 4, 4, 16};
        var limits = new LocalPolynomialDerivatives.Limits(5, 2, 5, 100);
        assertEquals(LocalPolynomialDerivatives.Status.INVALID_DATA, LocalPolynomialDerivatives.estimate(x, y, 1, limits).status());
        x[3][0] = 3;
        x[2] = new double[]{2, 1};
        assertEquals(LocalPolynomialDerivatives.Status.INVALID_DATA, LocalPolynomialDerivatives.estimate(x, y, 1, limits).status());
        x[2] = new double[]{Double.NaN};
        assertEquals(LocalPolynomialDerivatives.Status.INVALID_DATA, LocalPolynomialDerivatives.estimate(x, y, 1, limits).status());
        x[2][0] = 2;
        var small = new LocalPolynomialDerivatives.Limits(5, 2, 5, 20);
        var stopped = LocalPolynomialDerivatives.estimate(x, y, 1, small);
        assertEquals(LocalPolynomialDerivatives.Status.WORK_LIMIT, stopped.status());
        assertEquals(1, stopped.diagnostics().localFits());
        assertEquals(15, stopped.diagnostics().designCells());
        assertTrue(stopped.estimates().isEmpty());
        var disabled = LocalPolynomialDerivatives.estimate(x, y, 1, new LocalPolynomialDerivatives.Limits(5, 2, 5, 0));
        assertEquals(LocalPolynomialDerivatives.Status.DISABLED, disabled.status());
        assertEquals(0, disabled.diagnostics().validatedRows());
        assertEquals(0, disabled.diagnostics().localFits());
    }

    @Test void largeTargetOffsetDoesNotLeakIntoTheDerivative() {
        var x = new double[21][1];
        var y = new double[21];
        for (int i = 0; i < x.length; i++) { x[i][0] = 1000 + i / 20.0; y[i] = 1e8 + 3 * x[i][0]; }
        var result = LocalPolynomialDerivatives.estimate(x, y, 1, LocalPolynomialDerivatives.Limits.defaults());
        assertEquals(LocalPolynomialDerivatives.Status.ESTIMATED, result.status());
        for (double d : result.estimates().orElseThrow().targets()) assertEquals(3, d, 4e-6);
    }

    @Test void distantLargeTargetsDoNotEraseFiniteLocalQuadraticDerivatives() {
        var x = new double[601][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = Math.scalb(1.0, i - 300);
            y[i] = x[i][0] * x[i][0];
        }
        for (int order = 1; order <= 2; order++) {
            var result = LocalPolynomialDerivatives.estimate(x, y, order, LocalPolynomialDerivatives.Limits.defaults());
            assertEquals(LocalPolynomialDerivatives.Status.ESTIMATED, result.status(), result.detail());
            var derivative = result.estimates().orElseThrow().targets();
            for (int i = 0; i < x.length; i++) {
                double expected = order == 1 ? 2 * x[i][0] : 2;
                assertEquals(expected, derivative[i], expected * 1e-8, "order " + order + " at row " + i);
            }
            assertEquals(601, result.diagnostics().localFits());
            assertEquals(5409, result.diagnostics().responseSamples());
            assertEquals(27045, result.diagnostics().designCells());
        }
    }

    @Test void derivativeRestorationAvoidsAnOverflowingIntermediateProduct() {
        var x = new double[9][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double coordinate = i / 8.0;
            x[i][0] = 1e160 * coordinate;
            y[i] = 1.7e308 * coordinate * coordinate;
        }
        var result = LocalPolynomialDerivatives.estimate(x, y, 2, LocalPolynomialDerivatives.Limits.defaults());
        assertEquals(LocalPolynomialDerivatives.Status.ESTIMATED, result.status(), result.detail());
        for (double derivative : result.estimates().orElseThrow().targets()) assertEquals(3.4e-12, derivative, 3.4e-20);
    }

    @Test void anUnrepresentableNormalizedLocalDifferenceIsAnExplicitFailure() {
        var x = new double[9][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) x[i][0] = i;
        y[0] = 1e-200;
        y[8] = 1e200;
        var result = LocalPolynomialDerivatives.estimate(x, y, 1, LocalPolynomialDerivatives.Limits.defaults());
        assertEquals(LocalPolynomialDerivatives.Status.NUMERICAL_FAILURE, result.status());
        assertTrue(result.estimates().isEmpty());
    }
}
