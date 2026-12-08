package de.regelsuche.math.algorithms.sequence;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TripleWindingTest {
    @Test
    void matchesDirectSummationAtAllPairsIncludingTheBoundaryRow() {
        int width = 8;
        int shift = 2 * width;
        int[] rows = {0, 1, 4, 6, 8, 15};
        int[] weights = {3, 0, 19, 53, 2, 1};
        for (int prime : List.of(67, 1_000_000_007, Integer.MAX_VALUE)) {
            var field = new SmallPrimeFactorials(width, prime);
            var third = new TripleWinding(rows, weights, width, field);
            for (int i = 0; i < rows.length; i++) {
                for (int j = i + 1; j < rows.length; j++) {
                    int direct = 0;
                    for (int k = 0; k < rows.length; k++) {
                        int gapI = rows[k] - rows[i];
                        int gapJ = rows[k] - rows[j];
                        int first = correction(field, gapI, shift);
                        int second = correction(field, gapJ, shift);
                        direct = field.add(direct, field.times(weights[k], field.times(first, second)));
                    }
                    assertEquals(direct, field.times(3, third.thirdWeight(i, j, rows[j] - rows[i])));
                }
            }
        }
    }

    private static int correction(SmallPrimeFactorials field, int gap, int shift) {
        return field.times(gap * gap, field.times(field.inverse(gap - shift), field.inverse(gap + shift)));
    }
}
