package de.regelsuche.math.algorithms.sequence;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class WindingLogDerivativeTest {
    @Test
    void matchesEveryAssignmentOfUpToSixShiftsOnGappedAndBoundaryRows() {
        int width = 8;
        int order = 6;
        int[][] shapes = {{0}, {0, 1, 2, 3}, {1, 2, 5, 6, 7}, {0, 1, 2, 3, 15}, {2, 4, 9, 15}};
        for (int prime : new int[]{113, 1_000_000_007, Integer.MAX_VALUE}) {
            var field = new SmallPrimeFactorials(width, prime, 14);
            for (int[] rows : shapes) {
                int[] expected = new int[order + 1];
                int signPower = 1;
                for (int q = 1; q <= order; q++) {
                    signPower = field.times(signPower, prime - 4);
                    int coefficient = shiftedDeterminants(rows.clone(), 0, q, 2 * width, field);
                    expected[q] = field.times(signPower, coefficient);
                }
                assertArrayEquals(expected, new WindingLogDerivative(width, rows, field).coefficients(order));
            }
        }
    }

    private static int shiftedDeterminants(int[] rows, int pos, int left, int step, SmallPrimeFactorials field) {
        if (pos == rows.length) {
            if (left != 0) return 0;
            int value = 1;
            for (int i = 0; i < rows.length; i++) {
                value = field.times(value, field.inverseFactorial(rows[i]));
                for (int j = 0; j < i; j++) {
                    int gap = rows[i] - rows[j];
                    value = field.times(value, gap < 0 ? field.prime + gap : gap);
                }
            }
            return value;
        }
        int original = rows[pos];
        int total = 0;
        for (int shift = 0; shift <= left; shift++) {
            rows[pos] = original + step * shift;
            total = field.add(total, shiftedDeterminants(rows, pos + 1, left - shift, step, field));
        }
        rows[pos] = original;
        return total;
    }
}
