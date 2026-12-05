package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class SeparableEquationSearchTest {
    @Test
    void recoversNonlinearBlocksOnUnseenCoordinatesThroughTheNormalEntryPoint() {
        check("separable_additive", x -> 0.73 + 1.8 * Math.sin(x[2] / x[0]) - 2.3 * Math.log(x[1] + x[3]));
        check("separable_product", x -> Math.exp(x[0] - x[1]) * (1.3 + 2.7 * Math.cos(x[2] + x[3])));
    }

    @Test
    void assemblesFunctionsAfterAnInvertibleChangeOfResponse() {
        check("separable_additive", x -> Math.exp(0.12 * Math.sqrt(x[0]) - 0.39 * Math.cos(x[1] / x[2])));
        check("separable_additive", x -> 1 / (1.8 + 0.73 * Math.sin(x[0] + x[2]) - 0.12 * Math.cos(x[1])));
    }

    private static void check(String family, ToDoubleFunction<double[]> law) {
        double[][] training = sample(95, 320, 0.35, 2.75);
        double[] y = Arrays.stream(training).mapToDouble(law).toArray();
        EquationSearchResult result = ScientificEquationSearch.discover(training, y);
        EquationModel winner = result.best().orElseThrow().model();
        assertEquals(family, winner.family(), winner::expression);
        for (double[] row : sample(701, 150, 0.10, 4.20)) {
            double expected = law.applyAsDouble(row);
            assertEquals(expected, winner.predict(row), 1e-8 * Math.max(1.0, Math.abs(expected)), winner::expression);
        }
    }

    @Test
    void skipsConstantResponsesAndUninformativeOrOversizedDesigns() {
        double[][] x = sample(17, 80, -1, 1);
        double[] y = new double[x.length];
        Arrays.fill(y, 1);
        assertTrue(SeparableEquationSearch.fit(x, y).isEmpty());
        y[0] = 0;
        assertTrue(SeparableEquationSearch.fit(new double[y.length][3], y).isEmpty());
        assertTrue(SeparableEquationSearch.fit(new double[y.length][7], y).isEmpty());
        assertTrue(SeparableEquationSearch.fit(new double[8][3], Arrays.copyOf(y, 8)).isEmpty());
    }

    @Test
    void mixedSignAndZeroResponsesCanStillGiveADirectFit() {
        double[][] x = sample(334, 180, -2, 2);
        Arrays.fill(x[0], 0);
        ToDoubleFunction<double[]> law = row -> Math.sin(row[0] + row[1]) + Math.sin(row[2] - row[3]);
        double[] y = Arrays.stream(x).mapToDouble(law).toArray();
        List<EquationModel> models = SeparableEquationSearch.fit(x, y);
        double[][] holdout = sample(61, 40, -3, 3);
        assertTrue(models.stream().anyMatch(model -> Arrays.stream(holdout)
                .allMatch(row -> Math.abs(model.predict(row) - law.applyAsDouble(row)) < 1e-10)));
    }

    private static double[][] sample(long seed, int rows, double low, double high) {
        var random = new SplittableRandom(seed);
        double[][] x = new double[rows][4];
        for (double[] row : x) {
            for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(low, high);
        }
        return x;
    }
}
