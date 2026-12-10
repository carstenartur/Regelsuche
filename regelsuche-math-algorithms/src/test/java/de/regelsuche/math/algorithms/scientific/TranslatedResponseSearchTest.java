package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class TranslatedResponseSearchTest {
    @Test
    void learnsBothTranslatedRootBranchesFromThreeWeightedCoordinates() {
        for (int sign : new int[]{1, -1}) {
            check(row -> -3.2 + sign * Math.sqrt(9 + 1.7 * row[0] - 2.3 * row[1] + 0.6 * row[2]), 1);
        }
    }

    @Test
    void learnsBothTranslatedExponentialBranchesFromFourWeightedCoordinates() {
        for (int sign : new int[]{1, -1}) {
            check(row -> 2.3 + sign * Math.exp(0.7 + 0.4 * row[0] - 0.6 * row[1] + 0.3 * row[2] - 0.2 * row[3]), 1);
        }
    }

    @Test
    void preservesAccuracyAcrossResponseUnitsAndRedundantInputs() {
        for (double scale : new double[]{1e-150, 1e150}) {
            check(row -> scale * (-3.2 + Math.sqrt(9 + 1.7 * row[0] - 2.3 * row[1] + 0.6 * row[2])), scale);
        }
        var x = inputs(160, 1, 721);
        for (var row : x) row[3] = row[0];
        double[] y = Arrays.stream(x).mapToDouble(row -> 2 + Math.exp(row[0] - 0.4 * row[1])).toArray();
        assertTrue(TranslatedResponseSearch.fit(x, y).stream().anyMatch(m -> error(m, x, y, 1) < 1e-8));
    }

    @Test
    void rejectsUnidentifiableContradictoryOrInsufficientObservations() {
        assertTrue(TranslatedResponseSearch.fit(new double[16][2], new double[16]).isEmpty());
        double[][] x = new double[60][3];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) y[i] = i % 2;
        assertTrue(TranslatedResponseSearch.fit(x, y).isEmpty());
        x = inputs(60, 1, 721);
        for (int i = 0; i < x.length; i++) { x[i] = x[i / 2 * 2]; y[i] = i % 2 == 0 ? -10 : 10; }
        assertTrue(TranslatedResponseSearch.fit(x, y).isEmpty());
    }

    @Test
    void respectsInterruptionWithoutClearingItsStatus() {
        Thread.currentThread().interrupt();
        try {
            assertTrue(TranslatedResponseSearch.fit(inputs(32, 1, 721), new double[32]).isEmpty());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    private static void check(ToDoubleFunction<double[]> function, double scale) {
        double[][] fit = inputs(160, 1, 721);
        double[] target = Arrays.stream(fit).mapToDouble(function).toArray();
        var models = TranslatedResponseSearch.fit(fit, target);
        double[][] heldout = inputs(192, 1.5, 1207);
        double[] expected = Arrays.stream(heldout).mapToDouble(function).toArray();
        double best = models.stream().mapToDouble(m -> error(m, heldout, expected, scale)).min().orElse(Double.POSITIVE_INFINITY);
        assertTrue(best < 1e-7, () -> "external scaled error=" + best + ", models=" + models);
    }

    static double[][] inputs(int count, double span, long seed) {
        var random = new Random(seed);
        var result = new double[count][4];
        for (var row : result) for (int j = 0; j < row.length; j++) row[j] = span * (2 * random.nextDouble() - 1);
        return result;
    }

    private static double error(EquationModel model, double[][] x, double[] y, double scale) {
        double error = 0;
        for (int i = 0; i < y.length; i++) {
            double prediction = model.predict(x[i]);
            if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
            error = Math.max(error, Math.abs(prediction / scale - y[i] / scale));
        }
        return error;
    }
}
