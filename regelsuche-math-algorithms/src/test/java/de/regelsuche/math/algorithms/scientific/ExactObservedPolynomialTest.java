package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ExactObservedPolynomialTest {
    private final int[][] folds = {{0,1,2,3,4,5,6,7}, {8,9}, {10,11}};

    @Test
    void learnsReducedRationalCoefficientsAcrossPermutedColumnsAndDyadicInputs() {
        var x = new double[12][2];
        var y = new double[12];
        for (int i = 0; i < x.length; i++) {
            double v = 1.5 * (i - 3);
            x[i] = new double[]{i % 3, v};
            y[i] = v * v / 3.0 + 17.0 * v - 0.5;
        }
        var candidates = ExactObservedPolynomial.fit(x, y, folds);
        assertEquals(1, candidates.size());
        var model = candidates.getFirst();
        assertTrue(model.expression().contains("/"), model::expression);
        assertEquals(40.0 * 40.0 / 3.0 + 17.0 * 40.0 - .5,
                model.predict(new double[]{1, 40}), 1e-12);
        assertEquals(y[11], model.predict(x[11]), 1e-12);
    }

    @Test
    void inconsistentDuplicatesUnresolvedAxesAndNoisyHoldoutsCannotClaimExactness() {
        var x = new double[12][1];
        var y = new double[12];
        for (int i = 0; i < y.length; i++) { x[i][0] = i; y[i] = 19 * i + 3; }
        for (int row : new int[]{7, 8, 11}) {
            y[row] += 0.5;
            assertTrue(ExactObservedPolynomial.fit(x, y, folds).isEmpty());
            y[row] -= 0.5;
        }
        x[11][0] = Math.nextUp(x[11][0]);
        assertTrue(ExactObservedPolynomial.fit(x, y, folds).isEmpty());
        x[11][0] = 11;
        x[5][0] = x[4][0];
        assertTrue(ExactObservedPolynomial.fit(x, y, folds).isEmpty());
        for (int i = 0; i < x.length; i++) { x[i][0] = i % 2; y[i] = i % 2; }
        assertTrue(ExactObservedPolynomial.fit(x, y, folds).isEmpty());
    }
}
