package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class PairPriorTest {
    @Test void neutralAndInvalidInputs() {
        double[] x = {1, 2, 3}, y = {1, 4, 9};
        assertSame(PairPrior.empty(), PairPrior.train(0, 0));
        assertEquals(.5, PairPrior.empty().score(y, x, x));
        assertThrows(IllegalArgumentException.class, () -> PairPrior.train(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> PairPrior.train(Integer.MAX_VALUE, 1));
        var prior = PairPrior.train(100, 145L);
        assertThrows(IllegalArgumentException.class, () -> prior.score(y, x, new double[0]));
        assertEquals(0, prior.score(y, x, new double[]{1, 1, 1}));
        assertEquals(0, prior.score(y, new double[]{1, Double.NaN, 1}, x));
        assertEquals(0, prior.score(new double[]{Double.POSITIVE_INFINITY, 2, 1}, x, y));
        double score = prior.score(y, x, new double[]{Double.MAX_VALUE, 12, -Double.MAX_VALUE});
        assertTrue(score >= 0 && score <= 1);
    }

    @Test void exchangeableAndDeterministic() {
        var p = PairPrior.train(4096, 7103);
        var q = PairPrior.train(4096, 7103);
        assertEquals(4096, p.trained());
        var rng = new SplittableRandom(912805L);
        for (int k = 0; k < 100; k++) {
            double[] a = rng.doubles(12, -2, 2).toArray();
            double[] b = rng.doubles(12, -2, 2).toArray();
            double[] y = rng.doubles(12, -2, 2).toArray();
            assertEquals(p.score(y, a, b), q.score(y, b, a));
            double value = p.score(y, a, a);
            assertTrue(value >= 0 && value <= 1);
        }
    }

    @Test void interactionWithZeroIndividualCorrelations() {
        var p = PairPrior.train(16384, 89);
        double[] a = {-1, -1, -1, -1, 1, 1, 1, 1};
        double[] b = {-1, -1, 1, 1, -1, -1, 1, 1};
        double[] c = {-1, 1, -1, 1, -1, 1, -1, 1};
        double[] y = {1, 1, -1, -1, -1, -1, 1, 1};
        assertTrue(p.score(y, a, b) > p.score(y, a, c));
        assertTrue(p.score(y, a, b) > p.score(y, b, c));
    }
}
