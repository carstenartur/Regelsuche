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
            int width = random.nextInt(8);
            int limit = random.nextInt(width + 2);
            int[][] rows = randomReadings(random, width);
            compareAllMasks(rows, limit);
        }
    }

    private static int[][] randomReadings(Random random, int width) {
        int[][] rows = new int[random.nextInt(6) + 2][width];
        for (int[] row : rows) {
            for (int c = 0; c < width; c++) row[c] = random.nextInt(7) - 3;
        }
        return rows;
    }

    private static void compareAllMasks(int[][] rows, int limit) {
        int width = rows[0].length;
        long pairs = (long) rows.length * (rows.length - 1) / 2;
        long work = 0, candidates = 0;
        MaskScore best = null;
        for (int mask = 0; mask < (1 << width); mask++) {
            if (Integer.bitCount(mask) > limit) continue;
            List<Integer> columns = columnsIn(mask, width);
            MaskScore candidate = scoreMask(rows, columns);
            if (best == null || candidate.beats(best)) best = candidate;
            work += pairs * (1 + columns.size());
            candidates++;
        }
        var found = IntegerMeasurementDesign.search(rows, limit, work);
        assertNotNull(best);
        assertEquals(best.columns(), found.selected());
        assertEquals(best.gap(), found.score().gap());
        assertEquals(best.aliases(), found.score().aliasedPairs());
        assertEquals(candidates, found.candidates());
        assertEquals(work, found.work());
    }

    private static List<Integer> columnsIn(int mask, int width) {
        var columns = new ArrayList<Integer>();
        for (int c = 0; c < width; c++) {
            if ((mask & (1 << c)) != 0) columns.add(c);
        }
        return columns;
    }

    private static MaskScore scoreMask(int[][] rows, List<Integer> columns) {
        int gap = Integer.MAX_VALUE, aliases = 0;
        for (int i = 0; i < rows.length; i++) {
            for (int j = 0; j < i; j++) {
                int distance = distance(rows[i], rows[j], columns);
                if (distance == 0) aliases++;
                gap = Math.min(gap, distance);
            }
        }
        return new MaskScore(columns, gap, aliases);
    }

    private static int distance(int[] a, int[] b, List<Integer> columns) {
        int distance = 0;
        for (int column : columns) {
            distance = Math.max(distance, Math.abs(a[column] - b[column]));
        }
        return distance;
    }

    private record MaskScore(List<Integer> columns, int gap, int aliases) {
        boolean beats(MaskScore other) {
            if (gap != other.gap) return gap > other.gap;
            if (aliases != other.aliases) return aliases < other.aliases;
            return columns.size() < other.columns.size();
        }
    }
}
