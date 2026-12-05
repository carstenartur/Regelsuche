package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RelativeErrorSelectionTest {
    @Test void distinguishesABiasedZeroCrossingFromASmallProportionalCalibrationError() {
        double[] signals = {-100, -10, -1, -.1, 0, .1, 1, 10, 100};
        double[][] x = IntStream.range(0, 18).mapToObj(i -> new double[] {signals[i % 9]}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(r -> r[0]).toArray();
        var offset = new EquationModel("offset", "x0+0.25", 2, r -> r[0] + .25);
        var gain = new EquationModel("gain", "1.01*x0", 2, r -> r[0] * 1.01);
        var ranked = ModelValidation.rank(List.of(offset, gain), x, y,
                IntStream.range(0, 9).toArray(), IntStream.range(9, 18).toArray());
        var result = result(ranked);
        assertSame(offset, result.best().orElseThrow().model());
        var relative = result.relativeErrorSelection().orElseThrow();
        assertSame(gain, relative.model());
        assertEquals(1 - 1 / 1.01, relative.interiorRelativeTailError(), 2e-16);
        assertEquals(relative.interiorRelativeTailError(), relative.edgeRelativeTailError());
    }

    @Test void scoresOppositeExtremeMagnitudesAndSignedZeroInTargetUnits() {
        // Four points per fold: the largest two discrepancies are 2 (opposite signs) and 1 (missed zero).
        for (double scale : new double[] {Double.MIN_VALUE, 1, Double.MAX_VALUE}) {
            double[][] x = {{0}, {1}, {2}, {3}};
            double[] y = {-scale, -0.0, 0, scale};
            double[] predictions = {scale, scale, -0.0, scale};
            var model = new EquationModel("example", "test", 1, r -> predictions[(int) r[0]]);
            int[] rows = {0, 1, 2, 3};
            var fit = ModelValidation.rank(List.of(model), x, y, rows, rows).getFirst();
            assertEquals(1.5, fit.interiorRelativeTailError());
            assertEquals(1.5, fit.edgeRelativeTailError());
        }
    }

    @Test void groupedSearchReportsTheTwoWholeSeriesHoldoutsOfTheSelectedFormula() {
        int rows = 150;
        double[][] x = new double[rows][2];
        double[] y = new double[rows];
        long[] series = new long[rows];
        for (int i = 0; i < rows; i++) {
            series[i] = i / 10;
            x[i][0] = (i % 10 - 4.5) / 3;
            x[i][1] = series[i] - 7;
            y[i] = x[i][0] + .1 * x[i][1] + .003 * Math.cos(i);
        }
        int[][] folds = ValidationDesign.split(x, series);
        var choice = ScientificEquationSearch.discover(x, y, series).relativeErrorSelection().orElseThrow();
        assertEquals(referenceTail(choice.model(), x, y, folds[1]), choice.interiorRelativeTailError(), 1e-13);
        assertEquals(referenceTail(choice.model(), x, y, folds[2]), choice.edgeRelativeTailError(), 1e-13);
    }

    private static double referenceTail(EquationModel model, double[][] x, double[] y, int[] fold) {
        double[] errors = Arrays.stream(fold).mapToDouble(row -> {
            double prediction = model.predict(x[row]);
            double scale = Math.max(Math.abs(y[row]), Math.abs(prediction));
            return scale == 0 ? 0 : Math.abs(prediction - y[row]) / scale;
        }).sorted().toArray();
        return Arrays.stream(errors).skip(errors.length - (long) Math.ceil(Math.sqrt(errors.length))).average().orElseThrow();
    }

    @Test void usesBothFoldsSkipsUnmeasuredEvidenceAndResolvesNumericalTiesByOriginalRank() {
        var model = new EquationModel("example", "x0", 1, r -> r[0]);
        var unmeasured = new RankedEquation(model, 0, 0, 0);
        assertTrue(result(List.of(unmeasured)).relativeErrorSelection().isEmpty());
        var failsEdge = new RankedEquation(model, .01, .01, .01, 0, .5);
        var uniform = new RankedEquation(model, .02, .02, .02, .1, .1);
        assertSame(uniform, result(List.of(unmeasured, failsEdge, uniform)).relativeErrorSelection().orElseThrow());
        var numerical = new RankedEquation(model, 0, 0, 0, Math.ulp(1.0), 0);
        var exact = new RankedEquation(model, 0, 0, 0, 0, 0);
        assertSame(numerical, result(List.of(numerical, exact)).relativeErrorSelection().orElseThrow());
    }

    private static EquationSearchResult result(List<RankedEquation> ranked) {
        return new EquationSearchResult(1, 32, 9, 9, ranked, Optional.empty(), Optional.empty());
    }
}
