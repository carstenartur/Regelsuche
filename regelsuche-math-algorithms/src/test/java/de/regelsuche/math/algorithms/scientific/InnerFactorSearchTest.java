package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class InnerFactorSearchTest {
    @Test
    void solvesTheProductWithoutDividingByAVanishingFactor() {
        var x = inputs(3);
        for (int i = 0; i < x.length; i += 9) x[i][0] = 0;
        ToDoubleFunction<double[]> law = v -> v[0] * (1.27361 + .75 * Math.log(v[1]) - .5 * Math.sqrt(v[2]));
        transfers(x, law, 1);
        var inconsistent = Arrays.stream(x).mapToDouble(law).toArray();
        inconsistent[9] = 4;
        assertTrue(InnerFactorSearch.fit(x, inconsistent).isEmpty());
    }

    @Test
    void fitsInnerWeightsInTheNumeratorAndDenominatorWithTheCorrectSigns() {
        var x = inputs(3);
        transfers(x, v -> (-2.5 + 3 * v[1] + .5 * Math.sqrt(v[0])) / (v[2] + 2.5), 0);
        transfers(x, v -> (1.5 + 2 * Math.cos(v[2])) / (v[0] + .5 * Math.log(v[1]) + 3), 0);
    }

    @Test
    void findsTheSharedNonlinearFactorWithIrrelevantInputs() {
        transfers(inputs(8), v -> .25 + Math.sin(v[7]) * (1.231457 + 2.7593 * v[0] - .5 * Math.sqrt(v[2])), 2);
    }

    @Test
    void fitsMoreThanTwoInnerTermsAndKeepsAnAdditiveBackground() {
        var x = inputs(4);
        transfers(x, v -> (1.3517 * v[0] - 2 * v[1] + Math.sqrt(v[2]) + .25 * Math.log(v[0]))
                / Math.sin(v[3]), 1);
        transfers(x, v -> v[1] + Math.sqrt(v[3]) * (v[0] - 1.5 * Math.log(v[2]) + 3 * v[1]), 0);
    }

    @Test
    void skipsOverflowingColumnsAndRejectsNonfiniteObservations() {
        var x = inputs(4);
        for (var v : x) v[3] *= 1e240;
        transfers(x, v -> 1.5 + v[0] * (2 * v[1] + .25 * v[2]), 0);
        var y = Arrays.stream(x).mapToDouble(v -> v[0] * (2 * v[1] + .25 * v[2])).toArray();
        y[23] = Double.NaN;
        assertTrue(InnerFactorSearch.fit(x, y).isEmpty());
    }

    @Test
    void rejectsUninformativeTargetsAndCoincidentColumns() {
        var x = inputs(3);
        var y = new double[x.length];
        Arrays.fill(y, 3.5);
        assertTrue(InnerFactorSearch.fit(x, y).isEmpty());
        for (int i = 0; i < y.length; i++) {
            Arrays.fill(x[i], 1);
            y[i] = i;
        }
        assertTrue(InnerFactorSearch.fit(x, y).isEmpty());
    }

    private static double[][] inputs(int columns) {
        var random = new SplittableRandom(7154);
        var x = new double[128][columns];
        for (var row : x) Arrays.setAll(row, ignored -> random.nextDouble(.7, 2.4));
        return x;
    }

    private static void transfers(double[][] x, ToDoubleFunction<double[]> law, int parameters) {
        var y = Arrays.stream(x).mapToDouble(law).toArray();
        var models = InnerFactorSearch.fit(x, y);
        var random = new SplittableRandom(90515);
        var test = new double[64][x[0].length];
        for (var row : test) Arrays.setAll(row, ignored -> random.nextDouble(.15, 4));
        assertTrue(models.stream().anyMatch(model -> model.formula().isPresent()
                && model.fittedParameterCount() == parameters && Arrays.stream(test).allMatch(row ->
                Math.abs(model.predict(row) - law.applyAsDouble(row)) < 1e-10)));
    }
}
