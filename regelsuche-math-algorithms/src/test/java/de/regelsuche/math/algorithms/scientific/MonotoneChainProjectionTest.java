package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class MonotoneChainProjectionTest {
    @Test void poolsNonlocalViolationsAndKeepsOrderedData() {
        assertArrayEquals(new double[]{1.25, 1.25, 1.25, 1.25},
                MonotoneChainProjection.project(new double[]{3, 1, 2, -1}, () -> {}));
        double[] ordered = {-4, -4, 0, 3, 8};
        assertArrayEquals(ordered, MonotoneChainProjection.project(ordered, () -> {}));
    }

    @Test void independentKktConditionsCharacterizeTheUniqueProjection() {
        Random random = new Random(7731501);
        for (int trial = 0; trial < 80; trial++) {
            double[] input = new double[2 + trial % 31];
            for (int i = 0; i < input.length; i++) input[i] = 4 * random.nextDouble() - 2;
            double[] result = MonotoneChainProjection.project(input, () -> {});
            double prefix = 0;
            for (int i = 0; i < input.length; i++) {
                prefix += input[i] - result[i];
                if (i + 1 < input.length) {
                    assertTrue(result[i] <= result[i + 1], "primal order");
                    assertTrue(prefix >= -1e-12, "nonnegative inequality multiplier");
                    assertEquals(0, prefix * (result[i] - result[i + 1]), 1e-11, "complementarity");
                }
            }
            assertEquals(0, prefix, 1e-11, "zero-sum normal of an unbounded translation-invariant cone");
        }
    }

    @Test void primitiveWorkAndCancellationRemainBounded() {
        AtomicInteger work = new AtomicInteger();
        MonotoneChainProjection.project(new double[]{4, 3, 2, 1}, work::incrementAndGet);
        assertEquals(7, work.get());
        assertThrows(CancellationException.class,
                () -> MonotoneChainProjection.project(new double[]{2, 1}, () -> { throw new CancellationException(); }));
        assertThrows(ArithmeticException.class,
                () -> MonotoneChainProjection.project(new double[]{Double.NaN}, () -> {}));
    }
}
