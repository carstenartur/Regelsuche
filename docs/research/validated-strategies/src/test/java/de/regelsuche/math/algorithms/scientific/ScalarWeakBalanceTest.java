package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScalarWeakBalanceTest {
    @Test void firstOrderCompactMomentPreservesLinearGraphsOnIrregularWindows() {
        double[] x = {-2, -1.93, -1.4, -.8, .2, .5};
        double[] y = new double[x.length];
        double[][] features = new double[x.length][2];
        for (int i = 0; i < x.length; i++) {
            y[i] = 17 - 3 * x[i];
            features[i][0] = 1;
            features[i][1] = -4;
        }
        var row = ScalarWeakBalance.fitRow(x, y, features);
        assertEquals(-3, row.derivativeMoment(), 2e-14);
        assertArrayEquals(new double[]{1, -4}, row.averagedFeatures(), 2e-14);
    }

    @Test void compactBoundaryTermsRemoveTranslationsAndReportActualNoiseGain() {
        double[] x = {-1, -.6, -.2, .15, .55, 1};
        double[] y = new double[x.length];
        double[][] features = new double[x.length][1];
        for (int i = 0; i < y.length; i++) { y[i] = Math.sin(x[i]); features[i][0] = 1; }
        var original = ScalarWeakBalance.fitRow(x, y, features);
        for (int i = 0; i < y.length; i++) y[i] += 13;
        assertEquals(original.derivativeMoment(), ScalarWeakBalance.fitRow(x, y, features).derivativeMoment(), 2e-14);
        double measuredGain = 0;
        for (int j = 0; j < y.length; j++) {
            var impulse = new double[y.length];
            impulse[j] = 1;
            measuredGain = Math.hypot(measuredGain, ScalarWeakBalance.fitRow(x, impulse, features).derivativeMoment());
        }
        assertEquals(measuredGain, original.observationNoiseGain(), 2e-14);
        original.averagedFeatures()[0] = 100;
        assertEquals(1, original.averagedFeatures()[0]);
    }

    @Test void reversingGraphAndInputScaleHasTheExpectedDerivativeUnits() {
        double[] x = {0, .1, .4, .9, 1}, transformed = new double[x.length];
        double[] y = {2, 1.8, 1.2, .2, 0};
        double[][] features = {{1}, {1}, {1}, {1}, {1}};
        for (int i = 0; i < x.length; i++) transformed[i] = 7 + 4 * x[i];
        var row = ScalarWeakBalance.fitRow(x, y, features);
        var changed = ScalarWeakBalance.fitRow(transformed, y, features);
        assertEquals(row.derivativeMoment() / 4, changed.derivativeMoment(), 2e-14);
        assertEquals(row.observationNoiseGain() / 4, changed.observationNoiseGain(), 2e-14);
    }

    @Test void rejectsUnusableWindowsAndNonfiniteArithmetic() {
        assertThrows(IllegalArgumentException.class, () -> ScalarWeakBalance.fitRow(
                new double[]{0, 1, 1}, new double[3], new double[3][1]));
        assertThrows(IllegalArgumentException.class, () -> ScalarWeakBalance.fitRow(
                new double[]{0, 1, 2}, new double[]{0, Double.NaN, 1}, new double[3][1]));
        assertThrows(ArithmeticException.class, () -> ScalarWeakBalance.fitRow(
                new double[]{0, Double.MIN_VALUE, 2 * Double.MIN_VALUE}, new double[]{0, 1, 2}, new double[3][1]));
        assertTrue(ScalarWeakBalance.fitRow(new double[]{0, 1, 2}, new double[3], new double[3][1])
                .observationNoiseGain() > 0);
    }
}
