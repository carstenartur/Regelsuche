package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ExactMultivariateSearchTest {
    private static final int[][] FOLDS = {indices(0,40), indices(40,52), indices(52,64)};

    private static int[] indices(int start, int end) { return IntStream.range(start, end).toArray(); }

    private double[][] points() {
        var random = new Random(97943);
        return IntStream.range(0, 64).mapToObj(i -> new double[]{
                3 * random.nextInt(-9, 10), 3 * random.nextInt(-9, 10), 3 * random.nextInt(-9, 10)}).toArray(double[][]::new);
    }

    @Test
    void verifiesDenseAffineBilinearAndQuadraticModelsOnNewRationalCoordinates() {
        var x = points();
        for (int kind = 0; kind < 3; kind++) {
            final int law = kind;
            var y = java.util.Arrays.stream(x).mapToDouble(row -> value(row, law)).toArray();
            var models = ExactMultivariateSearch.fit(x, y, FOLDS);
            var probe = new double[]{89.25, -39.5, 205.5};
            assertTrue(models.stream().anyMatch(m -> Math.abs(m.predict(probe)-value(probe, law)) < 1e-8),
                    () -> "law " + law + ": " + models);
        }
    }

    private double value(double[] row, int law) {
        double affine = 5 + row[0]/3 + 7*row[1];
        return switch (law) {
            case 0 -> affine + 3*row[2];
            case 1 -> affine - 5*row[0]*row[1]/3;
            default -> affine - row[0]*row[1]/3 + 7*row[0]*row[0]/3 - 11*row[1]*row[1]/3;
        };
    }

    @Test
    void validatesEveryFitAndHoldoutRowAndRejectsInexactTargets() {
        var x = points();
        var y = java.util.Arrays.stream(x).mapToDouble(row -> value(row, 1)).toArray();
        for (int index : new int[]{27, 45, 61}) {
            y[index] += .5;
            assertTrue(ExactMultivariateSearch.fit(x, y, FOLDS).isEmpty());
            y[index] -= .5;
        }
        y[7] = Math.nextUp(y[7]);
        assertTrue(ExactMultivariateSearch.fit(x, y, FOLDS).isEmpty());
    }

    @Test
    void refusesCoordinateAliasesAndOnlyOneGenuinelyActiveVariable() {
        var x = points();
        var y = java.util.Arrays.stream(x).mapToDouble(row -> 2*row[0]+3).toArray();
        assertTrue(ExactMultivariateSearch.fit(x, y, FOLDS).isEmpty());
        for (double[] row : x) { row[1] = row[0]+1; row[2] = 2*row[0]; }
        assertTrue(ExactMultivariateSearch.fit(x, y, FOLDS).isEmpty());
        assertFalse(ObservedPolynomialBases.designs(points(), FOLDS[0]).isEmpty());
    }
}
