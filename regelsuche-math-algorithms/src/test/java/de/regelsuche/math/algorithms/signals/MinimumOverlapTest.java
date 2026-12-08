package de.regelsuche.math.algorithms.signals;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MinimumOverlapTest {
    @Test void exactAndFftAgreeWithSignedShiftsOnAsymmetricDensities() {
        var random = new Random(36);
        for (int n = 2; n <= 24; n++) {
            var heights = new ArrayList<BigInteger>();
            for (int i = 0; i < n; i++) heights.add(BigInteger.valueOf(8));
            for (int i = 0; i < 10 * n; i++) {
                int a = random.nextInt(n), b = random.nextInt(n);
                if (heights.get(a).signum() > 0 && heights.get(b).intValueExact() < 16) {
                    heights.set(a, heights.get(a).subtract(BigInteger.ONE));
                    heights.set(b, heights.get(b).add(BigInteger.ONE));
                }
            }
            long max = -1;
            int best = 0;
            for (int k = 1 - n; k < n; k++) {
                long sum = 0;
                for (int i = Math.max(0, -k); i < Math.min(n, n - k); i++) {
                    sum += heights.get(i).longValueExact() * (16 - heights.get(i + k).longValueExact());
                }
                if (sum > max) {
                    max = sum;
                    best = k;
                }
            }
            var expected = new ExactRational(BigInteger.valueOf(2 * max), BigInteger.valueOf(n * 256L));
            var certificate = MinimumOverlap.certify(heights, BigInteger.valueOf(16), 65536);
            assertEquals(new MinimumOverlap.Certificate(expected, best), certificate);
            double[] density = heights.stream().mapToDouble(h -> h.doubleValue() / 16).toArray();
            assertEquals(2.0 * max / (n * 256L), MinimumOverlap.estimate(density), 1e-12);
        }
    }

    @Test void reproducesHauglandsPublishedFifteenCells() {
        int[] half = {0, 9938602, 64299877, 36104582, 69536426, 59241335, 89573331, 92611694};
        var cells = new ArrayList<BigInteger>();
        Arrays.stream(half).mapToObj(BigInteger::valueOf).forEach(cells::add);
        for (int i = half.length - 2; i >= 0; i--) cells.add(cells.get(i));
        var upper = MinimumOverlap.certify(cells, BigInteger.valueOf(100_000_000), 4096).maximum();
        assertTrue(upper.compareTo(new ExactRational(BigInteger.valueOf(38153154), BigInteger.TEN.pow(8))) > 0);
        assertTrue(upper.compareTo(new ExactRational(BigInteger.valueOf(38153155), BigInteger.TEN.pow(8))) <= 0);
    }

    @Test void certifiesCompactTwentyThreeCellWitness() {
        int[] half = {0, 0, 18, 56, 75, 9, 87, 60, 63, 82, 104, 88};
        var cells = new ArrayList<BigInteger>();
        for (int i = 0; i < 23; i++) cells.add(BigInteger.valueOf(half[Math.min(i, 22 - i)]));
        var actual = MinimumOverlap.certify(cells, BigInteger.valueOf(104), 4096);
        var expected = new ExactRational(BigInteger.valueOf(1031), BigInteger.valueOf(2704));
        assertEquals(new MinimumOverlap.Certificate(expected, -8), actual);
    }

    @Test void exchangeTransfersMassWithoutMutatingSource() {
        long[] source = {0, 0, 10, 10};
        var move = OverlapExchange.propose(source, 10, -2, 2).orElseThrow();
        assertArrayEquals(new long[]{2, 0, 8, 10}, move.apply(source, 10));
        assertArrayEquals(new long[]{0, 0, 10, 10}, source);
        assertThrows(IllegalArgumentException.class, () -> move.apply(new long[]{0}, 10));
        assertTrue(OverlapExchange.propose(new long[]{5, 5}, 10, 0, 1).isEmpty());
    }

    @Test void pairTransfersKeepMassAndRespectSignedRoundingAndBandEdges() {
        long[] source = {3, 5, 6, 8, 4, 7, 9};
        assertArrayEquals(new long[] {5, 3, 5, 9, 2, 9, 9}, OverlapExchange.refinePairs(source, 10, 3, 2, -2));
        assertArrayEquals(new long[] {3, 5, 6, 8, 4, 7, 9}, source);
        long half = Long.MAX_VALUE / 2;
        assertArrayEquals(new long[] {2 * half, 0}, OverlapExchange.refinePairs(
                new long[] {half, half}, Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> OverlapExchange.refinePairs(source, 10, 3, Long.MIN_VALUE));
        assertThrows(IllegalArgumentException.class, () -> OverlapExchange.refinePairs(source, 10, 3));
        assertThrows(IllegalArgumentException.class, () -> OverlapExchange.refinePairs(new long[] {1, 1, -1}, 10, 3, 1));
    }

    @Test void rejectsMalformedWitnessesAndExhaustedBudget() {
        assertThrows(IllegalArgumentException.class, () -> MinimumOverlap.certify(List.of(BigInteger.ZERO), BigInteger.ONE, 10));
        assertThrows(IllegalArgumentException.class, () -> MinimumOverlap.certify(
                List.of(BigInteger.TWO.negate(), BigInteger.valueOf(4)), BigInteger.TWO, 1024));
        var rule = new CompactOverlapSearch.Rule(List.of(1024, 0, 192, 23));
        assertThrows(IllegalArgumentException.class, () -> rule.certify(16, 1));
        assertThrows(IllegalArgumentException.class, () -> rule.heights(3));
        assertThrows(java.util.concurrent.CancellationException.class,
                () -> CompactOverlapSearch.search(10, 4, 50, 36, () -> true));
        var outcome = CompactOverlapSearch.search(30, 4, 17, 36, () -> false);
        assertEquals(outcome, CompactOverlapSearch.search(30, 4, 17, 36, () -> false));
        assertEquals(outcome.certificate(), outcome.rule().certify(30, 4096));
    }
}
