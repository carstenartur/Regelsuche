package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.CoefficientMeasurement.Agreement.BOTH;
import static de.regelsuche.math.algorithms.scientific.CoefficientMeasurement.Agreement.NEITHER;
import static de.regelsuche.math.algorithms.scientific.CoefficientMeasurement.Agreement.RESTRICTED_ONLY;
import static de.regelsuche.math.algorithms.scientific.CoefficientMeasurement.Agreement.UNRESTRICTED_ONLY;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class CoefficientMeasurementTest {
    private static CoefficientComparison pair(ToDoubleFunction<double[]> free, ToDoubleFunction<double[]> restricted) {
        var a = new EquationModel("free", "free", 4, 2, free);
        var b = new EquationModel("restricted", "restricted", 3, 1, restricted);
        return new CoefficientComparison(new RankedEquation(a, 0, 0, 0), new RankedEquation(b, 0, 0, 0),
                true, true);
    }

    @Test void choosesFeasiblePointWithLargestGuaranteedMarginAndKeepsPredictionsFrozen() {
        var pair = pair(x -> 2 * x[0] + x[1], x -> 2 * x[0] + 2 * x[1]);
        double[][] feasible = {{1, 8}, {2, 5}, {4, -5}};
        assertEquals(0, pair.designMeasurement(feasible, 1).orElseThrow().candidateIndex());
        var probe = pair.designMeasurement(feasible, new double[]{3, 1, 1}).orElseThrow();
        assertSame(pair, probe.comparison());
        assertEquals(1, probe.candidateIndex());
        assertEquals(1, probe.absoluteError());
        feasible[1][1] = 90;
        assertEquals(List.of(2., 5.), probe.inputs());
        assertEquals(9, probe.unrestrictedPrediction());
        assertEquals(14, probe.restrictedPrediction());
        assertEquals(UNRESTRICTED_ONLY, probe.assess(10));
        assertEquals(RESTRICTED_ONLY, probe.assess(13));
        assertEquals(NEITHER, probe.assess(11.5));
        assertEquals(BOTH, probe.assess(11.5, 2.5));
    }

    @Test void skipsPolesAndSharedValuesAndAbstainsWhenClosedIntervalsTouch() {
        var pair = pair(x -> Math.sqrt(x[0]), x -> 1 / Math.sqrt(x[0]));
        assertTrue(pair.designMeasurement(new double[][]{{-1}, {0}, {1}}, 0).isEmpty());
        assertTrue(pair.designMeasurement(new double[][]{{4}}, .75).isEmpty());
        var probe = pair.designMeasurement(new double[][]{{-1}, {0}, {1}, {4}}, Math.nextDown(.75)).orElseThrow();
        assertEquals(3, probe.candidateIndex());
        assertEquals(NEITHER, probe.assess(0, .125));
        assertEquals(BOTH, probe.assess(1.25, .75));
        var rounding = pair(x -> x[0], x -> Math.nextUp(x[0]));
        assertTrue(rounding.designMeasurement(new double[][]{{1}, {-Double.MAX_VALUE}}, 0).isEmpty());
        assertTrue(pair.designMeasurement(new double[0][], 0).isEmpty());
    }

    @Test void handlesOverflowingSeparationAndSubnormalEndpointReadings() {
        double maximum = Double.MAX_VALUE;
        var pair = pair(x -> x[0], x -> x[1]);
        double[][] candidates = {{-0.75 * maximum, maximum}, {-maximum, maximum}};
        var best = pair.designMeasurement(candidates, .875 * maximum).orElseThrow();
        assertEquals(1, best.candidateIndex());
        assertTrue(pair.designMeasurement(candidates, maximum).isEmpty());
        assertEquals(BOTH, best.assess(0, maximum));
        assertEquals(RESTRICTED_ONLY, CoefficientMeasurement.assess(-Double.MIN_VALUE, maximum, maximum, maximum));
        assertEquals(UNRESTRICTED_ONLY, CoefficientMeasurement.assess(0, 2 * Double.MIN_VALUE, 0, Double.MIN_VALUE));
        var small = pair.designMeasurement(new double[][]{{0, 65 * Double.MIN_VALUE}}, 32 * Double.MIN_VALUE);
        assertTrue(small.isPresent());
    }

    @Test void agreesWithExactIndependentRankingAcrossBinaryExponents() {
        var rng = new Random(126_331L);
        var pair = pair(x -> x[0], x -> x[1]);
        for (int run = 0; run < 12; run++) {
            double[][] points = new double[100][2];
            double[] bounds = new double[100];
            BigDecimal best = BigDecimal.ZERO;
            int expected = -1;
            for (int i = 0; i < points.length; i++) {
                int exponent = run % 2 == 0 ? 1023 : rng.nextInt(2_046) - 1_022;
                points[i][0] = Math.scalb(-rng.nextDouble(0.5, 1.75), exponent);
                points[i][1] = Math.scalb(rng.nextDouble(0.5, 1.75), exponent);
                bounds[i] = Math.scalb(rng.nextDouble(0.45, 1.75), exponent);
                var margin = new BigDecimal(points[i][1]).subtract(new BigDecimal(points[i][0]))
                        .subtract(new BigDecimal(bounds[i]).multiply(BigDecimal.TWO));
                if (margin.compareTo(best) > 0) {
                    best = margin;
                    expected = i;
                }
            }
            assertEquals(expected, pair.designMeasurement(points, bounds)
                    .map(CoefficientMeasurement::candidateIndex).orElse(-1));
        }
    }

    @Test void rejectsBadInputsEvenAfterFindingAValidCandidateOrSkippingAPrediction() {
        var pair = pair(x -> x[0], x -> -x[0]);
        assertThrows(IllegalArgumentException.class, () -> pair.designMeasurement(new double[0][], Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> pair.designMeasurement(new double[][]{{1}}, new double[0]));
        assertThrows(IllegalArgumentException.class, () -> pair.designMeasurement(new double[][]{null}, 0));
        assertThrows(IllegalArgumentException.class, () -> pair.designMeasurement(new double[][]{{}}, 0));
        assertThrows(IllegalArgumentException.class, () -> pair.designMeasurement(new double[][]{{1}, null}, 0));
        assertThrows(IllegalArgumentException.class, () -> pair.designMeasurement(new double[][]{{1}, {}}, 0));
        assertThrows(IllegalArgumentException.class, () -> pair.designMeasurement(new double[][]{{1}, {Double.NaN}}, 0));
        assertThrows(IllegalArgumentException.class,
                () -> pair.designMeasurement(new double[][]{{1}, {0}}, new double[]{0, -1}));
        var probe = pair.designMeasurement(new double[][]{{1}}, 0).orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> probe.assess(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> probe.assess(10, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> CoefficientMeasurement.assess(Double.NaN, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> CoefficientMeasurement.assess(0, Double.NEGATIVE_INFINITY, 1, 0));
    }

    @Test void manuallyConstructedProposalRequiresValidCoordinatesAndResolvablePredictions() {
        var pair = pair(x -> x[0], x -> -x[0]);
        var point = List.of(1.);
        assertThrows(IllegalArgumentException.class, () -> new CoefficientMeasurement(pair, -1, point, 1, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new CoefficientMeasurement(pair, 0, List.of(), 1, -1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new CoefficientMeasurement(pair, 0, List.of(Double.POSITIVE_INFINITY), 1, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new CoefficientMeasurement(pair, 0, point, 1, -1, 1));
    }

    @Test void pairedFitCriterionRequiresInteriorAndEdgeAgreementIndependentlyOfDesign() {
        var fitting = pair(x -> x[0], x -> -x[0]);
        for (boolean interior : List.of(false, true)) {
            for (boolean edge : List.of(false, true)) {
                var comparison = new CoefficientComparison(fitting.unrestricted(), fitting.restricted(), interior, edge);
                assertEquals(interior && edge, comparison.withinOneStandardError());
                assertEquals(UNRESTRICTED_ONLY, comparison.designMeasurement(new double[][]{{1}}, 0)
                        .orElseThrow().assess(1));
            }
        }
    }
}
