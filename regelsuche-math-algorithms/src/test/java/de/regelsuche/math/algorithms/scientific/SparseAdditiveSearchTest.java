package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class SparseAdditiveSearchTest {
    @Test
    void recoversSparseInteractionsDespiteDuplicateAndDifferentlyScaledColumns() {
        Random random = new Random(18764);
        double[][] x = new double[240][3];
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            double a = random.nextDouble(-2, 2);
            double b = random.nextDouble(-3, 3);
            x[i] = new double[] {a, 1e5 * b, a};
            y[i] = 1.7 + a * a * b - 2.4 * b;
        }
        var ranked = ScientificEquationSearch.discover(x, y).ranked().stream()
                .filter(candidate -> candidate.model().family().equals("sparse_additive")).toList();
        assertFalse(ranked.isEmpty());
        var best = ranked.getFirst().model();
        for (double a : new double[] {-3.2, 0.28, 4.2}) {
            for (double b : new double[] {-4.6, 1.9, 6.1}) {
                assertEquals(1.7 + a * a * b - 2.4 * b, best.predict(new double[] {a, 1e5 * b, a}), 1e-9);
            }
        }
    }

    @Test
    void learnsNonintegerFrequencyWithPhaseAndPolynomialBackground() {
        Random random = new Random(417298);
        double[][] x = new double[240][2];
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            x[i][0] = random.nextDouble(-2, 2);
            x[i][1] = random.nextDouble(9, 29);
            y[i] = periodic(x[i][0], x[i][1]);
        }
        assertEquals(2.381, HarmonicFrequencySearch.estimate(x, y, 1), 2e-7);
        var winner = ScientificEquationSearch.discover(x, y).ranked().stream()
                .map(RankedEquation::model).filter(model -> model.family().equals("sparse_additive"))
                .findFirst().orElseThrow();
        // Offset, two polynomial coefficients, two amplitudes, and their one shared frequency.
        assertEquals(6, winner.fittedParameterCount());
        for (double t : new double[] {-7.2, 51.1, 87.9}) {
            assertEquals(periodic(2.9, t), winner.predict(new double[] {2.9, t}), 2e-6);
        }
    }

    @Test
    void extrapolatesAnAdditiveSaturatingResponse() {
        Random random = new Random(9832);
        double[][] x = new double[240][2];
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            x[i][0] = random.nextDouble(-4, 4);
            x[i][1] = random.nextDouble(-2, 2);
            y[i] = 2.8 * Math.tanh(x[i][0]) - 0.7 * x[i][1];
        }
        var winner = ScientificEquationSearch.discover(x, y).best().orElseThrow().model();
        assertEquals(2.8 * Math.tanh(-11.1) - 0.7 * 3.8, winner.predict(new double[] {-11.1, 3.8}), 1e-9);
    }

    @Test
    void constantCoordinatesAndConstantResponseProduceNoHarmonic() {
        double[][] x = new double[80][2];
        double[] y = new double[80];
        for (int i = 0; i < x.length; i++) {
            x[i] = new double[] {2.2, i};
            y[i] = -3;
        }
        assertTrue(Double.isNaN(HarmonicFrequencySearch.estimate(x, y, 0)));
        assertTrue(Double.isNaN(HarmonicFrequencySearch.estimate(x, y, 1)));
        assertTrue(SparseAdditiveSearch.fit(x, y).isEmpty());
    }

    private static double periodic(double state, double time) {
        return 0.3 - 2.8 * state + 1.3 * state * state * state + 3.7 * Math.sin(2.381 * time - 0.47);
    }
}
