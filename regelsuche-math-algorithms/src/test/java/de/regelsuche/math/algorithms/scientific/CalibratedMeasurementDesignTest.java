package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class CalibratedMeasurementDesignTest {
    @Test
    void snapshotsCalibrationRowsAndKeepsForecastBoundsWithTheirFrozenPredictions() {
        double[][] x = {{-1}};
        double[] y = {0};
        var rows = new ResidualCalibration(x, y);
        double[] fitted = {0};
        var first = candidate("a", p -> p[0] < 0 ? 1 : fitted[0]);
        var second = candidate("b", p -> p[0] < 0 ? 5 : 7);
        var third = candidate("c", p -> p[0] < 0 ? 0 : 30);
        var prepared = result(first, second, third).calibrateMeasurementDesign(rows, .01, 3);
        x[0][0] = 100;
        y[0] = 1000;
        rows.inputs()[0][0] = 200;
        rows.targets()[0] = 2000;
        assertEquals(-1, rows.inputs()[0][0]);
        assertEquals(0, rows.targets()[0]);
        assertEquals(List.of(1.0, 5.0, 0.0), prepared.residuals().stream()
                .map(CalibratedMeasurementDesign.Residual::absoluteResidual).toList());
        var measurement = prepared.designMeasurement(new double[][]{{1}}, 0).orElseThrow();
        assertEquals(5, measurement.absoluteError());
        assertEquals(List.of(1.0, 5.0, 0.0), measurement.predictions().stream()
                .map(DiscriminatingMeasurement.Prediction::absoluteError).toList());
        assertEquals(List.of(second), measurement.compatibleWith(2));
        assertTrue(measurement.compatibleWith(2, 1).isEmpty());
        fitted[0] = 100;
        assertEquals(List.of(first), measurement.compatibleWith(0));
        assertThrows(UnsupportedOperationException.class, () -> prepared.residuals().clear());
        assertThrows(IllegalArgumentException.class, () -> measurement.compatibleWith(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> measurement.compatibleWith(0, -1));
        var refit = result(candidate("a", p -> p[0] < 0 ? 9 : 0), second, third)
                .calibrateMeasurementDesign(rows, .01, 3);
        assertEquals(9, refit.residuals().getFirst().absoluteResidual());
        assertEquals(1, prepared.residuals().getFirst().absoluteResidual());
    }

    @Test
    void handlesNestedAndTouchingClosedIntervalsInPredictionOrder() {
        var prepared = table(new double[]{10, 0, 1, 0}, new double[][]{{0, -5, 6, 20}});
        var step = prepared.designMeasurement(new double[][]{{0}}, 0).orElseThrow();
        assertEquals(2, step.worstCaseRemaining());
        assertEquals(2, step.compatibleWith(-5).size());
        assertEquals(2, step.compatibleWith(5).size());
        var touching = table(new double[]{1, 2}, new double[][]{{0, 3}, {0, 4}});
        assertTrue(touching.designMeasurement(new double[][]{{0}}, 0).isEmpty());
        assertEquals(1, touching.designMeasurement(new double[][]{{0}, {1}}, 0).orElseThrow().candidateIndex());
    }

    @Test
    void intervalRankingMatchesAnIndependentExhaustiveSubsetReference() {
        var random = new SplittableRandom(61924031);
        for (int trial = 0; trial < 80; trial++) {
            int count = 2 + random.nextInt(5);
            double[] radii = new double[count];
            for (int i = 0; i < count; i++) radii[i] = random.nextInt(9) / 4.;
            double[][] values = new double[7][count];
            double[][] points = new double[values.length][1];
            double[] errors = new double[values.length];
            for (int p = 0; p < values.length; p++) {
                points[p][0] = p;
                errors[p] = random.nextInt(3) / 4.;
                for (int i = 0; i < count; i++) values[p][i] = random.nextInt(-8, 9) / 2.;
            }
            var actual = table(radii, values).designMeasurement(points, errors);
            Reference best = null;
            for (int p = 0; p < values.length; p++) {
                var score = reference(p, values[p], radii, errors[p]);
                if (score.pairs() > 0 && (best == null || compare(score, best) > 0)) best = score;
            }
            if (best == null) assertTrue(actual.isEmpty(), "trial " + trial);
            else {
                var step = actual.orElseThrow();
                assertEquals(best.index(), step.candidateIndex(), "trial " + trial);
                assertEquals(best.overlap(), step.worstCaseRemaining(), "trial " + trial);
            }
        }
    }

    @Test
    void preparesOnlyEligibleDistinctPredictorsOnceAndProtectsRowsFromEvaluators() {
        var calls = new AtomicInteger();
        ToDoubleFunction<double[]> function = p -> {
            if (p[0] < 0) calls.incrementAndGet();
            p[0] = 999;
            return 0;
        };
        var first = candidate("a", function);
        var duplicate = candidate("alias", function);
        var rival = candidate("a", p -> p[0]);
        var forbidden = candidate("bad", p -> { throw new AssertionError("ineligible model evaluated"); });
        var invalid = new RankedEquation(forbidden.model(), .02, 0, 0);
        var rows = new ResidualCalibration(new double[][]{{-1}, {-2}}, new double[]{0, 0});
        var prepared = result(invalid, first, duplicate, rival, forbidden).calibrateMeasurementDesign(rows, .01, 2);
        assertEquals(List.of(first, rival), prepared.residuals().stream()
                .map(CalibratedMeasurementDesign.Residual::equation).toList());
        assertEquals(2, prepared.residuals().getLast().absoluteResidual());
        assertEquals(2, calls.get());
        prepared.designMeasurement(new double[][]{{10}, {20}, {30}}, 0).orElseThrow();
        prepared.designMeasurement(new double[][]{{40}}, 0).orElseThrow();
        assertEquals(2, calls.get(), "held-out residuals must not be recomputed for each offer");
        assertEquals(-1, rows.inputs()[0][0]);
        var nativeFirst = candidate("first", ScientificNativeProgram.input(0));
        var nativeAlias = candidate("alias", ScientificNativeProgram.input(0));
        var nativeRival = candidate("first", ScientificNativeProgram.input(0).add(ScientificNativeProgram.literal(1)));
        assertEquals(List.of(nativeFirst, nativeRival), result(nativeFirst, nativeAlias, nativeRival)
                .calibrateMeasurementDesign(rows, .01, 2).residuals().stream()
                .map(CalibratedMeasurementDesign.Residual::equation).toList());
    }

    @Test
    void unknownCalibrationAndOverflowCannotSilentlyRemoveARival() {
        var a = candidate("a", p -> p[0] < 0 ? 0 : 0);
        var b = candidate("b", p -> p[0] < 0 ? 0 : 10);
        var rows = new ResidualCalibration(new double[][]{{-1}}, new double[]{0});
        for (var invalid : List.<ToDoubleFunction<double[]>>of(p -> Double.NaN, p -> Double.POSITIVE_INFINITY,
                p -> { throw new ArithmeticException("undefined"); })) {
            var prepared = result(a, b, candidate("invalid", invalid)).calibrateMeasurementDesign(rows, .01, 3);
            assertEquals(3, prepared.residuals().size());
            assertEquals(CalibratedMeasurementDesign.Status.UNDEFINED_PREDICTION, prepared.residuals().getLast().status());
            assertTrue(prepared.designMeasurement(new double[][]{{1}}, 0).isEmpty());
        }
        var overflow = result(a, b, candidate("huge", p -> Double.MAX_VALUE)).calibrateMeasurementDesign(
                new ResidualCalibration(new double[][]{{-1}}, new double[]{-Double.MAX_VALUE}), .01, 3);
        assertEquals(CalibratedMeasurementDesign.Status.RESIDUAL_OVERFLOW, overflow.residuals().getLast().status());
        assertTrue(overflow.designMeasurement(new double[][]{{1}}, 0).isEmpty());
        var hugeRadius = table(new double[]{Double.MAX_VALUE, 0}, new double[][]{{-Double.MAX_VALUE, Double.MAX_VALUE}});
        assertTrue(hugeRadius.designMeasurement(new double[][]{{0}}, Double.MIN_VALUE).isEmpty());
        var undefinedAtOffer = result(a, b, candidate("domain", p -> p[0] < 0 ? 0 : Double.NaN))
                .calibrateMeasurementDesign(rows, .01, 3);
        assertTrue(undefinedAtOffer.designMeasurement(new double[][]{{1}}, 0).isEmpty());
    }

    @Test
    void roundsResidualsAndSumsOutwardAndComparesOverflowingEndpointsExactly() {
        var rows = new ResidualCalibration(new double[][]{{-1}}, new double[]{-Double.MIN_VALUE});
        var prepared = result(candidate("a", p -> p[0] < 0 ? 1 : 0), candidate("b", p -> p[0] < 0 ? 0 : 10))
                .calibrateMeasurementDesign(rows, .01, 2);
        assertEquals(Math.nextUp(1.0), prepared.residuals().getFirst().absoluteResidual());
        var summed = table(new double[]{1, 0}, new double[][]{{0, 10}})
                .designMeasurement(new double[][]{{0}}, Double.MIN_VALUE).orElseThrow();
        assertEquals(Math.nextUp(1.0), summed.predictions().getFirst().absoluteError());
        var touching = table(new double[]{Double.MAX_VALUE, Double.MAX_VALUE},
                new double[][]{{-Double.MAX_VALUE, Double.MAX_VALUE}});
        assertTrue(touching.designMeasurement(new double[][]{{0}}, 0).isEmpty());
        var separate = table(new double[]{Math.nextDown(Double.MAX_VALUE), Math.nextDown(Double.MAX_VALUE)},
                new double[][]{{-Double.MAX_VALUE, Double.MAX_VALUE}}).designMeasurement(new double[][]{{0}}, 0).orElseThrow();
        assertEquals(1, separate.worstCaseRemaining());
        assertEquals(1, separate.compatibleWith(Double.MAX_VALUE).size());
        assertTrue(separate.compatibleWith(0).isEmpty());
        var ulp = table(new double[]{0, 0}, new double[][]{{1, Math.nextUp(1.0)}})
                .designMeasurement(new double[][]{{0}}, 0).orElseThrow();
        assertEquals(1, ulp.worstCaseRemaining());
    }

    @Test
    void validatesCalibrationDimensionsCoordinatesBoundsAndLimits() {
        assertThrows(IllegalArgumentException.class, () -> new ResidualCalibration(new double[0][], new double[0]));
        assertThrows(IllegalArgumentException.class, () -> new ResidualCalibration(new double[][]{{}}, new double[]{0}));
        assertThrows(IllegalArgumentException.class, () -> new ResidualCalibration(new double[][]{{1}, {1, 2}}, new double[]{0, 0}));
        assertThrows(IllegalArgumentException.class, () -> new ResidualCalibration(new double[][]{{Double.NaN}}, new double[]{0}));
        assertThrows(IllegalArgumentException.class, () -> new ResidualCalibration(new double[][]{{1}}, new double[]{Double.POSITIVE_INFINITY}));
        assertThrows(IllegalArgumentException.class, () -> new ResidualCalibration(new double[][]{{1}}, new double[0]));
        var fit = result(candidate("a", p -> 0), candidate("b", p -> 1));
        var rows = new ResidualCalibration(new double[][]{{-1}}, new double[]{0});
        assertThrows(IllegalArgumentException.class, () -> fit.calibrateMeasurementDesign(
                new ResidualCalibration(new double[][]{{1, 2}}, new double[]{0}), 1, 2));
        assertThrows(IllegalArgumentException.class, () -> fit.calibrateMeasurementDesign(rows, Double.NaN, 2));
        assertThrows(IllegalArgumentException.class, () -> fit.calibrateMeasurementDesign(rows, 1, 1));
        var prepared = fit.calibrateMeasurementDesign(rows, 1, 2);
        assertThrows(IllegalArgumentException.class, () -> prepared.designMeasurement(new double[][]{{1, 2}}, 0));
        assertThrows(IllegalArgumentException.class, () -> prepared.designMeasurement(new double[][]{{Double.NaN}}, 0));
        assertThrows(IllegalArgumentException.class, () -> prepared.designMeasurement(new double[][]{{1}}, -1));
        assertThrows(IllegalArgumentException.class, () -> prepared.designMeasurement(new double[][]{{1}}, new double[0]));
        assertTrue(prepared.designMeasurement(new double[0][], 0).isEmpty());
        assertTrue(result(candidate("only", p -> 0)).calibrateMeasurementDesign(rows, 1, 2)
                .designMeasurement(new double[][]{{1}}, 0).isEmpty());
    }

    private record Reference(int index, int overlap, long pairs, BigDecimal gap) {}

    private static Reference reference(int index, double[] predictions, double[] radii, double error) {
        var lows = new BigDecimal[predictions.length];
        var highs = new BigDecimal[predictions.length];
        for (int i = 0; i < predictions.length; i++) {
            var radius = new BigDecimal(radii[i]).add(new BigDecimal(error));
            lows[i] = new BigDecimal(predictions[i]).subtract(radius);
            highs[i] = new BigDecimal(predictions[i]).add(radius);
        }
        int overlap = 0;
        for (int mask = 1; mask < (1 << predictions.length); mask++) {
            BigDecimal low = null, high = null;
            for (int i = 0; i < predictions.length; i++) if ((mask & (1 << i)) != 0) {
                low = low == null ? lows[i] : low.max(lows[i]);
                high = high == null ? highs[i] : high.min(highs[i]);
            }
            if (low != null && low.compareTo(high) <= 0) overlap = Math.max(overlap, Integer.bitCount(mask));
        }
        long pairs = 0;
        var gap = BigDecimal.ZERO;
        for (int i = 0; i < predictions.length; i++) for (int j = i + 1; j < predictions.length; j++) {
            var distance = lows[i].subtract(highs[j]).max(lows[j].subtract(highs[i]));
            if (distance.signum() > 0) { pairs++; gap = gap.max(distance); }
        }
        return new Reference(index, overlap, pairs, gap);
    }

    private static int compare(Reference first, Reference second) {
        int order = Integer.compare(second.overlap(), first.overlap());
        if (order != 0) return order;
        order = Long.compare(first.pairs(), second.pairs());
        return order != 0 ? order : first.gap().compareTo(second.gap());
    }

    private static CalibratedMeasurementDesign table(double[] radii, double[][] values) {
        var equations = new ArrayList<RankedEquation>();
        for (int i = 0; i < radii.length; i++) {
            int column = i;
            equations.add(candidate("candidate-" + i, p -> p[0] < 0 ? radii[column] : values[(int) p[0]][column]));
        }
        return result(equations.toArray(RankedEquation[]::new)).calibrateMeasurementDesign(
                new ResidualCalibration(new double[][]{{-1}}, new double[]{0}), .01, radii.length);
    }

    private static RankedEquation candidate(String text, ToDoubleFunction<double[]> predictor) {
        return new RankedEquation(new EquationModel("test", text, 1, predictor), 0, 0, 0);
    }

    private static EquationSearchResult result(RankedEquation... equations) {
        return new EquationSearchResult(1, 3, 1, 1, List.of(equations), Optional.empty(), Optional.empty());
    }
}
