package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ModelValidationTest {
    @Test void prefersMeasuredAccuracyToAnAdversarialNameWhenScoreAndComplexityTie() {
        double[][] x = {{0}, {1}, {2}, {3}};
        double[] y = {0, 1, 2, 3};
        var approximate = eq("a approximate", 5, r -> r[0] + 1e-9);
        var exact = eq("z exact", 5, r -> r[0]);
        var ranked = ModelValidation.rank(List.of(approximate, exact), x, y, new int[] {1, 2}, new int[] {0, 3});
        assertEquals(ranked.getFirst().selectionScore(), ranked.getLast().selectionScore());
        assertEquals(exact, ranked.getFirst().model());
        assertEquals(0, ranked.getFirst().interiorNmse());
        assertEquals(0, ranked.getFirst().edgeNmse());
        assertTrue(ranked.getLast().interiorNmse() > 0);
        assertTrue(ranked.getLast().edgeNmse() > 0);
    }

    @Test void resolvesAnEqualScoreAndComplexityUsingTheWorseOfBothValidationFolds() {
        double[][] x = {{0}, {1}, {2}, {3}};
        double[] y = {0, 1, 2, 3};
        var worseTail = eq("a tail error", 5, r -> r[0] + (r[0] == 0 || r[0] == 3 ? 1e-8 : 0));
        var smallerInteriorError = eq("z interior error", 5, r -> r[0] + (r[0] == 1 || r[0] == 2 ? 1e-9 : 0));
        var ranked = ModelValidation.rank(List.of(worseTail, smallerInteriorError), x, y,
                new int[] {1, 2}, new int[] {0, 3});
        assertEquals(ranked.getFirst().selectionScore(), ranked.getLast().selectionScore());
        assertEquals(smallerInteriorError, ranked.getFirst().model());
        assertTrue(ranked.getFirst().interiorNmse() > ranked.getLast().interiorNmse());
        assertTrue(ranked.getFirst().interiorNmse() < ranked.getLast().edgeNmse());
    }

    @Test void retainsTheComplexityPreferenceBelowTheExistingErrorFloor() {
        double[][] x = {{0}, {1}, {2}, {3}};
        double[] y = {0, 1, 2, 3};
        var simpler = eq("z approximate", 4, r -> r[0] + 1e-9);
        var exact = eq("a exact", 5, r -> r[0]);
        var ranked = ModelValidation.rank(List.of(exact, simpler), x, y, new int[] {1, 2}, new int[] {0, 3});
        assertEquals(simpler, ranked.getFirst().model());
        assertTrue(ranked.getFirst().selectionScore() < ranked.getLast().selectionScore());
        assertEquals(0, ranked.getLast().interiorNmse());
        assertEquals(0, ranked.getLast().edgeNmse());
    }

    @Test void retainsLexicalOrderingForATrueValidationAndComplexityTie() {
        double[][] x = {{0}, {1}, {2}, {3}};
        double[] y = {0, 1, 2, 3};
        var firstName = eq("a exact", 5, r -> r[0]);
        var lastName = eq("z exact", 5, r -> r[0]);
        var ranked = ModelValidation.rank(List.of(lastName, firstName), x, y, new int[] {1, 2}, new int[] {0, 3});
        assertEquals(List.of(firstName, lastName), ranked.stream().map(RankedEquation::model).toList());
    }

    @Test void cancellingDuringAnOptionalComparisonDoesNotStartTheSecondPredictor() {
        var deadline = EquationSearchDeadline.unlimited();
        var winner = new EquationModel("checked", "x0", 2,
                row -> { throw new AssertionError("cancelled comparison started another predictor"); });
        var alternative = new EquationModel("checked-simple", "x0+0", 1,
                row -> { deadline.cancel(); return row[0]; });
        var first = new RankedEquation(winner, 0, 0, 1e-15, 0, 0);
        var second = new RankedEquation(alternative, 0, 0, 2e-15, 0, 0);
        var selected = ModelValidation.parsimonious(List.of(first, second), new double[][] {{0}, {1}},
                new double[] {0, 1}, new int[] {0}, new int[] {1}, deadline);
        assertEquals(first, selected.orElseThrow());
        assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, deadline.termination());
    }

    @Test void stoppedOptionalPostprocessingDoesNotInvokePredictorsOrDiscardValidatedRanking() {
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var winner = new EquationModel("checked", "x0", 2, row -> { calls.incrementAndGet(); return row[0]; });
        var alternative = new EquationModel("checked-simple", "x0+0", 1, row -> { calls.incrementAndGet(); return row[0]; });
        double[][] x = {{0}, {1}, {2}, {3}};
        double[] y = {0, 1, 2, 3};
        int[] interior = {1, 2}, edge = {0, 3};
        var ranked = ModelValidation.rank(List.of(winner, alternative), x, y, interior, edge);
        calls.set(0);
        var deadline = EquationSearchDeadline.afterMillis(0);
        assertEquals(ranked.getFirst(), ModelValidation.parsimonious(ranked, x, y, interior, edge, deadline).orElseThrow());
        assertTrue(ModelValidation.compareCoefficients(ranked, Map.of(alternative, winner),
                x, y, interior, edge, deadline).isEmpty());
        assertTrue(ModelValidation.propose(ranked, x, y, x, deadline).isEmpty());
        assertEquals(0, calls.get());
        assertEquals(2, ranked.size());
    }

    @Test void reservesBothTailsAndASeparateInteriorFoldWithoutLeakingRows() {
        double[][] x = IntStream.range(0, 64).mapToObj(i -> new double[] {i, 17}).toArray(double[][]::new);
        int[][] split = ValidationDesign.split(x);
        assertEquals(48, split[0].length);
        assertEquals(8, split[1].length);
        assertArrayEquals(new int[] {0, 1, 2, 3, 60, 61, 62, 63}, Arrays.stream(split[2]).sorted().toArray());
        assertEquals(x.length, Arrays.stream(split).flatMapToInt(Arrays::stream).distinct().count());
        int[][] repeated = ValidationDesign.split(x);
        for (int i = 0; i < 3; i++) assertArrayEquals(split[i], repeated[i]);
    }

    @Test void wholeUnevenTrajectoriesAppearInExactlyOneFold() {
        long[] groups = {-17, -17, -17, -17, 41, 41, -17, 86, 86, 2, 2, 2, 21, 21, 27, 27};
        double[][] x = IntStream.range(0, groups.length).mapToObj(i -> new double[] {groups[i]}).toArray(double[][]::new);
        int[][] folds = ValidationDesign.split(x, groups);
        var assigned = new java.util.HashMap<Long, Integer>();
        assertEquals(groups.length, Arrays.stream(folds).flatMapToInt(Arrays::stream).distinct().count());
        for (int fold = 0; fold < folds.length; fold++) {
            assertTrue(folds[fold].length >= (fold == 0 ? 2 : 1));
            for (int row : folds[fold]) {
                Integer earlier = assigned.putIfAbsent(groups[row], fold);
                assertTrue(earlier == null || earlier == fold);
            }
        }
        long edgeId = groups[folds[2][0]];
        assertEquals(86, edgeId);
        // The largest group must stay in fitting when both other groups have only one row.
        long[] three = {10, 10, 10, 10, 10, 10, 11, 12};
        int[][] threeFolds = ValidationDesign.split(Arrays.copyOf(x, 8), three);
        assertEquals(6, threeFolds[0].length);
        assertEquals(1, threeFolds[1].length);
        assertEquals(1, threeFolds[2].length);
        assertThrows(IllegalArgumentException.class, () -> ValidationDesign.split(x, new long[x.length]));
        assertThrows(IllegalArgumentException.class, () -> ValidationDesign.split(x, new long[1]));
    }

    @Test void rejectsUndefinedModelsAndPenalizesTailFailureBeforeComplexityTies() {
        double[][] x = IntStream.range(0, 64).mapToObj(i -> new double[] {i}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(r -> r[0]).toArray();
        var split = ValidationDesign.split(x);
        var partial = eq("only interior", 1, r -> Math.max(4, Math.min(r[0], 59)));
        var costly = eq("1*x+0", 5, r -> r[0]);
        var exact = eq("x", 1, r -> r[0]);
        var undefined = eq("undefined", 1, r -> r[0] == 63 ? Double.NaN : r[0]);
        var ranked = ModelValidation.rank(List.of(partial, costly, undefined, exact), x, y, split[1], split[2]);
        assertEquals(List.of(exact, costly, partial), ranked.stream().map(RankedEquation::model).toList());
        assertEquals(0, ranked.getLast().interiorNmse());
        assertTrue(ranked.getLast().edgeNmse() > 0);
    }

    @Test void distinguishesCompetingLawsOnCorrelatedInputsWithOneChangedCoordinate() {
        double[][] x = IntStream.rangeClosed(1, 32).mapToObj(i -> new double[] {i, 4 * i + 10}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(p -> p[0] * p[0]).toArray();
        var a = eq("x0**2", 2, p -> p[0] * p[0]);
        var b = eq("((x1-10)/4)**2", 4, p -> Math.pow((p[1] - 10) / 4, 2));
        var same = eq("x0*x0", 2, p -> p[0] * p[0]);
        var split = ValidationDesign.split(x);
        var ranked = ModelValidation.rank(List.of(a, b, same), x, y, split[1], split[2]);
        var suggested = ModelValidation.propose(ranked, x, y).orElseThrow();
        double[] point = suggested.inputs().stream().mapToDouble(Double::doubleValue).toArray();
        assertTrue(point[0] >= 1 && point[0] <= 32 && point[1] >= 14 && point[1] <= 138);
        assertFalse(Arrays.stream(x).anyMatch(row -> Arrays.equals(row, point)));
        assertEquals(a.predict(point), suggested.firstPrediction());
        assertEquals(b.predict(point), suggested.secondPrediction());
        assertTrue(Math.abs(suggested.firstPrediction() - suggested.secondPrediction()) > 1);
        assertTrue(ModelValidation.propose(ModelValidation.rank(List.of(a, same), x, y, split[1], split[2]), x, y)
                .isEmpty());
    }

    @Test void cannotProposeExperimentsFromInadequateOrUndefinedAlternatives() {
        double[][] x = {{0}, {1}, {2}, {3}};
        double[] y = {0, 1, 2, 3};
        var first = new RankedEquation(eq("x", 1, p -> p[0]), 0, 0, 0);
        var undefined = new RankedEquation(eq("integer domain", 1,
                p -> p[0] == Math.rint(p[0]) ? p[0] : Double.NaN), 0, 0, 0);
        var overfit = new RankedEquation(eq("large", 1, p -> 1e20), .1, .1, .1);
        assertTrue(ModelValidation.propose(List.of(first, undefined, overfit), x, y).isEmpty());
        assertTrue(ModelValidation.propose(List.of(overfit, first), x, y).isEmpty());
    }

    @Test void avoidsRecommendingMeasurementsAlreadyMadeOutsideTheTrainingSubsample() {
        double[][] x = {{0}, {1}, {2}, {3}};
        double[] y = {0, 1, 2, 3};
        var linear = new RankedEquation(eq("linear", 1, p -> p[0]), 0, 0, 0);
        var competitor = new RankedEquation(eq("perturbed", 1, p -> p[0] + 3 * Math.sin(Math.PI * p[0])),
                0, 0, 0);
        var ranks = List.of(linear, competitor);
        assertTrue(ModelValidation.propose(ranks, x, y).isPresent());
        double[][] previouslySupplied = {{0}, {.5}, {1}, {1.5}, {2}, {2.5}, {3}};
        assertTrue(ModelValidation.propose(ranks, x, y, previouslySupplied).isEmpty());
    }

    @Test void handlesExtremeUnitsAndConstantFolds() {
        double[][] x = {{1}, {1}, {2}, {2}, {3}, {3}};
        for (double unit : new double[] {1e-250, 1e250}) {
            double[] y = Arrays.stream(x).mapToDouble(r -> r[0] * unit).toArray();
            var exact = eq("exact", 1, r -> r[0] * unit);
            var wrong = eq("twice", 1, r -> 2 * r[0] * unit);
            var ranked = ModelValidation.rank(List.of(wrong, exact), x, y, new int[] {0, 1}, new int[] {4, 5});
            assertEquals(exact, ranked.getFirst().model());
            assertTrue(Double.isFinite(ranked.getLast().selectionScore()));
            assertTrue(ranked.getLast().selectionScore() > 0);
        }
    }

    @Test void comparesEachConstraintWithItsOwnFreeFitOnBothValidationSets() {
        double[][] x = {{1}, {2}, {3}, {4}, {5}, {6}};
        double[] y = {1, 2, 3, 4, 5, 6};
        int[] interior = {0, 1, 2};
        int[] edge = {3, 4, 5};
        var winner = eq("x0", 1, r -> r[0]);
        var free = eq("free", 5, r -> r[0] + .25);
        var linked = eq("restricted", 3, r -> r[0] + (r[0] <= 3 ? .25 : .75));
        var invalid = eq("undefined", 2, r -> Double.NaN);
        var ranked = ModelValidation.rank(List.of(winner, free, linked, invalid), x, y, interior, edge);
        var comparisons = ModelValidation.compareCoefficients(ranked, Map.of(linked, free, winner, invalid),
                x, y, interior, edge);
        assertEquals(1, comparisons.size());
        var comparison = comparisons.getFirst();
        assertEquals(free, comparison.unrestricted().model());
        assertEquals(linked, comparison.restricted().model());
        assertTrue(comparison.withinInteriorStandardError());
        assertFalse(comparison.withinEdgeStandardError());
        assertFalse(comparison.withinOneStandardError());
    }

    private static EquationModel eq(String expression, int complexity, ToDoubleFunction<double[]> evaluator) {
        return new EquationModel("test", expression, complexity, evaluator);
    }
}
