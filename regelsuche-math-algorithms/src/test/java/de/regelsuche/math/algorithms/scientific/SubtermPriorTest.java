package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class SubtermPriorTest {
    @Test void neutralAndInvalidInputs() {
        double[][] x = {{1}, {2}, {3}};
        double[] y = {1, 4, 9};
        assertSame(SubtermPrior.empty(), SubtermPrior.train(0, 0));
        assertEquals(.5, SubtermPrior.empty().score(x, y, y));
        assertThrows(IllegalArgumentException.class, () -> SubtermPrior.train(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> SubtermPrior.train(Integer.MAX_VALUE, 1));
        var model = SubtermPrior.train(100, 145L);
        assertThrows(IllegalArgumentException.class, () -> model.score(x, y, new double[0]));
        assertEquals(0, model.score(x, y, new double[]{1, 1, 1}));
        assertEquals(0, model.score(x, y, new double[]{1, Double.NaN, 1}));
        assertEquals(0, model.score(x, y, new double[]{Double.POSITIVE_INFINITY, 2, 1}));
        double score = model.score(x, y, new double[]{Double.MAX_VALUE, 12, -Double.MAX_VALUE});
        assertTrue(score >= 0 && score <= 1);
    }

    @Test void deterministicWithExchangeableInputColumns() {
        double[][] x = {{1, -3}, {2, -1}, {3, 5}, {6, 8}, {1, 9}};
        var swapped = Arrays.stream(x).map(row -> new double[]{row[1], row[0]}).toArray(double[][]::new);
        double[] y = {4, 9, 4, 4, 64}, delta = {4, 3, -2, -2, -8};
        var a = SubtermPrior.train(2048, 24);
        var b = SubtermPrior.train(2048, 24);
        assertEquals(2048, a.trained());
        assertEquals(a.score(x, y, delta), b.score(swapped, y, delta));
    }

    @Test void prefersActualTermOnSeparateSyntheticProducts() {
        var model = SubtermPrior.train(8192, 17);
        var random = new SplittableRandom(21);
        int wins = 0;
        for (int k = 0; k < 100; k++) {
            double[][] x = new double[12][3];
            double[] y = new double[12], u = new double[12], v = new double[12];
            for (int i = 0; i < y.length; i++) {
                double a = x[i][0] = random.nextDouble(.1, 3);
                double b = x[i][1] = random.nextDouble(.1, 3);
                double c = x[i][2] = random.nextDouble(.1, 3);
                u[i] = a + b;
                v[i] = a - b;
                y[i] = (u[i] + c) * (u[i] - StrictMath.sqrt(c));
            }
            if (model.score(x, y, u) > model.score(x, y, v)) wins++;
        }
        assertTrue(wins > 80);
    }
}
