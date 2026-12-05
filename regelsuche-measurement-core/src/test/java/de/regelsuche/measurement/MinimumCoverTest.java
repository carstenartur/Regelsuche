package de.regelsuche.measurement;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MinimumCoverTest {
    private static BitSet bits(long mask) { return BitSet.valueOf(new long[]{mask}); }

    @Test void budgetReturnsSufficientIncumbentWithoutClaimingAnOptimum() {
        var sets = List.of(bits(15), bits(19), bits(44));
        var limited = MinimumCover.solve(bits(63), sets, 1, true, ignored -> {});
        assertEquals(MinimumCover.Status.SEARCH_LIMIT, limited.status());
        assertEquals(List.of(0, 1, 2), limited.greedy());
        assertEquals(limited.greedy(), limited.selected());
        assertTrue(limited.optimalCount().isEmpty());
        var exact = MinimumCover.solve(bits(63), sets, 100, true, ignored -> {});
        assertEquals(List.of(1, 2), exact.selected());
        assertEquals(1, exact.optimalCount().orElseThrow());
    }

    @Test void countsLabeledChoicesAndIgnoresExtraneousBits() {
        var sets = List.of(bits(5), bits(6), bits(5), bits(6));
        var result = MinimumCover.solve(bits(3), sets, 100, true, ignored -> {});
        assertEquals(List.of(0, 1), result.selected());
        assertEquals(4, result.optimalCount().orElseThrow());
        var empty = MinimumCover.solve(bits(0), List.of(), 1, true, ignored -> {});
        assertEquals(MinimumCover.Status.MINIMUM, empty.status());
        assertEquals(1, empty.optimalCount().orElseThrow());
        var uncovered = MinimumCover.solve(bits(0x10), sets, 100, false, ignored -> {});
        assertEquals(MinimumCover.Status.UNCOVERED, uncovered.status());
        assertTrue(uncovered.selected().isEmpty());
        assertEquals(bits(5), sets.getFirst());
        assertThrows(IllegalStateException.class,
            () -> MinimumCover.solve(bits(3), sets, 1, true, ignored -> {throw new IllegalStateException();}));
    }

    @Test void comparesWithIndependentEnumerationForAllTieCountsAndCoverage() {
        var random = new Random(1005237);
        for (int trial = 0; trial < 180; trial++) {
            int n = 1 + random.nextInt(9);
            int required = random.nextInt(64);
            int[] integerSets = new int[n];
            var sets = new ArrayList<BitSet>();
            for (int i = 0; i < n; i++) {
                integerSets[i] = random.nextInt(128);
                sets.add(bits(integerSets[i]));
            }
            int size = n + 1, count = 0;
            List<Integer> expected = List.of();
            for (int subset = 0; subset < (1 << n); subset++) {
                int union = 0;
                var indices = new ArrayList<Integer>();
                for (int i = 0; i < n; i++) if ((subset & (1 << i)) != 0) {
                    union |= integerSets[i];
                    indices.add(i);
                }
                if ((required & ~union) != 0 || indices.size() > size) continue;
                if (indices.size() < size) {
                    count = 0;
                    size = indices.size();
                    expected = indices;
                }
                if (compare(indices, expected) < 0) expected = indices;
                count++;
            }
            var actual = MinimumCover.solve(bits(required), sets, 100_000, true, ignored -> {});
            if (count == 0) {
                assertEquals(MinimumCover.Status.UNCOVERED, actual.status());
                continue;
            }
            assertEquals(MinimumCover.Status.MINIMUM, actual.status());
            assertEquals(expected, actual.selected());
            assertEquals(count, actual.optimalCount().orElseThrow());
            var single = MinimumCover.solve(bits(required), sets, 100_000, false, ignored -> {});
            assertEquals(size, single.selected().size());
            assertTrue(single.optimalCount().isEmpty());
        }
    }

    private static int compare(List<Integer> a, List<Integer> b) {
        for (int i = 0; i < a.size(); i++) {
            int c = Integer.compare(a.get(i), b.get(i));
            if (c != 0) return c;
        }
        return 0;
    }
}
