package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ParsimoniousEquationTest {
    @Test void prefersTheFixedShiftWhenPairedResponsesCannotResolveTheExtraParameter() {
        double[][] x = IntStream.range(0, 32).mapToObj(i -> new double[] {i / 3.0}).toArray(double[][]::new);
        double[] y = IntStream.range(0, x.length).mapToDouble(i -> x[i][0] + 1.15 + (i % 2 == 0 ? 1 : -1)).toArray();
        var fixed = new EquationModel("fixed", "x0+1", 3, 0, r -> r[0] + 1);
        var fitted = new EquationModel("fitted", "x0+1.15", 3, 1, r -> r[0] + 1.15);
        int[] interior = IntStream.range(0, 16).toArray();
        int[] edge = IntStream.range(16, 32).toArray();
        var ranked = ModelValidation.rank(List.of(fixed, fitted), x, y, interior, edge);
        assertEquals(fitted, ranked.getFirst().model());
        assertEquals(fixed, ModelValidation.parsimonious(ranked, x, y, interior, edge).orElseThrow().model());
    }

    @Test void requiresAgreementOnBothFoldsAndKeepsAResolvedNonIntegerShift() {
        double[][] x = IntStream.range(0, 32).mapToObj(i -> new double[] {i / 3.0}).toArray(double[][]::new);
        var shifted = new EquationModel("shifted", "sqrt(x0+2.73)", 6, 1, r -> Math.sqrt(r[0] + 2.73));
        var simpler = new EquationModel("fixed", "interior agreement only", 3, 0,
                r -> Math.sqrt(r[0] + (r[0] < 5.2 ? 2.73 : 2.25)));
        double[] y = Arrays.stream(x).mapToDouble(shifted::predict).toArray();
        int[] interior = IntStream.range(0, 16).toArray();
        int[] edge = IntStream.range(16, 32).toArray();
        var ranked = ModelValidation.rank(List.of(shifted, simpler), x, y, interior, edge);
        assertEquals(0, ranked.getLast().interiorNmse());
        assertEquals(shifted, ModelValidation.parsimonious(ranked, x, y, interior, edge).orElseThrow().model());
    }

    @Test void aLearnedNonIntegerOriginSurvivesParsimonyOnFreshMeasurements() {
        double[][] x = IntStream.range(0, 150).mapToObj(i -> new double[] {1.6 + i / 29.0}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(r -> 3.35 / Math.pow(r[0] + 2.73, 2)).toArray();
        int[][] folds = ValidationDesign.split(x);
        double[][] fitX = Arrays.stream(folds[0]).mapToObj(i -> x[i]).toArray(double[][]::new);
        double[] fitY = Arrays.stream(folds[0]).mapToDouble(i -> y[i]).toArray();
        var candidates = new ArrayList<>(PowerProductSearch.fit(fitX, fitY));
        candidates.addAll(ShiftedPowerSearch.fit(fitX, fitY));
        var ranked = ModelValidation.rank(candidates, x, y, folds[1], folds[2]);
        var chosen = ModelValidation.parsimonious(ranked, x, y, folds[1], folds[2]).orElseThrow().model();
        assertEquals("learned_shift_power_product", chosen.family());
        assertEquals(3.35 / Math.pow(8.5 + 2.73, 2), chosen.predict(new double[] {8.5}), 1e-8);
    }

    @Test void treatsUlpEquivalentPredictionsConsistentlyAtExtremeScales() {
        for (double scale : new double[] {1e-250, 1, 1e250}) {
            double[][] x = {{2}, {3}, {4}, {5}};
            var exact = new EquationModel("fitted", "exact", 3, 1, p -> p[0] * scale);
            var near = new EquationModel("fixed", "near", 3, 0, p -> Math.nextUp(p[0] * scale));
            double[] y = Arrays.stream(x).mapToDouble(exact::predict).toArray();
            var ranked = List.of(new RankedEquation(exact, 0, 0, 0), new RankedEquation(near, 0, 0, 0));
            assertEquals(near, ModelValidation.parsimonious(ranked, x, y, new int[] {0, 1}, new int[] {2, 3})
                    .orElseThrow().model());
        }
    }

    @Test void aSingleLargeLossCannotPayForItsOwnSimplificationOnEitherFold() {
        for (double scale : new double[] {1e-250, 1, 1e240}) {
            double[][] x = IntStream.range(0, 16).mapToObj(i -> new double[] {i}).toArray(double[][]::new);
            var winner = new EquationModel("fitted", "line", 4, 1, row -> scale * (1 + row[0]));
            var spike = new EquationModel("fixed", "spike", 1, 0,
                    row -> row[0] == 3 ? 1e12 * scale : winner.predict(row));
            var y = Arrays.stream(x).mapToDouble(winner::predict).toArray();
            int[] first = IntStream.range(0, 8).toArray();
            int[] second = IntStream.range(8, 16).toArray();
            var ranked = ModelValidation.rank(List.of(spike, winner), x, y, first, second);
            assertEquals(winner, ranked.getFirst().model());
            // With a single nonzero paired loss the mean equals its standard error.
            var comparison = ModelValidation.compareCoefficients(ranked, Map.of(spike, winner), x, y, first, second);
            assertTrue(comparison.getFirst().withinOneStandardError());
            assertEquals(winner, ModelValidation.parsimonious(ranked, x, y, first, second).orElseThrow().model());
            assertEquals(winner, ModelValidation.parsimonious(ranked, x, y, second, first).orElseThrow().model());
        }
    }

    @Test void noisyReferenceBoundsEachFoldSeparatelyAndStillAdmitsAModestSimplification() {
        double[][] x = IntStream.range(0, 16).mapToObj(i -> new double[] {i}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(row -> row[0]).toArray();
        int[] first = IntStream.range(0, 8).toArray();
        int[] second = IntStream.range(8, 16).toArray();
        var winner = new EquationModel("fit", "reference", 5, 2, row -> row[0] + (row[0] < 8 ? 1 : 100));
        var modest = new EquationModel("fit", "modest", 4, 1,
                row -> row[0] == 3 ? 5 : row[0] == 11 ? 161 : winner.predict(row));
        var poor = new EquationModel("fit", "poor", 1, 0,
                row -> row[0] == 3 ? 20 : row[0] == 11 ? 181 : winner.predict(row));
        // The second fold has large shared noise. It must not inflate the first fold's tolerance.
        var ranked = ModelValidation.rank(List.of(poor, modest, winner), x, y, first, second);
        assertEquals(winner, ranked.getFirst().model());
        assertEquals(modest, ModelValidation.parsimonious(ranked, x, y, first, second).orElseThrow().model());
    }

    @Test void adjacentPredictionsRemainTiedEvenWithTinyVarianceAroundALargeOffset() {
        double[][] x = {{0}, {1}, {2}, {3}};
        double base = 1e200;
        var winner = new EquationModel("fit", "exact", 3, 1, row -> base + row[0] * Math.ulp(base));
        var near = new EquationModel("fixed", "near", 2, 0, row -> Math.nextUp(winner.predict(row)));
        double[] y = Arrays.stream(x).mapToDouble(winner::predict).toArray();
        int[] first = {0, 1};
        int[] second = {2, 3};
        var ranked = ModelValidation.rank(List.of(winner, near), x, y, first, second);
        assertEquals(winner, ranked.getFirst().model());
        assertEquals(near, ModelValidation.parsimonious(ranked, x, y, first, second).orElseThrow().model());
    }

    @Test void recordsContinuousFittedConstantsSeparatelyFromDiscretePowersAndRawInputNormalizations() {
        double[][] x = IntStream.range(1, 65).mapToObj(i -> new double[] {2 + i / 20.0}).toArray(double[][]::new);
        double[] pure = Arrays.stream(x).mapToDouble(r -> 4 * Math.pow(r[0], 1.367)).toArray();
        double[] snapped = Arrays.stream(x).mapToDouble(r -> 4 * Math.sqrt(r[0])).toArray();
        double[] offset = Arrays.stream(x).mapToDouble(r -> 4 * Math.sqrt(r[0] + 2.73)).toArray();
        assertEquals(2, PowerProductSearch.fit(x, pure).stream().filter(m -> m.family().equals("power_product"))
                .findFirst().orElseThrow().fittedParameterCount());
        assertEquals(1, PowerProductSearch.fit(x, snapped).stream().filter(m -> m.family().equals("power_product"))
                .findFirst().orElseThrow().fittedParameterCount());
        var learned = ShiftedPowerSearch.fit(x, offset).getFirst();
        assertEquals(2, learned.fittedParameterCount());
        assertEquals(4, UnivariateEquationSearch.fit(x, offset).stream()
                .filter(m -> m.family().equals("least-squares-degree-3")).findFirst().orElseThrow().fittedParameterCount());
        assertEquals(-1, new EquationModel("caller", "x0", 1, r -> r[0]).fittedParameterCount());
    }
}
