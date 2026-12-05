package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class SparseRationalSearchTest {
    @Test
    void identifiesCoupledNumeratorAndDenominatorFromAnonymousColumns() {
        double[][] x = sample();
        ToDoubleFunction<double[]> law = v -> (2.3 + 3 * v[0] * v[1]) / (0.7 + 1.7 * v[1] * v[1] + 0.01 * v[0]);
        EquationModel model = select(x, law);
        for (double a : new double[]{-2, 0.5, 3}) {
            for (double b : new double[]{-1, 0, 4}) {
                double[] unseen = {a, b};
                assertEquals(law.applyAsDouble(unseen), model.predict(unseen), 2e-10);
            }
        }
    }

    @Test
    void permitsZeroDenominatorConstantAndMarksThePoleUndefined() {
        double[][] x = sample();
        EquationModel model = select(x, v -> (0.4 + v[0]) / v[1]);
        assertEquals(-3.2, model.predict(new double[]{1.2, -0.5}), 1e-11);
        assertFalse(Double.isFinite(model.predict(new double[]{2, 0})));
    }

    @Test
    void learnsNegativeSquareRootOfQuotient() {
        double[][] x = sample();
        EquationModel model = select(x, v -> -Math.sqrt((1 + v[1] * v[1]) / (1 + v[0] * v[0])));
        assertEquals(-Math.sqrt(10.0 / 17.0), model.predict(new double[]{-4, 3}), 2e-11);
        assertTrue(model.expression().contains("sqrt"));
    }

    @Test
    void toleratesLargeTranslationsUnitChangesAndDependentDirections() {
        double[][] x = sample();
        for (int i = 0; i < x.length; i++) {
            double a = x[i][0];
            double b = x[i][1];
            x[i] = new double[]{1e9 + 100 * a, 1e-6 * b, 2e-6 * b, 0.4};
        }
        ToDoubleFunction<double[]> law = v -> (1 + (v[0] - 1e9) / 100) / (2 + 0.5 * Math.pow(v[1] * 1e6, 2));
        EquationModel model = select(x, law);
        double[] unseen = {1e9 + 350, 3e-6, 6e-6, 0.4};
        assertEquals(law.applyAsDouble(unseen), model.predict(unseen), 2e-10);
    }

    @Test
    void constantOrInsufficientDataCannotIdentifyAQuotient() {
        assertTrue(SparseRationalSearch.fit(new double[25][2], new double[25]).isEmpty());
        assertTrue(SparseRationalSearch.fit(new double[10][2], new double[10]).isEmpty());
    }

    private static double[][] sample() {
        var random = new Random(19029);
        double[][] x = new double[240][2];
        for (double[] row : x) {
            row[0] = 3 * random.nextDouble() - 1;
            row[1] = 0.1 + 2 * random.nextDouble();
        }
        return x;
    }

    private static EquationModel select(double[][] x, ToDoubleFunction<double[]> f) {
        double[] y = Arrays.stream(x).mapToDouble(f).toArray();
        int[][] folds = ValidationDesign.split(x);
        double[][] fit = Arrays.stream(folds[0]).mapToObj(i -> x[i]).toArray(double[][]::new);
        double[] response = Arrays.stream(folds[0]).mapToDouble(i -> y[i]).toArray();
        var models = SparseRationalSearch.fit(fit, response);
        return ModelValidation.rank(models, x, y, folds[1], folds[2]).getFirst().model();
    }
}
