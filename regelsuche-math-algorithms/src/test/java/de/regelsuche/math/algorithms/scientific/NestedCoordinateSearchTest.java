package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class NestedCoordinateSearchTest {
    @Test
    void logSumSurvivesBothColumnOrdersDespiteNearParallelExponentialTerms() {
        // Reproduce the fitting fold of the permutation regression in the independent controls.
        var coefficients = new SplittableRandom(16L * 509);
        double a = coefficients.nextDouble(.4, 1.6);
        double b = coefficients.nextDouble(.4, 1.6);
        var original = inputs(168, 16L * 509 + 1);
        for (boolean rotate : new boolean[]{false, true}) {
            var rows = Arrays.stream(original)
                    .map(row -> rotate ? new double[]{row[2], row[0], row[1]} : row)
                    .toArray(double[][]::new);
            var fit = Arrays.stream(ValidationDesign.split(rows)[0]).mapToObj(i -> rows[i]).toArray(double[][]::new);
            int u = rotate ? 1 : 0;
            int v = rotate ? 2 : 1;
            int w = rotate ? 0 : 2;
            assertTransfers(fit, row -> a * Math.log(row[u] + Math.sin(row[v])) + b * Math.sqrt(row[w]),
                    new double[][]{{.35, 2.85, .42}, {2.6, .5, 2.95}, {.55, .28, 2.7}});
        }
    }

    @Test
    void productUsesIdentifyingRowsAndChecksTheVanishingFactorOnEveryRow() {
        var x = inputs(120, 761);
        for (int i = 0; i < x.length; i += 9) x[i][0] = 0;
        ToDoubleFunction<double[]> law = row ->
                row[0] * (.75 + 1.25 * Math.cos(Math.sqrt(row[1]) - row[2]));
        assertTransfers(x, law, new double[][]{{0, .35, 2.8}, {-1.3, 3.2, .4}, {3, .32, 2.67}});
        var inconsistent = Arrays.stream(x).mapToDouble(law).toArray();
        inconsistent[9] = 1;
        assertTrue(NestedCoordinateSearch.fit(x, inconsistent).isEmpty());
    }

    @Test
    void restoresTheSignOfTheFittedDenominatorShift() {
        var x = inputs(116, 1057);
        assertTransfers(x, row -> (1.5 + .375 * Math.exp(row[0] / row[1])) / (2.25 + row[1] + row[2]),
                new double[][]{{.3, .56, 2.95}, {2.7, .4, .45}, {2.8, 2.5, 3.2}});
    }

    @Test
    void alsoRecoversAConstantNumeratorWhenTheProjectedDirectionVanishes() {
        var x = inputs(116, 9254);
        assertTransfers(x, row -> 1.75 / (2.5 + Math.sin(row[0] + Math.sqrt(row[1]))),
                new double[][]{{.3, .56, 2.95}, {2.7, .4, .45}, {2.8, 2.5, 3.2}});
    }

    @Test
    void guardsRowAndFeatureBudgetsAndRejectsAnUninformativeResponse() {
        var rows = inputs(96, 2387);
        var y = Arrays.stream(rows).mapToDouble(row -> Math.sin(row[0] + row[1])).toArray();
        assertTrue(NestedCoordinateSearch.fit(Arrays.copyOf(rows, 35), Arrays.copyOf(y, 35)).isEmpty());
        var wide = Arrays.stream(rows).map(row -> Arrays.copyOf(row, 9)).toArray(double[][]::new);
        assertTrue(NestedCoordinateSearch.fit(wide, y).isEmpty());
        Arrays.fill(y, 2.5);
        assertTrue(NestedCoordinateSearch.fit(rows, y).isEmpty());
    }

    private static double[][] inputs(int count, long seed) {
        var random = new SplittableRandom(seed);
        var x = new double[count][3];
        for (var row : x) Arrays.setAll(row, ignored -> random.nextDouble(.65, 2.25));
        return x;
    }

    private static void assertTransfers(double[][] fit, ToDoubleFunction<double[]> law, double[][] external) {
        var y = Arrays.stream(fit).mapToDouble(law).toArray();
        var models = NestedCoordinateSearch.fit(fit, y);
        assertTrue(models.stream().anyMatch(model -> model.formula().isPresent() &&
                Arrays.stream(external).allMatch(row -> {
                    double expected = law.applyAsDouble(row);
                    double actual = model.predict(row);
                    return Double.isFinite(actual) && Math.abs(actual - expected) <= 1e-10 * (1 + Math.abs(expected));
                })), () -> "No transferring nested expression among " + models.size() + " candidates");
    }
}
