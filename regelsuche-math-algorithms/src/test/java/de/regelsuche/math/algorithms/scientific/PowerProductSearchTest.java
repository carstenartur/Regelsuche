package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class PowerProductSearchTest {
    @Test
    void recoversSignedScaleAndFractionalPowersAndRespectsTheirDomain() {
        double[][] observations = inputs();
        ToDoubleFunction<double[]> law = x -> -3.7 * Math.sqrt(x[0]) / (x[1] * x[2]);
        EquationModel model = best(observations, law, "power_product");
        double[] independent = {6.25, 0.8, 3};
        assertEquals(law.applyAsDouble(independent), model.predict(independent), 1e-11);
        assertTrue(Double.isNaN(model.predict(new double[]{-1, 2, 3})));
        assertTrue(Double.isNaN(model.predict(new double[]{4, 0, 3})));
    }

    @Test
    void identifiesShiftedSumAndRadialFactorsAtUnseenCoordinates() {
        double[][] observations = inputs();
        List<ToDoubleFunction<double[]>> laws = List.of(
                x -> 2.7 * x[0] / (1 + x[1]),
                x -> -0.4 / (x[0] + x[2]),
                x -> 1.9 * x[1] / (x[0] - x[2]),
                x -> 0.3 * Math.sqrt(x[0] * x[0] + x[2] * x[2]) / x[1]);
        for (ToDoubleFunction<double[]> law : laws) {
            EquationModel model = best(observations, law, "composed_power_product");
            for (double[] point : new double[][]{{0.35, 2.5, 8}, {4.1, 4.5, 1.25}}) {
                assertEquals(law.applyAsDouble(point), model.predict(point), 1e-10);
            }
        }
    }

    @Test
    void fitsElementaryFunctionsOfPairsWithUnseenInputsAndUnusedCoordinates() {
        double[][] observations = inputs();
        List<ToDoubleFunction<double[]>> laws = List.of(
                x -> 1.7 * x[2] * Math.cos(x[0] / x[1]),
                x -> -2.4 * Math.log(x[0] + x[2]) / x[1],
                x -> 5.1 * Math.pow(1 + Math.pow(x[0] / x[2], 2), -0.5));
        for (ToDoubleFunction<double[]> law : laws) {
            double[] y = Arrays.stream(observations).mapToDouble(law).toArray();
            var models = PowerProductSearch.fitElementary(observations, y);
            var best = models.stream().min(Comparator.comparingDouble(model -> {
                double error = 0;
                for (int i = 0; i < y.length; i++) error += Math.abs(y[i] - model.predict(observations[i]));
                return error;
            })).orElseThrow();
            for (double[] point : new double[][]{{0.55, 4.8, 2.7}, {5, 2, 0.7}}) {
                assertEquals(law.applyAsDouble(point), best.predict(point), 1e-9);
            }
        }
    }

    @Test
    void aFunctionCannotHideAnUndefinedIntermediateQuotient() {
        var factor = ElementaryFactors.forFeatures(2).stream()
                .filter(f -> f.text().equals("exp((x0/x1))")).findFirst().orElseThrow();
        assertTrue(Double.isNaN(factor.value().applyAsDouble(new double[]{-1, 0})));
    }

    @Test
    void zeroColumnsAndDependentCoordinatesLeaveAUsableIdentifiableDirection() {
        double[][] observations = inputs();
        for (int i = 0; i < observations.length; i++) {
            observations[i][0] = (i % 5 == 0 ? 0 : (i % 2 == 0 ? -1 : 1) * observations[i][0]);
            observations[i][1] = observations[i][0];
            observations[i][2] = 0;
        }
        ToDoubleFunction<double[]> law = x -> -2 * x[0] * x[0] * x[0];
        EquationModel model = best(observations, law, "power_product");
        assertEquals(54.0, model.predict(new double[]{-3, -3, 0}), 1e-10);
        assertEquals(0.0, model.predict(new double[]{0, 0, 0}), 0);
    }

    @Test
    void zeroResponseDoesNotInventAProduct() {
        double[][] x = inputs();
        assertTrue(PowerProductSearch.fit(x, new double[x.length]).isEmpty());
    }

    @Test
    void centeredFitHandlesAnInterceptAndDifferentColumnScales() {
        double[][] variables = inputs();
        double[][] columns = new double[2][variables.length];
        double[] y = new double[variables.length];
        for (int i = 0; i < variables.length; i++) {
            columns[0][i] = variables[i][0] * 1e140;
            columns[1][i] = variables[i][1] * 1e-140;
            y[i] = 3 + 2 * variables[i][0] - 7 * variables[i][1];
        }
        double[] slopes = CenteredLeastSquares.solve(columns, y);
        assertEquals(2, slopes[0] * 1e140, 1e-10);
        assertEquals(-7, slopes[1] * 1e-140, 1e-10);
    }

    private static EquationModel best(double[][] x, ToDoubleFunction<double[]> law, String family) {
        double[] y = Arrays.stream(x).mapToDouble(law).toArray();
        List<EquationModel> candidates = PowerProductSearch.fit(x, y).stream()
                .filter(model -> model.family().equals(family)).toList();
        assertFalse(candidates.isEmpty());
        return candidates.stream().min(Comparator.comparingDouble(model -> {
            double error = 0;
            for (int i = 0; i < x.length; i++) {
                error = Math.max(error, Math.abs(y[i] - model.predict(x[i])));
            }
            return error;
        })).orElseThrow();
    }

    private static double[][] inputs() {
        Random random = new Random(72);
        double[][] values = new double[160][3];
        for (double[] row : values) {
            Arrays.setAll(row, ignored -> 1 + 3 * random.nextDouble());
        }
        return values;
    }
}
