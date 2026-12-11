package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WeakTestFunctionsTest {
    @Test void spectralWeightsAnnihilateAffineTrendsAndRetainSignedForceMoments() {
        double[] times = new double[81];
        double[] affine = new double[81];
        double[][] features = new double[81][1];
        for (int i = 0; i < times.length; i++) {
            times[i] = Math.pow(i / 80.0, 1.15);
            affine[i] = 3 + 2 * times[i];
            features[i][0] = Math.cos(2 * Math.PI * times[i]);
        }
        for (var function : WeakTestFunctions.spectralFamily(3)) {
            var weights = WeakTestFunctions.weights(times, function);
            double constant = 0, slope = 0;
            for (int i = 0; i < times.length; i++) {
                constant += weights.target()[i];
                slope += weights.target()[i] * times[i];
            }
            assertEquals(0, constant, 1e-10);
            assertEquals(0, slope, 1e-10);
            assertEquals(0, WeakTestFunctions.row(times, affine, features, function).accelerationMoment(), 1e-10);
            assertTrue(Double.isFinite(weights.positionNoiseGain()));
        }
        var cosine = new WeakTestFunctions.Function(WeakTestFunctions.Family.COSINE, 1);
        assertTrue(WeakTestFunctions.row(times, affine, features, cosine).averagedFeatures()[0] > .3);
        assertThrows(IllegalArgumentException.class, () -> WeakTestFunctions.spectralFamily(17));
        assertThrows(IllegalArgumentException.class,
                () -> WeakTestFunctions.weights(new double[] {0, .5, 1}, cosine));
    }

    @Test void polynomialModeMatchesExistingDiscreteBalanceAndSingleNoisePerturbation() {
        double[] times = {0, .1, .3, .7, 1};
        double[] positions = {0, .01, .09, .49, 1};
        double[][] features = {{2}, {2}, {2}, {2}, {2}};
        var function = WeakTestFunctions.Function.polynomial();
        var expected = WeakPositionBalance.fitRow(times, positions, features);
        var actual = WeakTestFunctions.row(times, positions, features, function);
        assertEquals(expected.accelerationMoment(), actual.accelerationMoment(), 1e-12);
        assertEquals(expected.positionNoiseGain(), actual.positionNoiseGain(), 1e-12);
        positions[2] += .001;
        double change = WeakTestFunctions.row(times, positions, features, function).accelerationMoment()
                - actual.accelerationMoment();
        assertEquals(.001 * WeakTestFunctions.weights(times, function).target()[2], change, 1e-12);
    }
}
