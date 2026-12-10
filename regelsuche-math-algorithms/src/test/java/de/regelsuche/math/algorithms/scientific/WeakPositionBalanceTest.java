package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WeakPositionBalanceTest {
    @Test void preservesConstantAccelerationOnAnIrregularGrid() {
        double[] times = {2, 2.07, 2.4, 2.9, 3.2, 4};
        double[] positions = new double[times.length];
        double[][] features = new double[times.length][2];
        for (int i = 0; i < times.length; i++) {
            double t = times[i] - times[0];
            positions[i] = 7 - 3 * t + 2 * t * t;
            features[i][0] = 1;
            features[i][1] = 5;
        }
        var row = WeakPositionBalance.fitRow(times, positions, features);
        assertEquals(4, row.accelerationMoment(), 2e-13);
        assertEquals(1, row.averagedFeatures()[0], 1e-15);
        assertEquals(5, row.averagedFeatures()[1], 1e-14);
    }

    @Test void annihilatesAffineMotionAndRespectsAffineCoordinateChanges() {
        double[] times = {1, 1.15, 1.8, 2, 2.9, 3};
        double[] positions = new double[times.length], affine = new double[times.length];
        double[][] features = new double[times.length][1];
        for (int i = 0; i < times.length; i++) {
            positions[i] = Math.sin(times[i]);
            affine[i] = -7 + 3 * times[i];
            features[i][0] = 1;
        }
        double original = WeakPositionBalance.fitRow(times, positions, features).accelerationMoment();
        assertEquals(0, WeakPositionBalance.fitRow(times, affine, features).accelerationMoment(), 2e-14);
        for (int i = 0; i < times.length; i++) positions[i] = -2 * positions[i] + affine[i];
        assertEquals(-2 * original, WeakPositionBalance.fitRow(times, positions, features).accelerationMoment(), 3e-14);
    }

    @Test void reportsTheActualIndependentPositionNoiseGain() {
        int samples = 41;
        double interval = .01;
        double[] times = new double[samples], positions = new double[samples];
        double[][] features = new double[samples][1];
        for (int i = 0; i < samples; i++) { times[i] = i * interval; features[i][0] = 1; }
        var row = WeakPositionBalance.fitRow(times, positions, features);
        double measured = 0;
        for (int i = 0; i < samples; i++) {
            positions[i] = 1;
            measured = Math.hypot(measured, WeakPositionBalance.fitRow(times, positions, features).accelerationMoment());
            positions[i] = 0;
        }
        assertEquals(measured, row.positionNoiseGain(), measured * 2e-14);
        double centralDifferenceGain = Math.sqrt(6) / (interval * interval);
        assertTrue(row.positionNoiseGain() < centralDifferenceGain / 100);
    }

    @Test void preservesInputsAndDefendsTheReturnedFeatures() {
        double[] times = {0, 1, 2}, positions = {0, 1, 4};
        double[][] features = {{1}, {2}, {3}};
        var row = WeakPositionBalance.fitRow(times, positions, features);
        assertEquals(2, row.averagedFeatures()[0]);
        row.averagedFeatures()[0] = 99;
        features[1][0] = 12;
        positions[1] = 44;
        assertEquals(2, row.averagedFeatures()[0]);
        assertEquals(2, row.accelerationMoment());
        assertEquals(1, times[1]);
    }

    @Test void rejectsInvalidGridsShapesAndNonfiniteArithmetic() {
        assertThrows(IllegalArgumentException.class, () -> WeakPositionBalance.fitRow(
                new double[] {0, 1, 1}, new double[3], new double[3][1]));
        assertThrows(IllegalArgumentException.class, () -> WeakPositionBalance.fitRow(
                new double[] {0, 1, 2}, new double[2], new double[3][1]));
        assertThrows(IllegalArgumentException.class, () -> WeakPositionBalance.fitRow(
                new double[] {0, 1, 2}, new double[3], new double[][] {{1}, {1, 2}, {1}}));
        assertThrows(IllegalArgumentException.class, () -> WeakPositionBalance.fitRow(
                new double[] {0, 1, 2}, new double[] {0, Double.NaN, 0}, new double[3][1]));
        assertThrows(ArithmeticException.class, () -> WeakPositionBalance.fitRow(
                new double[] {0, Double.MIN_VALUE, 2 * Double.MIN_VALUE}, new double[] {0, 1, 4}, new double[3][1]));
        // A representable acceleration must not silently become zero after weight underflow.
        assertThrows(ArithmeticException.class, () -> WeakPositionBalance.fitRow(
                new double[] {0, 1e200, 2e200}, new double[] {0, 1e200, 4e200}, new double[3][1]));
        assertThrows(ArithmeticException.class, () -> WeakPositionBalance.fitRow(
                new double[] {0, 1e161, 2e161}, new double[] {0, 1e161, 4e161}, new double[3][1]));
        assertThrows(ArithmeticException.class, () -> WeakPositionBalance.fitRow(
                new double[] {0, 1e-300, .5, 1}, new double[4], new double[4][1]));
    }
}
