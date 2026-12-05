package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ChirpSearchTest {
    private static final double ORIGIN = 1742;

    private static double expected(double x, double unit, double acceleration) {
        double t = (x - ORIGIN) / unit;
        return 3.7 + 0.26 * t - 0.014 * t * t + 1.25 * Math.sin(0.37 + 3.3 * t + 0.5 * acceleration * t * t);
    }

    private static double[][] times(double unit) {
        return new Random(737219).doubles(192, -5, 5).mapToObj(t -> new double[] {ORIGIN + unit * t})
                .toArray(double[][]::new);
    }

    @Test
    void detectsRisingAndFallingFrequencyAndReturnsPhysicalRatesAcrossCoordinateScales() {
        for (double acceleration : new double[] {-0.32, 0.32}) {
            for (double unit : new double[] {0.4, 2.5}) {
                double[][] x = times(unit);
                double[] response = Arrays.stream(x).mapToDouble(row -> expected(row[0], unit, acceleration)).toArray();
                var chirps = ResidualSpectrumSearch.fit(x, response, true).stream()
                        .filter(m -> m.family().equals("linear_chirp")).toList();
                assertEquals(1, chirps.size());
                var model = chirps.getFirst();
                var component = (SignalComponent.Chirp) model.signalComponent().orElseThrow();
                double midpoint = component.minimum() * 0.5 + component.maximum() * 0.5;
                assertEquals((3.3 + acceleration * (midpoint - ORIGIN) / unit) / unit,
                        component.angularFrequencyAtMidpoint(), 1e-8);
                assertEquals(acceleration / (unit * unit), component.angularAcceleration(), 1e-8);
                assertTrue(maximumError(model, unit, acceleration) < 1e-8);
            }
        }
    }

    private static double maximumError(EquationModel model, double unit, double acceleration) {
        double error = 0;
        for (int i = 0; i < 221; i++) {
            double time = ORIGIN + (-7.0 + 14.0 * i / 220) * unit;
            error = Math.max(error, Math.abs(model.predict(new double[] {time}) - expected(time, unit, acceleration)));
        }
        return error;
    }

    @Test
    void recoversFrequencyDriftUnderNoiseWithoutClaimingDriftOnAStationaryWave() {
        double[][] x = times(1);
        var noise = new Random(2983329);
        double[] noisy = Arrays.stream(x).mapToDouble(row -> expected(row[0], 1, 0.32) + 0.02 * noise.nextGaussian())
                .toArray();
        var chirp = ResidualSpectrumSearch.fit(x, noisy, true).stream()
                .filter(m -> m.family().equals("linear_chirp")).findFirst().orElseThrow();
        assertTrue(maximumError(chirp, 1, 0.32) < 0.12);
        double[] stationary = Arrays.stream(x).mapToDouble(row -> expected(row[0], 1, 0)).toArray();
        assertTrue(ResidualSpectrumSearch.fit(x, stationary, true).stream().noneMatch(m -> m.family().equals("linear_chirp")));
    }
}
