package de.regelsuche.math.algorithms.deletion;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class CoupledMarkerDesignTest {
    private static final IterationLimits LIMITS = new IterationLimits(3_000_000_000L, 1_000_000, 120_000);
    private static final ExactRational HALF = ExactRational.parse("1/2");

    @Test void reproducesBalancedFourEventExperiment() {
        var words = IntStream.range(0,64).filter(i -> Integer.bitCount(i) == 3)
            .mapToObj(i -> Integer.toBinaryString(64 | i).substring(1)).toList();
        var result = CoupledMarkerDesign.search(words, 4, HALF, HALF, 116280, LIMITS, () -> false);
        var comparison = result.optimum().orElseThrow();
        assertEquals(4845, comparison.codebooks());
        assertEquals(116280, comparison.pairings());
        assertEquals(ExactRational.parse("13528/16384"), comparison.best().success());
        assertEquals(ExactRational.parse("13249/16384"), comparison.identical().success());
        assertEquals(comparison.best().success(), explicitMaskSuccess(comparison.best().events(), HALF, HALF));
        assertEquals("CANDIDATE_LIMIT", CoupledMarkerDesign.search(words, 4, HALF, HALF, 116279, LIMITS, () -> false).reason());
    }

    @Test void everyCandidateMatchesIndependentMaskOracleIncludingWideArithmeticAndChannelEndpoints() {
        var words = List.of("00", "01", "10");
        for (var loss : List.of(ExactRational.ZERO, ExactRational.ONE, ExactRational.parse("1/3"),
                ExactRational.parse("1/10000000000000000003"))) {
            var best = ExactRational.ZERO;
            var identical = ExactRational.ZERO;
            for (int i = 0; i < words.size(); i++) for (int j = i+1; j < words.size(); j++) {
                String a = words.get(i), b = words.get(j);
                var same = explicitMaskSuccess(List.of(pair(a,a), pair(b,b)), loss, HALF);
                var swapped = explicitMaskSuccess(List.of(pair(a,b), pair(b,a)), loss, HALF);
                if (same.compareTo(identical) > 0) identical = same;
                if (same.compareTo(best) > 0) best = same;
                if (swapped.compareTo(best) > 0) best = swapped;
            }
            var found = CoupledMarkerDesign.search(words, 2, loss, HALF, 6, LIMITS, () -> false).optimum().orElseThrow();
            assertEquals(identical, found.identical().success());
            assertEquals(best, found.best().success());
        }
    }

    private static CoupledMarkerDesign.Assignment pair(String a, String b) { return new CoupledMarkerDesign.Assignment(a, b); }

    private static Map<String, ExactRational> masks(String word, ExactRational p) {
        var result = new HashMap<String, ExactRational>();
        for (int mask = 0; mask < (1 << word.length()); mask++) {
            var trace = new StringBuilder();
            var mass = ExactRational.ONE;
            for (int i=0; i<word.length(); i++) {
                boolean keep = (mask & (1 << i)) != 0;
                if (keep) trace.append(word.charAt(i));
                mass = mass.multiply(keep ? ExactRational.ONE.subtract(p) : p);
            }
            result.merge(trace.toString(), mass, ExactRational::add);
        }
        return result;
    }

    private static ExactRational explicitMaskSuccess(List<CoupledMarkerDesign.Assignment> plan, ExactRational pa, ExactRational pb) {
        var maxima = new HashMap<List<String>,ExactRational>();
        for (var event : plan) {
            var right = masks(event.light(), pb);
            for (var x : masks(event.audio(), pa).entrySet()) for (var y : right.entrySet())
                maxima.merge(List.of(x.getKey(), y.getKey()), x.getValue().multiply(y.getValue()),
                    (a,b) -> a.compareTo(b) >= 0 ? a : b);
        }
        return maxima.values().stream().reduce(ExactRational.ZERO, ExactRational::add).divide(ExactRational.integer(plan.size()));
    }

    @Test void posteriorCountsEmbeddingsTiesEmptyAndImpossibleTraces() {
        var events = List.of(pair("00","10"), pair("01","01"));
        var one = CoupledMarkerDesign.decode(events, "0", "", HALF, HALF, LIMITS, () -> false).optimum().orElseThrow();
        assertEquals(List.of(0), one.mostLikely());
        assertEquals(ExactRational.parse("2/3"), one.posteriorPerWinner().orElseThrow());
        var empty = CoupledMarkerDesign.decode(events, "", "", HALF, HALF, LIMITS, () -> false).optimum().orElseThrow();
        assertEquals(List.of(0,1), empty.mostLikely());
        assertEquals(HALF, empty.posteriorPerWinner().orElseThrow());
        var none = CoupledMarkerDesign.decode(events, "110", "", HALF, HALF, LIMITS, () -> false).optimum().orElseThrow();
        assertTrue(none.mostLikely().isEmpty());
        assertTrue(none.posteriorPerWinner().isEmpty());
        assertTrue(CoupledMarkerDesign.decode(events, "", "", HALF, HALF, LIMITS, () -> true).optimum().isEmpty());
    }
}
