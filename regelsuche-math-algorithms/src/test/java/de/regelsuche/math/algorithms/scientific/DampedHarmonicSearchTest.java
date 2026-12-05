package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DampedHarmonicSearchTest {
    private static double response(double time) {
        return 13 + 0.4 * time - 0.07 * time * time
                + 2.1 * Math.exp(-0.32 * time) * Math.sin(3.47 * time - 1.13);
    }

    @Test
    void recoversTheRateAndFrequencyInPhysicalUnitsAndPredictsLaterMeasurements() {
        var random = new Random(1741151);
        // The observed instrument axis has an arbitrary origin and runs three times faster than time.
        double[][] x = random.doubles(152, -1, 8).mapToObj(t -> new double[] {17, 735 + 3 * t}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(row -> response((row[1] - 735) / 3)).toArray();
        var model = ResidualSpectrumSearch.fit(x, y, true).stream().filter(m -> m.family().equals("damped_harmonic"))
                .findFirst().orElseThrow();
        var component = (SignalComponent.Damped) model.signalComponent().orElseThrow();
        assertEquals(1, component.coordinate());
        assertEquals(0.32 / 3, component.decayRate(), 1e-10);
        assertEquals(3.47 / 3, component.angularFrequency(), 1e-10);
        assertEquals(Arrays.stream(x).mapToDouble(row -> row[1]).min().orElseThrow(), component.minimum());
        assertEquals(Arrays.stream(x).mapToDouble(row -> row[1]).max().orElseThrow(), component.maximum());
        for (double t : random.doubles(160, 8, 13).toArray()) {
            assertEquals(response(t), model.predict(new double[] {17, 735 + 3 * t}), 1e-10);
        }
        assertTrue(ResidualSpectrumSearch.fit(x, y).stream().noneMatch(m -> m.family().equals(model.family())));
    }

    @Test
    void modestNoiseStillAllowsForecastingOnNewPoints() {
        var random = new Random(719283);
        double[][] x = random.doubles(224, 0.0, 12.0).mapToObj(t -> new double[] {t}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(row -> law(row[0]) + 0.02 * random.nextGaussian()).toArray();
        var model = ResidualSpectrumSearch.fit(x, y, true).stream().filter(m -> m.family().equals("damped_harmonic"))
                .findFirst().orElseThrow();
        var component = (SignalComponent.Damped) model.signalComponent().orElseThrow();
        assertEquals(0.13, component.decayRate(), 0.012);
        assertEquals(2.09, component.angularFrequency(), 0.015);
        for (double t : random.doubles(160, 12, 15).toArray()) {
            assertEquals(law(t), model.predict(new double[] {t}), 0.08);
        }
    }

    @Test
    void combinesDecayAndSignedFrequencyDriftAfterASimplerFit() {
        var random = new Random(149731);
        double[][] x = random.doubles(224, 0, 10).mapToObj(t -> new double[] {t}).toArray(double[][]::new);
        for (double acceleration : new double[] {-0.37, 0.29}) {
            double[] y = Arrays.stream(x).mapToDouble(row -> dampedChirp(row[0], acceleration)).toArray();
            var candidates = ResidualSpectrumSearch.fit(x, y, true);
            assertTrue(candidates.stream().anyMatch(m -> m.family().equals("linear_chirp") || m.family().equals("damped_harmonic")));
            var model = candidates.stream().filter(m -> m.family().equals("damped_chirp")).findFirst().orElseThrow();
            var component = (SignalComponent.DampedChirp) model.signalComponent().orElseThrow();
            double midpoint = 0.5 * (component.minimum() + component.maximum());
            assertEquals(4.71 + acceleration * midpoint, component.angularFrequencyAtMidpoint(), 1e-10);
            assertEquals(acceleration, component.angularAcceleration(), 1e-10);
            assertEquals(0.14, component.decayRate(), 1e-10);
            for (double t : random.doubles(160, 10, 15).toArray()) {
                assertEquals(dampedChirp(t, acceleration), model.predict(new double[] {t}), 1e-10);
            }
        }
    }

    private static double dampedChirp(double t, double acceleration) {
        return 0.98 - 0.12 * t + 1.87 * Math.exp(-0.14 * t) * Math.cos(4.71 * t + 0.5 * acceleration * t * t - 0.79);
    }

    private static double law(double t) {
        return 3.7 + 1.3 * Math.exp(-0.13 * t) * Math.cos(2.09 * t + 1);
    }

    @Test
    void fittingMoreResolvedCyclesEnablesTheHigherBandOnlyWithEnoughObservations() {
        var random = new Random(932111);
        var dense = jitteredGrid(228, random);
        var sparse = jitteredGrid(70, random);
        for (double[][] x : List.of(dense, sparse)) {
            double[] y = Arrays.stream(x).mapToDouble(row -> fastDecay(row[0])).toArray();
            var models = ResidualSpectrumSearch.fit(x, y, true).stream()
                    .filter(m -> m.signalComponent().orElseThrow() instanceof SignalComponent.Damped d
                            && Math.abs(d.angularFrequency() - 13.47) < 0.01).toList();
            if (x == sparse) {
                assertTrue(models.isEmpty());
            } else {
                var model = models.getFirst();
                assertEquals(0.17, ((SignalComponent.Damped) model.signalComponent().orElseThrow()).decayRate(), 1e-9);
                for (double t : random.doubles(128, 10, 14).toArray()) {
                    assertEquals(fastDecay(t), model.predict(new double[] {t}), 1e-9);
                }
                assertTrue(ResidualSpectrumSearch.fit(x, y).stream().noneMatch(m ->
                        m.signalComponent().orElseThrow() instanceof SignalComponent.Periodic p
                                && p.angularFrequencies().stream().anyMatch(omega -> Math.abs(omega - 13.47) < 0.01)));
            }
        }
    }

    private static double[][] jitteredGrid(int size, Random random) {
        double[][] x = new double[size][1];
        for (int i = 0; i < size; i++) x[i][0] = -2 + 12.0 * (i + 0.2 * random.nextDouble()) / size;
        return x;
    }

    private static double fastDecay(double t) {
        return 0.46 + 0.04 * t + 1.55 * Math.exp(-0.17 * t) * Math.cos(13.47 * t + 0.93);
    }

    @Test
    void stationaryWavesAndUncorrelatedNoiseDoNotAcquireDamping() {
        var random = new Random(62891);
        double[][] x = random.doubles(152, 0, 12).mapToObj(t -> new double[] {t}).toArray(double[][]::new);
        double[] stationary = Arrays.stream(x).mapToDouble(row -> 1.7 - 1.2 * Math.cos(3.712 * row[0])).toArray();
        double[] beating = Arrays.stream(x).mapToDouble(row -> Math.sin(2.7 * row[0]) + 0.8 * Math.sin(4.1 * row[0])).toArray();
        assertTrue(ResidualSpectrumSearch.fit(x, beating, true).stream().noneMatch(m -> m.family().equals("damped_chirp")));
        double[] noise = random.ints(x.length, -10, 11).asDoubleStream().toArray();
        for (var y : List.of(stationary, noise)) {
            assertTrue(ResidualSpectrumSearch.fit(x, y, true).stream().noneMatch(m -> m.family().equals("damped_harmonic")));
        }
    }
}
