package de.regelsuche.math.algorithms.sequence;

import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CauchyGridConvolutionTest {
    @Test
    void matchesDirectProductsAcrossGridGapsAndTransformLengthBoundaries() {
        for (int prime : new int[]{998_244_353, 1_004_535_809, 2_013_265_921}) {
            for (int n : new int[]{256, 257, 513}) {
                int[] rows = IntStream.range(0, n).toArray();
                var field = new SmallPrimeFactorials(n, prime, 10);
                int[] vector = new Random(n).ints(n, 0, prime).toArray();
                for (int last : new int[]{n - 1, 2 * n - 1}) {
                    rows[n - 1] = last;
                    for (int shift : new int[]{2*n, 8*n}) {
                        int[] direct = new int[n];
                        for (int i = 0; i < n; i++) {
                            for (int j = 0; j < n; j++) {
                                int reciprocal = field.inverse(shift + rows[i] - rows[j]);
                                direct[i] = field.add(direct[i], field.times(vector[j], reciprocal));
                            }
                        }
                        assertArrayEquals(direct, CauchyGridConvolution.tryMultiply(rows, vector, shift, field));
                    }
                }
            }
        }
    }

    @Test
    void retainsDirectPathForShortGridsAndUnsuitablePrimes() {
        int[] rows = IntStream.range(0, 256).toArray();
        assertNull(CauchyGridConvolution.tryMultiply(rows, rows, 512, new SmallPrimeFactorials(256, 1_000_000_007)));
        int[] shortRows = IntStream.range(0, 255).toArray();
        assertNull(CauchyGridConvolution.tryMultiply(shortRows, shortRows, 510, new SmallPrimeFactorials(255, 998_244_353)));
    }
}
