package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class InnerCoordinateSearchTest {
    @Test
    void learnsTwoContinuousWeightsAndPhaseInsideOneFunction() {
        var x = inputs();
        ToDoubleFunction<double[]> law = v -> 1.37 * Math.sin(1.8321 * v[0] - .927 * Math.sqrt(v[1]) + .319) - .56;
        assertTransfers(x, law, new double[][]{{3.4, .11}, {.27, 4.5}, {5.73, 1.02}});
    }

    @Test
    void handlesDecreasingArgumentsAndFactorsThatVanish() {
        var x = inputs();
        x[0][1] = 0;
        ToDoubleFunction<double[]> law = v -> 1.27 * v[1] * Math.log(2.6483 - v[0]) - .319;
        assertTransfers(x, law, new double[][]{{2.55, .28}, {.2, 3.11}, {.95, 0}});
    }

    @Test
    void retainsTinyDomainShiftsAndAllowsAnObservedSquareRootBoundary() {
        var rows = interval(1, 3);
        var logs = nonlinear(rows, v -> 5 + Math.log(v[0] - 5e-11));
        assertTrue(logs.stream().anyMatch(m -> Double.isNaN(m.predict(new double[]{1e-11}))
                && Math.abs(m.predict(new double[]{.3}) - (5 + Math.log(.3 - 5e-11))) < 1e-12));
        assertTransfers(interval(0, 2.375), v -> 17 + 1.51237 * Math.sqrt(2.375 - v[0]),
                new double[][]{{2.375}, {-4.1}});
        assertTransfers(interval(0, 1), v -> Math.sqrt(1.00001 - v[0]), new double[][]{{1.000005}, {-.4}});
    }

    @Test
    void fallsBackToQuadratureWhenAddingAPhaseLosesPrecision() {
        assertTransfers(interval(1e8, 1e8 + 4), v -> 2 * Math.cos(v[0]) + 1.2 * Math.sin(v[0]),
                new double[][]{{1e8 - 19}, {1e8 + 80}});
    }

    @Test
    void fitsTheEntireFoldAndRejectsUnsupportedShapes() {
        var x = inputs();
        var y = Arrays.stream(x).mapToDouble(v -> Math.exp(-1.342 * (v[0] - v[1]))).toArray();
        y[1] += .2;
        assertTrue(InnerCoordinateSearch.fit(x, y).isEmpty());
        assertTrue(InnerCoordinateSearch.fit(new double[35][1], new double[35]).isEmpty());
        assertTrue(InnerCoordinateSearch.fit(new double[x.length][9], y).isEmpty());
        assertTrue(InnerCoordinateSearch.fit(x, new double[x.length]).isEmpty());
    }

    private static double[][] interval(double low, double high) {
        var x = new double[120][1];
        for (int i = 0; i < x.length; i++) x[i][0] = low + (high - low) * i / (x.length - 1);
        return x;
    }

    private static double[][] inputs() {
        var random = new SplittableRandom(3157);
        var x = new double[120][2];
        for (var v : x) Arrays.setAll(v, ignored -> random.nextDouble(.6, 2.2));
        return x;
    }

    private static List<EquationModel> nonlinear(double[][] x, ToDoubleFunction<double[]> law) {
        return InnerCoordinateSearch.fit(x, Arrays.stream(x).mapToDouble(law).toArray()).stream()
                .filter(m -> m.family().equals("inner_coordinate")).toList();
    }

    private static void assertTransfers(double[][] x, ToDoubleFunction<double[]> law, double[][] external) {
        var models = nonlinear(x, law);
        assertTrue(models.stream().anyMatch(m -> m.formula().isPresent() && Arrays.stream(external)
                .allMatch(v -> Math.abs(m.predict(v) - law.applyAsDouble(v)) < 1e-9)),
                () -> models.stream().map(EquationModel::expression).toList().toString());
    }
}
