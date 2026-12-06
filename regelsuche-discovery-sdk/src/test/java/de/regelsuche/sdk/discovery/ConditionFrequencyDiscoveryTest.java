package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConditionFrequencyDiscoveryTest {
    @Test
    void learnsOrientedFrequencyDifferencesAndPredictsAtNewSettingsAndLaterTimes() {
        checkTransfer(false);
    }

    @Test
    void learnsAProductFrequencyFromNoisyObservationsWithTheSameSearch() {
        checkTransfer(true);
    }

    @Test
    void learnsCarrierAcrossOppositePhaseReplicatesAndValidatesByDistinctSetting() {
        int settings = 16, repeats = 2, samples = 70;
        double[][] x = new double[settings * repeats * samples][2];
        double[] y = new double[x.length];
        long[] series = new long[x.length];
        for (int setting = 0; setting < settings; setting++) {
            double control = 0.9 + 0.16 * setting;
            for (int repeat = 0; repeat < repeats; repeat++) {
                for (int j = 0; j < samples; j++) {
                    int index = (setting * repeats + repeat) * samples + j;
                    double time = j * 0.13;
                    x[index] = new double[]{control, time};
                    y[index] = (1 + setting * 0.1) * Math.cos(time * (0.4 + 4 / Math.sqrt(control)) + repeat * Math.PI);
                    series[index] = setting * repeats + repeat;
                }
            }
        }
        var result = RegelsucheDiscovery.discoverFrequencyLaw(x, y, series).orElseThrow();
        assertEquals(1, result.timeColumn());
        assertEquals(12, result.fittedConditions());
        assertEquals(2, result.interiorConditions());
        assertEquals(2, result.edgeConditions());
        assertTrue(result.interiorRmse() < 1e-7 && result.edgeRmse() < 1e-7);
        assertTrue(result.interiorBaselineRmse() > 1e-2 && result.edgeBaselineRmse() > 1e-2);
        assertEquals(0.4 + 4 / Math.sqrt(4.5), result.model().predict(new double[]{4.5, 20}), 1e-7);
        // The most extreme control belongs to the edge fold. Its unresolved tone cannot be omitted.
        java.util.Arrays.fill(y, 0, repeats * samples, 1.0);
        assertTrue(RegelsucheDiscovery.discoverFrequencyLaw(x, y, series).isEmpty());
        // A common carrier including opposite-phase replicates provides no evidence of variation with control.
        for (int i = 0; i < y.length; i++) y[i] = Math.cos(3.14 * x[i][1] + (series[i] % 2) * Math.PI);
        assertTrue(RegelsucheDiscovery.discoverFrequencyLaw(x, y, series).isEmpty());
        java.util.Arrays.fill(y, 1);
        assertTrue(RegelsucheDiscovery.discoverFrequencyLaw(x, y, series).isEmpty());
    }

    @Test
    void declinesWhenTwoCoordinatesVaryInsideEachRun() {
        double[][] x = new double[80][3];
        long[] series = new long[x.length];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            series[i] = i % 8;
            x[i] = new double[]{series[i], i * .13, Math.sin(i)};
            y[i] = Math.cos(i);
        }
        assertTrue(RegelsucheDiscovery.discoverFrequencyLaw(x, y, series).isEmpty());
    }

    @Test
    void retainsGroupedSearchForReplicatesWithTooFewDistinctControls() {
        int count = 6, samples = 30;
        double[][] x = new double[count * samples][2];
        double[] y = new double[x.length];
        long[] series = new long[x.length];
        for (int i = 0; i < x.length; i++) {
            series[i] = i / samples;
            x[i] = new double[]{i % samples, series[i] % 2};
            y[i] = 3 + x[i][0] + 2 * x[i][1];
        }
        var old = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, series, EquationSearchOptions.standard());
        var withLaw = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, series,
                EquationSearchOptions.standard().withConditionFrequencyLaws());
        assertEquals(old.best().orElseThrow().model().expression(), withLaw.best().orElseThrow().model().expression());
        assertEquals(old.fitRows(), withLaw.fitRows());
        assertTrue(RegelsucheDiscovery.discoverFrequencyLaw(x, y, series).isEmpty());
        // More condition labels cannot make two distinct time points resolve an oscillation.
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i % 2;
            x[i][1] = series[i];
        }
        assertTrue(RegelsucheDiscovery.discoverFrequencyLaw(x, y, series).isEmpty());
    }

    private static void checkTransfer(boolean product) {
        int count = 18;
        int samples = 72;
        var random = new Random(product ? 9081 : 3152);
        double[][] x = new double[count * samples][3];
        double[] y = new double[x.length];
        long[] series = new long[x.length];
        for (int group = 0; group < count; group++) {
            double a = 1.2 + random.nextDouble() * 2;
            double b = product ? 0.8 + random.nextDouble() : a + (group % 2 == 0 ? -1 : 1) * (1.4 + 2 * random.nextDouble());
            for (int j = 0; j < samples; j++) {
                int row = j * count + group;
                double t = (j + random.nextDouble() * 0.6) / 6;
                x[row] = new double[]{a, t, b};
                y[row] = wave(a, t, b, product) + (product ? 0.002 * random.nextGaussian() : 0);
                series[row] = 20L - group;
            }
        }
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, series,
                EquationSearchOptions.standard().withConditionFrequencyLaws());
        var winner = result.best().orElseThrow().model();
        assertEquals("condition_frequency", winner.family());
        for (double[] setting : new double[][]{{1.3, 4.8}, {3.5, 0.8}, {2.5, 2.5}}) {
            for (int j = 0; j < 90; j++) {
                double time = 12.2 + j / 12.;
                double expected = wave(setting[0], time, setting[1], product);
                assertEquals(expected, winner.predict(new double[]{setting[0], time, setting[1]}),
                        product ? 0.035 : 1e-7);
            }
        }
        var previous = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, series, EquationSearchOptions.standard());
        assertTrue(previous.best().orElseThrow().selectionScore() > 100 * result.best().orElseThrow().selectionScore());
    }

    private static double wave(double a, double time, double b, boolean product) {
        double omega = product ? 0.7 + 1.3 * a * b : a - b;
        return 0.37 + 1.1 * Math.cos(omega * time - 0.49);
    }
}
