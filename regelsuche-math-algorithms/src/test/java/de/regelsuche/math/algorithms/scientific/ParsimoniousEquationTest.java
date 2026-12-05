package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
