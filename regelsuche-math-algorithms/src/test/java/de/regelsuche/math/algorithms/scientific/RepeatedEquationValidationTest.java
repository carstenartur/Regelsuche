package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RepeatedEquationValidationTest {
    @Test
    void pairedFoldsRebuildTheSearchWithoutValidationRowsAndPoolByRow() {
        double[][] x = inputs(14);
        double[] y = Arrays.stream(x).mapToDouble(a -> 1 + a[0] * a[0]).toArray();
        var partitions = new ArrayList<List<Integer>>();
        var fit = RepeatedEquationValidation.fit(x, y, false, (a, b) -> {
            List<Integer> ids = Arrays.stream(a).map(row -> (int) row[0]).toList();
            partitions.add(ids);
            assertEquals(ids.stream().sorted().distinct().toList(), ids);
            for (int i = 0; i < a.length; i++) assertEquals(y[ids.get(i)], b[i]);
            // Memorization is perfect in-sample, but predicts zero on each held-out row.
            var memory = new EquationModel("memory", "rows-" + ids.size(), 1,
                    row -> ids.contains((int) row[0]) ? y[(int) row[0]] : 0);
            return ranking(a[0].length, memory);
        });
        assertEquals(7, partitions.size());
        for (int i = 0; i < 6; i++) assertTrue(List.of(9, 10).contains(partitions.get(i).size()));
        for (int start : List.of(0, 3)) {
            var repeat = partitions.subList(start, start + 3);
            for (int id = 0; id < 14; id++) {
                int row = id;
                assertEquals(2, repeat.stream().filter(ids -> ids.contains(row)).count());
            }
        }
        assertNotEquals(partitions.subList(0, 3), partitions.subList(3, 6));
        assertEquals(14, partitions.getLast().size());
        assertEquals(28, fit.predictions());
        assertEquals(Arrays.stream(y).map(t -> t * t).average().orElseThrow(), fit.mse().get("best"), 1e-10);
        assertEquals("rows-14", fit.model().expression());
        assertFalse(fit.mse().containsKey("linear"));
        assertThrows(UnsupportedOperationException.class, fit.mse()::clear);
    }

    @Test
    void regularizedRulesCompeteOnTheSameHeldOutRowsWithoutChangingPriorScores() {
        double[][] x = IntStream.range(0, 49).mapToObj(i -> new double[]{i / 7 - 3, i % 7 - 3}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(a -> a[0] * a[1]).toArray();
        var stable = RepeatedEquationValidation.fit(x, y, true, true, (a, b) -> ranking(2, constant(0)));
        assertTrue(stable.alternatives().isEmpty());

        var residuals = new ArrayList<Double>();
        var fit = RepeatedEquationValidation.fit(x, y, true, true, true, (a, b) -> {
            var model = RegularizedResponseSurfaces.fit(a, b).get("interaction");
            for (int i = 0; i < x.length; i++) {
                double[] row = x[i];
                if (Arrays.stream(a).noneMatch(r -> Arrays.equals(row, r))) {
                    residuals.add(model.predict(row) - y[i]);
                }
            }
            return ranking(2, constant(0));
        });
        assertEquals(98, residuals.size());
        assertEquals(residuals.stream().mapToDouble(v -> v * v).average().orElseThrow(),
                fit.mse().get("interaction"), 1e-12);
        stable.mse().forEach((name, mse) -> assertEquals(mse, fit.mse().get(name)));
        assertEquals("interaction", fit.winner());
        assertEquals(0, fit.rank());
        assertEquals(0, fit.candidates());
        assertEquals(List.of("ridge", "interaction", "quadratic"), List.copyOf(fit.alternatives().keySet()));
        assertEquals(fit.alternatives().get(fit.winner()), fit.model());
        assertThrows(UnsupportedOperationException.class, fit.alternatives()::clear);
    }

    @Test
    void linearFitCompetesOnTheSameFoldsAndRefitsOnEveryRow() {
        double[][] x = new double[12][1];
        double[] y = new double[12];
        y[11] = 12;
        var fit = RepeatedEquationValidation.fit(x, y, true, (a, b) -> ranking(1, constant(100)));
        // In each repeat one fold misses the nonzero observation, two train on it.
        assertEquals((144 + 8 * 1.5 * 1.5) / 12, fit.mse().get("linear"), 1e-12);
        assertEquals("linear", fit.winner());
        assertEquals(0, fit.rank());
        assertEquals(0, fit.candidates());
        assertEquals(1, fit.model().predict(x[0]), 1e-12);
        assertEquals(12, y[11]);
    }

    @Test
    void dependentColumnsAndNumericalTiesPreferLinearWithoutMutatingInputs() {
        double[][] x = IntStream.range(0, 15).mapToObj(i -> new double[] {i, 2 * i, 4}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(row -> 5 + 2 * row[0]).toArray();
        double[][] copy = Arrays.stream(x).map(double[]::clone).toArray(double[][]::new);
        var fit = RepeatedEquationValidation.fit(x, y, true, (a, b) ->
                ranking(3, new EquationModel("exact", "5+2*x0", 3, row -> 5 + 2 * row[0])));
        assertEquals("linear", fit.winner());
        assertEquals(0, fit.mse().get("best"));
        assertTrue(fit.mse().get("linear") < 1e-24);
        assertEquals(53, fit.model().predict(new double[] {24, 48, 4}), 1e-12);
        assertTrue(fit.model().formula().isPresent());
        for (int i = 0; i < x.length; i++) assertArrayEquals(copy[i], x[i]);
    }

    @Test
    void aSingleUndefinedPredictionDisqualifiesTheRuleInsteadOfDroppingItsRow() {
        double[][] x = inputs(12);
        double[] y = new double[12];
        var invalid = new EquationModel("invalid", "0/(x0-3)", 2, row -> 0 / (row[0] - 3));
        var fit = RepeatedEquationValidation.fit(x, y, true, (a, b) -> ranking(1, invalid));
        assertEquals(List.of("linear"), List.copyOf(fit.mse().keySet()));
        assertThrows(IllegalStateException.class,
                () -> RepeatedEquationValidation.fit(x, y, false, (a, b) -> ranking(1, invalid)));
    }

    @Test
    void theRelativeRuleCanSelectANonlinearRunnerUpReproducibly() {
        double[][] x = inputs(15);
        double[] y = Arrays.stream(x).mapToDouble(row -> row[0] * row[0]).toArray();
        var second = new RankedEquation(new EquationModel("square", "x0**2", 2, r -> r[0] * r[0]), 0, 0, 0, 0, 0);
        var first = new RankedEquation(constant(10), 0, 0, 0, 1, 1);
        for (int run = 0; run < 2; run++) {
            var fit = RepeatedEquationValidation.fit(x, y, true, (a, b) -> new EquationSearchResult(
                    1, a.length - 2, 1, 1, List.of(first, second), Optional.empty(), Optional.of(first)));
            assertEquals("relative", fit.winner());
            assertEquals(2, fit.rank());
            assertEquals(2, fit.candidates());
            assertEquals(0, fit.mse().get("relative"));
            assertTrue(fit.mse().get("linear") > 0);
        }
    }

    @Test
    void actualDiscoveryIsDeterministicAndRejectsInsufficientOrInconsistentData() {
        var options = EquationSearchOptions.standard();
        double[][] x = inputs(12);
        double[] y = Arrays.stream(x).mapToDouble(row -> 2 + row[0] * row[0]).toArray();
        var first = RepeatedEquationValidation.fit(x, y, options, true);
        var second = RepeatedEquationValidation.fit(x, y, options, true);
        assertEquals(first.mse(), second.mse());
        assertEquals(first.model().expression(), second.model().expression());
        assertEquals(227, first.model().predict(new double[] {15}), 1e-8);
        assertNotEquals("linear", first.winner());
        assertThrows(IllegalArgumentException.class,
                () -> RepeatedEquationValidation.fit(inputs(11), new double[11], options, true));
        x[7] = new double[] {1, 2};
        assertThrows(IllegalArgumentException.class, () -> RepeatedEquationValidation.fit(x, y, options, true));
        x[7] = new double[] {Double.NaN};
        assertThrows(IllegalArgumentException.class, () -> RepeatedEquationValidation.fit(x, y, options, true));
    }

    @Test
    void unsupportedRefitLosesToTheSameLinearCompetitorWithoutChangingFoldScores() {
        double[][] x = inputs(15);
        double[] y = Arrays.stream(x).mapToDouble(a -> a[0] * a[0]).toArray();
        var fits = new ArrayList<Integer>();
        java.util.function.BiFunction<double[][], double[], EquationSearchResult> discover = (a, b) -> {
            fits.add(a.length);
            return ranking(1, new EquationModel("quadratic", "refit", 2,
                    row -> a.length == x.length && row[0] > 14 ? 1e6 : row[0] * row[0]));
        };
        var original = RepeatedEquationValidation.fit(x, y, true, discover);
        assertEquals("bounded", original.winner());
        assertTrue(original.rejected().isEmpty());
        fits.clear();
        var stable = RepeatedEquationValidation.fit(x, y, true, true, discover);
        assertEquals(7, fits.size());
        assertEquals(original.mse(), stable.mse());
        assertEquals("linear", stable.winner());
        assertTrue(stable.rejected().contains("bounded"));
        assertFalse(stable.rejected().contains("linear"));
        assertThrows(UnsupportedOperationException.class, stable.rejected()::clear);
        assertThrows(IllegalStateException.class, () -> RepeatedEquationValidation.fit(x, y, false, true, discover));
    }

    @Test
    void consistentCurvatureIsAllowedEvenFarOutsideTheTargetRange() {
        double[][] x = inputs(12);
        double[] y = Arrays.stream(x).mapToDouble(a -> Math.exp(a[0])).toArray();
        var exponential = new EquationModel("exp", "exp(x0)", 1, row -> Math.exp(row[0]));
        var stable = RepeatedEquationValidation.fit(x, y, true, true, (a, b) -> ranking(1, exponential));
        assertEquals("bounded", stable.winner());
        assertFalse(stable.rejected().contains("bounded"));
        assertEquals(Math.exp(17), stable.model().predict(new double[] {17}));
    }

    @Test
    void everyTiedBoundaryNeedsAFiniteRefitAndStrictMajoritySupport() {
        double[][] x = {{2, 0, 2}, {2, 1, 2}, {4, 0, 2}};
        double[] y = {0, 0, 1};
        var zero = constant(0);
        var spike = new EquationModel("spike", "edge", 1,
                row -> row[0] == 1 && row[1] == 1 ? 2 : 0);
        var bad = constant(Double.NaN);
        assertFalse(RefitStability.accepts(x, y, spike, List.of(zero, zero, zero, spike, spike, spike)));
        assertTrue(RefitStability.accepts(x, y, spike, List.of(zero, bad, spike, spike, spike, spike)));
        assertFalse(RefitStability.accepts(x, y, bad, List.of(zero, zero, zero, zero, zero, zero)));
        assertArrayEquals(new double[] {2, 1, 2}, x[1]);
    }

    @Test
    void probesRespectOneSidedFeaturesButStillTestTheirOutwardEdges() {
        double[][] x = {{1, -1, 0, -2}, {100, -100, 4, 2}};
        double[] y = {0, 1};
        var probes = new ArrayList<double[]>();
        var recorder = new EquationModel("domain", "domain", 1, row -> {
            probes.add(row.clone());
            return Math.log(row[0]) + Math.log(-row[1]) + Math.sqrt(row[2]);
        });
        assertTrue(RefitStability.accepts(x, y, recorder, List.of(recorder)));
        assertTrue(probes.stream().anyMatch(a -> a[0] == 0.5));
        assertTrue(probes.stream().anyMatch(a -> a[1] == -0.5));
        assertTrue(probes.stream().anyMatch(a -> a[0] == 149.5));
        assertTrue(probes.stream().anyMatch(a -> a[1] == -149.5));
        assertTrue(probes.stream().anyMatch(a -> a[3] == -4));
        assertTrue(probes.stream().anyMatch(a -> a[3] == 4));
    }

    private static double[][] inputs(int n) {
        return IntStream.range(0, n).mapToObj(i -> new double[] {i}).toArray(double[][]::new);
    }

    private static EquationModel constant(double value) {
        return new EquationModel("constant", Double.toString(value), 1, row -> value);
    }

    private static EquationSearchResult ranking(int width, EquationModel model) {
        var candidate = new RankedEquation(model, 0, 0, 0);
        return new EquationSearchResult(width, 8, 1, 1, List.of(candidate), Optional.empty(), Optional.of(candidate));
    }
}
