package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class DiscriminatingMeasurementTest {
    @Test
    void distinguishesNativePredictorsWithTheSameDisplayText() {
        var first = candidate("same display", ScientificNativeProgram.input(0));
        var second = candidate("same display", ScientificNativeProgram.input(0).add(ScientificNativeProgram.literal(1)));
        var step = result(first, second).designMeasurement(new double[][]{{4}}, .01, .01, 2).orElseThrow();
        assertEquals(List.of(first, second), step.predictions().stream().map(DiscriminatingMeasurement.Prediction::equation).toList());
        assertEquals(List.of(first), step.compatibleWith(4));
        assertEquals(List.of(second), step.compatibleWith(5));
    }

    @Test
    void countsTheSameNativePredictorOnceBeforeApplyingTheCandidateLimit() {
        var first = candidate("first label", ScientificNativeProgram.input(0).add(ScientificNativeProgram.literal(1)));
        var duplicate = candidate("another label", ScientificNativeProgram.input(0).add(ScientificNativeProgram.literal(1)));
        var rival = candidate("rival", ScientificNativeProgram.input(0).add(ScientificNativeProgram.literal(2)));
        var step = result(first, duplicate, rival).designMeasurement(new double[][]{{4}}, .01, .01, 2).orElseThrow();
        assertEquals(List.of(first, rival), step.predictions().stream().map(DiscriminatingMeasurement.Prediction::equation).toList());
        assertEquals(List.of(first), step.compatibleWith(5));
        assertEquals(List.of(rival), step.compatibleWith(6));
    }

    @Test
    void retainsDifferentNativeOperationOrders() {
        var large = ScientificNativeProgram.literal(1e16);
        var negative = ScientificNativeProgram.literal(-1e16);
        var input = ScientificNativeProgram.input(0);
        var first = candidate("a+b+x", large.add(negative).add(input));
        var second = candidate("a+b+x", large.add(negative.add(input)));
        var step = result(first, second).designMeasurement(new double[][]{{1}}, 0, .01, 2).orElseThrow();
        assertEquals(List.of(1.0, 0.0), step.predictions().stream().map(DiscriminatingMeasurement.Prediction::value).toList());
        assertEquals(1, step.worstCaseRemaining());
    }

    @Test
    void retainsNativeGuardsEvenWhenTheOfferedPredictionAgrees() {
        var first = candidate("x", ScientificNativeProgram.input(0));
        var guarded = candidate("x", ScientificNativeProgram.input(0).requireFinite());
        var rival = candidate("x+1", ScientificNativeProgram.input(0).add(ScientificNativeProgram.literal(1)));
        var step = result(first, guarded, rival).designMeasurement(new double[][]{{4}}, .01, .01, 3).orElseThrow();
        assertEquals(3, step.predictions().size());
        assertEquals(2, step.worstCaseRemaining());
        assertEquals(List.of(first, guarded), step.compatibleWith(4));
    }

    @Test
    void retainsTheLiteralBitsOfNativePredictors() {
        var positive = candidate("zero", ScientificNativeProgram.literal(0.0));
        var negative = candidate("zero", ScientificNativeProgram.literal(-0.0));
        var rival = candidate("one", ScientificNativeProgram.literal(1));
        var step = result(positive, negative, rival).designMeasurement(new double[][]{{4}}, 0, .01, 3).orElseThrow();
        assertEquals(3, step.predictions().size());
        assertEquals(2, step.worstCaseRemaining());
        assertEquals(0L, Double.doubleToRawLongBits(step.predictions().get(0).value()));
        assertEquals(Long.MIN_VALUE, Double.doubleToRawLongBits(step.predictions().get(1).value()));
    }

    @Test
    void keepsOpaquePredictorsDistinctAndReusesOnlyTheSameEvaluatorObject() {
        var firstCalls = new AtomicInteger();
        var secondCalls = new AtomicInteger();
        ToDoubleFunction<double[]> firstFunction = x -> { firstCalls.incrementAndGet(); return x[0]; };
        ToDoubleFunction<double[]> secondFunction = x -> { secondCalls.incrementAndGet(); return x[0] + 1; };
        var first = candidate("same display", firstFunction);
        var duplicate = candidate("different display", firstFunction);
        var second = candidate("same display", secondFunction);
        var step = result(first, duplicate, second).designMeasurement(new double[][]{{4}}, .01, .01, 2).orElseThrow();
        assertEquals(List.of(first, second), step.predictions().stream().map(DiscriminatingMeasurement.Prediction::equation).toList());
        assertEquals(1, firstCalls.get());
        assertEquals(1, secondCalls.get());
    }

    @Test
    void appliesValidationAndTheCandidateLimitBeforeEvaluatingPredictions() {
        ToDoubleFunction<double[]> forbidden = x -> { throw new AssertionError("ineligible predictor executed"); };
        var invalid = new RankedEquation(candidate("invalid", forbidden).model(), .02, 0, 0);
        var first = candidate("a", ScientificNativeProgram.input(0));
        var second = candidate("b", ScientificNativeProgram.input(0).add(ScientificNativeProgram.literal(1)));
        var later = candidate("later", forbidden);
        var step = result(invalid, first, second, later).designMeasurement(new double[][]{{4}}, .01, .01, 2).orElseThrow();
        assertEquals(List.of(first, second), step.predictions().stream().map(DiscriminatingMeasurement.Prediction::equation).toList());
    }

    @Test
    void prefersBalancedSeparationToOneLargeOutlierAndReportsAllPossibleSurvivors() {
        var fit = result(candidate("a", x -> 0), candidate("b", x -> x[0] == 1 ? 0 : 10),
                candidate("c", x -> x[0] == 1 ? 0 : 20), candidate("d", x -> x[0] == 1 ? 1e4 : 30));
        var step = fit.designMeasurement(new double[][]{{1}, {2}}, 1, 0.01, 4).orElseThrow();
        assertEquals(1, step.candidateIndex());
        assertEquals(1, step.worstCaseRemaining());
        assertEquals("b", step.compatibleWith(11).getFirst().model().expression());
        assertEquals(2, step.compatibleWith(15, 5).size());
    }

    @Test
    void rejectsInvalidPointsAndBoundsAndAbstainsForUndefinedRivalOrNumericalTies() {
        var fit = result(candidate("a", x -> x[0]), candidate("b", x -> x[0] < 0 ? Double.NaN : x[0] + 1));
        assertTrue(fit.designMeasurement(new double[][]{{-5}}, 0, 1, 2).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> fit.designMeasurement(new double[][]{{0, 1}}, 0, 1, 2));
        assertThrows(IllegalArgumentException.class, () -> fit.designMeasurement(new double[][]{{0}}, -1, 1, 2));
        assertThrows(IllegalArgumentException.class, () -> fit.designMeasurement(new double[][]{{0}}, new double[0], 1, 2));
        assertThrows(IllegalArgumentException.class, () -> fit.designMeasurement(new double[][]{{0}}, 0, 1, 1));
        var close = result(candidate("a", x -> 1), candidate("b", x -> Math.nextUp(1.0)));
        assertTrue(close.designMeasurement(new double[][]{{0}}, 0, 1, 2).isEmpty());
        var extremes = result(candidate("a", x -> -Double.MAX_VALUE), candidate("b", x -> Double.MAX_VALUE));
        assertTrue(extremes.designMeasurement(new double[][]{{0}}, Double.MAX_VALUE, 1, 2).isEmpty());
        assertEquals(1, extremes.designMeasurement(new double[][]{{0}}, Math.nextDown(Double.MAX_VALUE), 1, 2)
                .orElseThrow().worstCaseRemaining());
    }

    @Test
    void worstBlockGivesARareConditionAVoteAndUndefinedModelsCannotWin() {
        var badOnRare = candidate("common", x -> x[0] == 1 ? 0 : 1);
        var steady = candidate("steady", x -> 0.8);
        var undefined = candidate("undefined", x -> x[0] == 1 ? Double.NaN : 1);
        var fit = result(badOnRare, steady, undefined);
        double[][] x = new double[100][1];
        x[99][0] = 1;
        double[] y = new double[x.length];
        Arrays.fill(y, 1);
        long[] block = new long[x.length];
        assertEquals(badOnRare, fit.validateOnBlocks(x, y, block).getFirst().equation());
        block[99] = 1;
        var list = fit.validateOnBlocks(x, y, block);
        assertEquals(2, list.size());
        assertEquals(steady, list.getFirst().equation());
        assertEquals(.2, list.getFirst().worstRelativeTailError(), 1e-12);
        assertThrows(IllegalArgumentException.class, () -> fit.validateOnBlocks(x, y, new long[0]));
    }

    @Test
    void combinedSelectionRetainsEarlierEvidenceAndRequiresOriginalRelativeScores() {
        var missing = candidate("missing", x -> 0);
        var model = missing.model();
        var earlyWinner = new RankedEquation(model, .01, .01, 1, .02, .03);
        var lateWinner = new RankedEquation(model, .01, .01, 1, .1, .3);
        var fit = result(missing, earlyWinner, lateWinner);
        var checked = fit.validateOnBlocks(new double[][]{{1}}, new double[]{0}, new long[]{55});
        assertEquals(earlyWinner, BlockValidation.selectIncludingDiscovery(checked).orElseThrow().equation());
        assertTrue(BlockValidation.selectIncludingDiscovery(List.of(checked.getFirst())).isEmpty());
    }

    private static RankedEquation candidate(String expression, ToDoubleFunction<double[]> f) {
        return new RankedEquation(new EquationModel("test", expression, 1, f), 0, 0, 0);
    }

    private static EquationSearchResult result(RankedEquation... models) {
        return new EquationSearchResult(1, 3, 1, 1, List.of(models), Optional.empty(), Optional.empty());
    }
}
