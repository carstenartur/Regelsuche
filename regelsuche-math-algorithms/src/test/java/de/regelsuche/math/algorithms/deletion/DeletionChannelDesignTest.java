package de.regelsuche.math.algorithms.deletion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DeletionChannelDesignTest {
    private static final ExactRational HALF = fraction(1, 2);
    private static final IterationLimits LIMITS = new IterationLimits(50_000_000, 500_000, 45_000);

    @Test
    void searchesAllBalancedCodebooksAgainstTheStrongestTiedBaselines() {
        var words = binaryWords(6).stream().filter(word -> word.chars().filter(c -> c == '1').count() == 3).toList();
        var result = DeletionChannelDesign.searchCodebooks(words, 4, HALF, LIMITS, () -> false);
        var optimum = result.optimum().orElseThrow();
        assertEquals(4845, optimum.codebooksChecked());
        assertEquals(fraction(159, 256), optimum.best().success());
        assertEquals(4, optimum.hamming().minimumDistance());
        assertEquals(30, optimum.hamming().distanceTies());
        assertEquals(fraction(148, 256), optimum.hamming().strongest().success());
        assertEquals(4, optimum.insertionDeletion().minimumDistance());
        assertEquals(79, optimum.insertionDeletion().distanceTies());
        assertEquals(fraction(157, 256), optimum.insertionDeletion().strongest().success());
        for (var book : List.of(optimum.best(), optimum.hamming().strongest(), optimum.insertionDeletion().strongest())) {
            assertEquals(book.success(), maskSuccess(book.words(), 1, 2));
            var replay = DeletionChannelReplay.evaluate(book.words(), HALF, LIMITS, () -> false).optimum().orElseThrow();
            assertEquals(book.success(), replay.mapSuccess());
        }
    }

    @Test
    void independentDeletionMasksIncludeEmptyTraceAndNonBinaryWords() {
        var words = List.of("aabb", "abab", "ccab", "aacc");
        var rate = fraction(2, 3);
        var search = DeletionChannelDesign.searchCodebooks(words, 2, rate, LIMITS, () -> false).optimum().orElseThrow();
        var best = ExactRational.ZERO;
        for (int i = 0; i < words.size(); i++) {
            for (int j = i + 1; j < words.size(); j++) {
                var score = maskSuccess(List.of(words.get(i), words.get(j)), 2, 3);
                if (score.compareTo(best) > 0) best = score;
            }
        }
        assertEquals(best, search.best().success());
        assertEquals(best, maskSuccess(search.best().words(), 2, 3));
        assertEquals(ExactRational.ONE, DeletionChannelDesign.searchCodebooks(words, 3, ExactRational.ZERO,
                LIMITS, () -> false).optimum().orElseThrow().best().success());
        assertEquals(fraction(1, 3), DeletionChannelDesign.searchCodebooks(words, 3, ExactRational.ONE,
                LIMITS, () -> false).optimum().orElseThrow().best().success());
    }

    @Test
    void markerDesignChangesWithSourceCatalogAndReplaysWorstPair() {
        var all = SynchronizationMarkerSearch.search(binaryWords(6), '#', HALF, LIMITS, () -> false).optimum().orElseThrow();
        assertEquals(fraction(5, 32), all.unmarked().minimumTotalVariation());
        assertEquals(all.unmarked().minimumTotalVariation(), all.byPosition().getFirst().minimumTotalVariation());
        assertEquals(all.unmarked().minimumTotalVariation(), all.byPosition().getLast().minimumTotalVariation());
        assertEquals(3, all.bestPosition());
        assertEquals(fraction(27, 128), all.byPosition().get(3).minimumTotalVariation());
        var restricted = List.of("000000", "010000", "100000", "110000");
        var result = SynchronizationMarkerSearch.search(restricted, '#', HALF, LIMITS, () -> false).optimum().orElseThrow();
        assertEquals(1, result.bestPosition());
        assertEquals(fraction(27, 64), result.byPosition().get(1).minimumTotalVariation());
        assertEquals(fraction(1, 4), result.unmarked().minimumTotalVariation());
        assertEquals(fraction(1, 4), result.byPosition().get(3).minimumTotalVariation());
        for (int i = 0; i < result.byPosition().size(); i++) {
            var separation = result.byPosition().get(i);
            assertTrue(restricted.contains(separation.first()) && restricted.contains(separation.second()));
            var expected = maskVariation(mark(separation.first(), i), mark(separation.second(), i));
            int position = i;
            var marked = restricted.stream().map(word -> mark(word, position)).toList();
            assertEquals(expected, DeletionChannelReplay.evaluate(marked, HALF, LIMITS, () -> false)
                    .optimum().orElseThrow().minimumTotalVariation());
            assertEquals(expected, separation.minimumTotalVariation());
            for (int low = 0; low < restricted.size(); low++) {
                for (int high = low + 1; high < restricted.size(); high++) {
                    assertTrue(maskVariation(mark(restricted.get(low), i), mark(restricted.get(high), i))
                            .compareTo(expected) >= 0);
                }
            }
        }
    }

    @Test
    void incompleteWorkCarriesNoOptimumAndInvalidInputsAreRejected() {
        var words = List.of("aa", "ab", "ba");
        var books = DeletionChannelDesign.searchCodebooks(words, 2, HALF, 2, LIMITS, () -> false);
        assertEquals("CANDIDATE_LIMIT", books.reason());
        assertTrue(books.optimum().isEmpty());
        var markers = SynchronizationMarkerSearch.search(words, '|', HALF, 2, LIMITS, () -> false);
        assertEquals("CANDIDATE_LIMIT", markers.reason());
        assertTrue(markers.optimum().isEmpty());
        assertEquals("COMPLETE", SynchronizationMarkerSearch.search(words, '|', HALF, 3, LIMITS, () -> false).reason());
        var limited = DeletionChannelDesign.searchCodebooks(words, 2, HALF, LIMITS.withMaximumWork(60), () -> false);
        assertEquals("WORK_LIMIT", limited.reason());
        assertTrue(limited.optimum().isEmpty());
        var termLimit = new IterationLimits(1_000_000, 18, 5_000);
        assertEquals("TERM_LIMIT", SynchronizationMarkerSearch.search(words, '|', HALF, termLimit, () -> false).reason());
        assertEquals("WORK_LIMIT", DeletionChannelReplay.evaluate(List.of("0".repeat(70), "1".repeat(70)),
                HALF, LIMITS, () -> false).reason());
        assertEquals("CANCELLED", SynchronizationMarkerSearch.search(words, '|', HALF, LIMITS, () -> true).reason());
        assertThrows(IllegalArgumentException.class, () -> SynchronizationMarkerSearch.search(words, 'a', HALF, LIMITS, () -> false));
        assertThrows(IllegalArgumentException.class, () -> DeletionChannelDesign.searchCodebooks(words, 4, HALF, LIMITS, () -> false));
        assertThrows(IllegalArgumentException.class, () -> DeletionChannelDesign.searchCodebooks(words, 2, fraction(3, 2), LIMITS, () -> false));
        assertThrows(IllegalArgumentException.class, () -> DeletionChannelDesign.searchCodebooks(List.of("a", "a"), 2, HALF, LIMITS, () -> false));
        assertThrows(IllegalArgumentException.class, () -> DeletionChannelDesign.searchCodebooks(List.of("a", "aa"), 2, HALF, LIMITS, () -> false));
    }

    private static List<String> binaryWords(int length) {
        var words = new ArrayList<String>();
        for (int i = 0; i < (1 << length); i++) {
            String binary = Integer.toBinaryString(i);
            words.add("0".repeat(length - binary.length()) + binary);
        }
        return words;
    }

    private static String mark(String word, int position) {
        return word.substring(0, position) + "#" + word.substring(position);
    }

    private static ExactRational fraction(long top, long bottom) {
        return new ExactRational(BigInteger.valueOf(top), BigInteger.valueOf(bottom));
    }

    private static ExactRational maskVariation(String left, String right) {
        var first = masks(left, 1, 2);
        var second = masks(right, 1, 2);
        var union = new HashSet<>(first.keySet());
        union.addAll(second.keySet());
        long sum = 0;
        for (String output : union) sum += Math.abs(first.getOrDefault(output, 0L) - second.getOrDefault(output, 0L));
        return fraction(sum, 2L << left.length());
    }

    private static ExactRational maskSuccess(List<String> words, int deleted, int denominator) {
        var best = new HashMap<String, Long>();
        for (String word : words) masks(word, deleted, denominator).forEach((trace, mass) -> best.merge(trace, mass, Long::max));
        long numerator = best.values().stream().mapToLong(Long::longValue).sum();
        return new ExactRational(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator)
                .pow(words.getFirst().length()).multiply(BigInteger.valueOf(words.size())));
    }

    /** Independent oracle enumerates masks, including multiple ways to obtain the same trace. */
    private static Map<String, Long> masks(String word, int deleted, int denominator) {
        var counts = new HashMap<String, Long>();
        for (int mask = 0; mask < (1 << word.length()); mask++) {
            var trace = new StringBuilder();
            long mass = 1;
            for (int bit = 0; bit < word.length(); bit++) {
                if ((mask & (1 << bit)) == 0) mass *= deleted;
                else {
                    trace.append(word.charAt(bit));
                    mass *= denominator - deleted;
                }
            }
            counts.merge(trace.toString(), mass, Long::sum);
        }
        return counts;
    }
}
