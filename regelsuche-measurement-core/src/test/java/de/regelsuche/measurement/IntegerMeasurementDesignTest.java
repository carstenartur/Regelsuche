package de.regelsuche.measurement;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IntegerMeasurementDesignTest {
    @Test void closestWitnessAndWideSignedDifferenceAreExact() {
        int[][] readings = {{Integer.MIN_VALUE, 3}, {Integer.MAX_VALUE, 3}};
        assertEquals(new IntegerMeasurementDesign.Score(4_294_967_295L, 0, 0, 1),
                IntegerMeasurementDesign.score(readings, new int[]{0}));
        assertEquals(new IntegerMeasurementDesign.Score(0, 1, 0, 1),
                IntegerMeasurementDesign.score(readings, new int[0]));
        assertThrows(IllegalArgumentException.class,
                () -> IntegerMeasurementDesign.score(readings, new int[]{1, 1}));
        assertThrows(IllegalArgumentException.class,
                () -> IntegerMeasurementDesign.search(new int[][]{{1}, {}}, 1, 100));
    }

    @Test void sparseBudgetSkipsInfeasibleSupersetsEvenBeyondLongMaskWidth() {
        int[][] rows = new int[2][100];
        rows[1][98] = 1;
        rows[1][99] = 1;
        var result = IntegerMeasurementDesign.search(rows, 1, 201);
        assertEquals(List.of(98), result.selected());
        assertEquals(101, result.candidates());
        assertEquals(201, result.work());
        assertFalse(result.improves(result));
        assertThrows(IllegalArgumentException.class, () -> IntegerMeasurementDesign.search(rows, 1, 200));
    }

    @Test void comparesRankingAndBudgetAgainstAllNumericMasks() {
        var random = new Random(4703);
        for (int t = 0; t < 100; t++) {
            int width = random.nextInt(8), limit = random.nextInt(width + 2);
            int[][] rows = new int[random.nextInt(6) + 2][width];
            for (int[] row : rows) for (int c = 0; c < width; c++) row[c] = random.nextInt(7) - 3;
            int bestMask = 0, bestGap = -1, bestAliases = 0;
            long work = 0, candidates = 0;
            for (int mask = 0; mask < (1 << width); mask++) {
                int size = Integer.bitCount(mask);
                if (size > limit) continue;
                candidates++;
                int gap = Integer.MAX_VALUE, aliases = 0;
                for (int i = 0; i < rows.length; i++) for (int j = 0; j < i; j++) {
                    work += 1 + size;
                    int distance = 0;
                    for (int c = 0; c < width; c++) if ((mask & (1 << c)) != 0)
                        distance = Math.max(distance, Math.abs(rows[i][c] - rows[j][c]));
                    if (distance == 0) aliases++;
                    gap = Math.min(gap, distance);
                }
                if (gap > bestGap || (gap == bestGap && (aliases < bestAliases
                        || (aliases == bestAliases && size < Integer.bitCount(bestMask))))) {
                    bestMask = mask;
                    bestGap = gap;
                    bestAliases = aliases;
                }
            }
            var expected = new ArrayList<Integer>();
            for (int c = 0; c < width; c++) if ((bestMask & (1 << c)) != 0) expected.add(c);
            var found = IntegerMeasurementDesign.search(rows, limit, work);
            assertEquals(expected, found.selected());
            assertEquals(bestGap, found.score().gap());
            assertEquals(bestAliases, found.score().aliasedPairs());
            assertEquals(candidates, found.candidates());
            assertEquals(work, found.work());
        }
    }
}
