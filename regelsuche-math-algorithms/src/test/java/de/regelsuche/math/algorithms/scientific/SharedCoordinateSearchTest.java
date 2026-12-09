package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class SharedCoordinateSearchTest {
    @Test
    void reusesACompositeArgumentAsFactorAndInsideCosine() {
        transfers(row -> {
            double z = Math.log(row[0]) + row[1];
            return 1.347 * z * Math.cos(z) - .731 * Math.sqrt(row[0]) + .29;
        });
    }

    @Test
    void sharesARatioBetweenTheNumeratorAndDenominator() {
        transfers(row -> {
            double z = row[0] / row[1];
            return (1.23 * z + .719 * Math.sin(z)) / (1 + .382 * z);
        });
    }

    @Test
    void reusesANestedUnaryExpressionInTwoDifferentProducts() {
        transfers(row -> {
            double u = row[0], z = Math.sin(Math.log(row[1]));
            return u * u * z + u * z * z + Math.log(row[1]);
        });
    }

    @Test
    void lastAxisAndBothNonlinearTermsRemainEligibleAtTheDimensionLimits() {
        var random = new SplittableRandom(93271);
        var x = new double[36][8];
        for (var row : x) Arrays.setAll(row, ignored -> random.nextDouble(.65, 2.25));
        ToDoubleFunction<double[]> law = row -> {
            double z = row[0] + Math.sin(row[7]);
            return Math.sin(z) + Math.sqrt(z) + z;
        };
        var y = Arrays.stream(x).mapToDouble(law).toArray();
        var point = new double[]{3.5, 2, 1, 0, 3, 5, 1, .4};
        assertTrue(SharedCoordinateSearch.fit(x, y).stream().anyMatch(model ->
                Math.abs(model.predict(point) - law.applyAsDouble(point)) < 1e-9));
    }

    @Test
    void nearlyCollinearProductsCannotExhaustTheBudgetBeforeLaterInputPairs() {
        var random = new SplittableRandom(42196);
        var x = new double[144][3];
        for (var row : x) Arrays.setAll(row, ignored -> random.nextDouble(140, 540));
        ToDoubleFunction<double[]> law = row -> {
            double z = row[1] + row[2];
            return 1.268 * z - z * z + z * Math.sqrt(row[1]) + Math.sin(z);
        };
        var y = Arrays.stream(x).mapToDouble(law).toArray();
        var point = new double[]{135, 92, 130};
        assertTrue(SharedCoordinateSearch.fit(x, y).stream().anyMatch(model ->
                Math.abs(model.predict(point) - law.applyAsDouble(point)) < 1e-7));
    }

    @Test
    void checksEveryFittingRowAndRejectsNoise() {
        var x = inputs();
        var y = Arrays.stream(x).mapToDouble(SharedCoordinateSearchTest::logSum).toArray();
        assertFalse(SharedCoordinateSearch.fit(x, y).isEmpty());
        y[1] += .25;
        assertTrue(SharedCoordinateSearch.fit(x, y).isEmpty());
        var random = new SplittableRandom(18491);
        Arrays.setAll(y, ignored -> random.nextDouble(-1, 1));
        assertTrue(SharedCoordinateSearch.fit(x, y).isEmpty());
    }

    @Test
    void respectsDimensionLimitsAndRejectsAConstantResponse() {
        var x = inputs();
        var y = Arrays.stream(x).mapToDouble(SharedCoordinateSearchTest::logSum).toArray();
        assertTrue(SharedCoordinateSearch.fit(Arrays.copyOf(x, 35), Arrays.copyOf(y, 35)).isEmpty());
        var wide = Arrays.stream(x).map(row -> Arrays.copyOf(row, 9)).toArray(double[][]::new);
        assertTrue(SharedCoordinateSearch.fit(wide, y).isEmpty());
        Arrays.fill(y, 2.5);
        assertTrue(SharedCoordinateSearch.fit(x, y).isEmpty());
    }

    private static double logSum(double[] row) {
        double z = row[0] + Math.sin(row[1]);
        return z + Math.log(z);
    }

    private static double[][] inputs() {
        var random = new SplittableRandom(73816);
        var x = new double[128][2];
        for (var row : x) Arrays.setAll(row, ignored -> random.nextDouble(.65, 2.25));
        return x;
    }

    private static void transfers(ToDoubleFunction<double[]> law) {
        var x = inputs();
        var y = Arrays.stream(x).mapToDouble(law).toArray();
        var savedX = Arrays.stream(x).map(double[]::clone).toArray(double[][]::new);
        var savedY = y.clone();
        var models = SharedCoordinateSearch.fit(x, y);
        for (int i = 0; i < x.length; i++) assertArrayEquals(savedX[i], x[i]);
        assertArrayEquals(savedY, y);
        for (var model : models) {
            assertEquals("shared_coordinate", model.family());
            assertFalse(model.formula().orElseThrow().expression().contains("x2"), model::expression);
        }
        var random = new SplittableRandom(73511);
        var test = new double[64][2];
        for (var row : test) Arrays.setAll(row, ignored ->
                random.nextBoolean() ? random.nextDouble(.18, .55) : random.nextDouble(2.4, 4));
        assertTrue(models.stream().anyMatch(model -> Arrays.stream(test).allMatch(row ->
                Math.abs(model.predict(row) - law.applyAsDouble(row)) < 1e-9)),
                () -> models.stream().map(EquationModel::expression).toList().toString());
    }
}
