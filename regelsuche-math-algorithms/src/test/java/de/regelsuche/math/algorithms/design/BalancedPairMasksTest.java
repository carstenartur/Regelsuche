package de.regelsuche.math.algorithms.design;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.design.BalancedPairMasks.Alias;
import de.regelsuche.math.algorithms.design.BalancedPairMasks.Classification;
import de.regelsuche.math.algorithms.design.BalancedPairMasks.DecodeStatus;
import de.regelsuche.math.algorithms.design.BalancedPairMasks.Plan;
import de.regelsuche.math.algorithms.design.BalancedPairMasks.Probe;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BalancedPairMasksTest {
    private static final IterationLimits LIMITS = new IterationLimits(10_000_000, 750_000, 20_000);

    @Test void everyFourPositionGraphMatchesTheFullPhysicalMeasurementTable() {
        var edges = List.of(new Probe(0, 1), new Probe(0, 2), new Probe(0, 3),
                new Probe(1, 2), new Probe(1, 3), new Probe(2, 3));
        for (int mask = 0; mask < 1 << edges.size(); mask++) {
            var chosen = new ArrayList<Probe>();
            for (int i = 0; i < edges.size(); i++) if ((mask & (1 << i)) != 0) chosen.add(edges.get(i));
            checkClassification(new Plan(4, chosen));
        }
    }

    @Test void optimalStarWorksForEveryBalancedWordThroughLengthTen() {
        for (int n = 2; n <= 10; n += 2) {
            var star = BalancedPairMasks.optimalStar(n, LIMITS, () -> false).value().orElseThrow();
            assertEquals(n - 2, star.probes().size());
            checkClassification(star);
            if (n >= 4) checkClassification(new Plan(n, star.probes().subList(1, star.probes().size())));
        }
    }

    @Test void recognizesTwoOddTreesAndRejectsEvenComponentsAndForgedEvidence() {
        var twoOdd = new Plan(6, List.of(new Probe(0, 2), new Probe(2, 4), new Probe(1, 3), new Probe(3, 5)));
        assertTrue(classify(twoOdd).universal());
        checkClassification(twoOdd);
        var twoEven = new Plan(6, List.of(new Probe(0, 1), new Probe(2, 3), new Probe(3, 4), new Probe(4, 5)));
        var classification = classify(twoEven);
        assertEquals(List.of(2, 4), classification.componentSizes());
        var example = classification.alias().orElseThrow();
        assertEquals(physical(example.first(), twoEven), physical(example.second(), twoEven));
        assertFalse(verify(twoEven, new Classification(List.of(3, 3), Optional.empty())));
        assertFalse(verify(twoEven, new Classification(List.of(2, 4), Optional.empty())));
        assertFalse(verify(twoEven, new Classification(List.of(2, 4),
            Optional.of(new Alias(example.first(), example.first())))));
        var readings = physical(example.first(), twoEven);
        assertEquals(DecodeStatus.NONUNIVERSAL_PLAN, BalancedPairMasks.decode(twoEven, readings, LIMITS,
            () -> false).value().orElseThrow().status());
    }

    @Test void detectsCycleContradictionsBalanceAndMalformedPowers() {
        var triangle = new Plan(4, List.of(new Probe(0, 1), new Probe(1, 2), new Probe(0, 2)));
        assertEquals(DecodeStatus.INCONSISTENT_READINGS, decode(triangle, List.of(0, 0, 0)).status());
        assertEquals(DecodeStatus.INCONSISTENT_READINGS, decode(triangle, List.of(16, 16, 16)).status());
        assertThrows(IllegalArgumentException.class, () -> decode(triangle, List.of(16, 0, 8)));
        assertThrows(IllegalArgumentException.class, () -> decode(triangle, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Plan(3, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Plan(4, List.of(new Probe(0, 4))));
        assertThrows(IllegalArgumentException.class, () -> BalancedPairMasks.read(triangle, List.of(1, 1, 1, 1),
            LIMITS, () -> false));
        var repeated = new Plan(4, List.of(new Probe(0, 1), new Probe(0, 2), new Probe(0, 1)));
        checkClassification(repeated);
    }

    @Test void recoversTenThousandLabelsAndBuildsAnAliasAfterDeletingOneMeasurement() {
        int n = 10_000;
        var star = BalancedPairMasks.optimalStar(n, LIMITS, () -> false).value().orElseThrow();
        var signal = new ArrayList<Integer>(n);
        for (int i = 0; i < n; i++) signal.add(i < n / 2 ? 1 : -1);
        var readings = BalancedPairMasks.read(star, signal, LIMITS, () -> false).value().orElseThrow();
        assertEquals(signal, decode(star, readings).word().orElseThrow());
        var shortPlan = new Plan(n, star.probes().subList(0, n - 3));
        var obstruction = classify(shortPlan);
        assertEquals(List.of(n - 2, 1, 1), obstruction.componentSizes());
        assertTrue(obstruction.alias().isPresent());
        assertTrue(verify(shortPlan, obstruction));
        var one = new IterationLimits(1, 750_000, 5_000);
        assertEquals("WORK_LIMIT", BalancedPairMasks.classify(star, one, () -> false).reason());
        assertEquals("CANCELLED", BalancedPairMasks.classify(star, LIMITS, () -> true).reason());
        assertEquals("TERM_LIMIT", BalancedPairMasks.optimalStar(100_000_000, LIMITS, () -> false).reason());
    }

    private static void checkClassification(Plan p) {
        var measurements = new HashMap<List<Integer>, List<Integer>>();
        boolean injective = true;
        for (int word = 0; word < (1 << p.length()); word++) {
            if (Integer.bitCount(word) * 2 != p.length() || (word & 1) == 0) continue;
            var signs = new ArrayList<Integer>(p.length());
            for (int i = 0; i < p.length(); i++) signs.add((word & (1 << i)) == 0 ? -1 : 1);
            var powers = physical(signs, p);
            if (measurements.put(powers, signs) != null) injective = false;
        }
        var claim = classify(p);
        assertEquals(injective, claim.universal());
        assertTrue(verify(p, claim));
        if (injective) measurements.forEach((powers, signs) -> assertEquals(signs, decode(p, powers).word().orElseThrow()));
        else {
            var a = claim.alias().orElseThrow();
            assertEquals(physical(a.first(), p), physical(a.second(), p));
            assertNotEquals(a.first(), a.second());
            assertNotEquals(a.first().stream().map(v -> -v).toList(), a.second());
        }
        if (p.probes().size() < p.length() - 2) assertFalse(injective);
    }

    /** Raw masked DC sums, independent of the equal-sign identity used by the implementation. */
    private static List<Integer> physical(List<Integer> signs, Plan p) {
        assertEquals(p.length() / 2, Collections.frequency(signs, 1));
        var powers = new ArrayList<Integer>();
        for (var probe : p.probes()) {
            int sum = 0;
            for (int i = 0; i < signs.size(); i++)
                sum += i == probe.first() || i == probe.second() ? -signs.get(i) : signs.get(i);
            powers.add(sum * sum);
        }
        return powers;
    }
    private static Classification classify(Plan p) {
        return BalancedPairMasks.classify(p, LIMITS, () -> false).value().orElseThrow();
    }
    private static boolean verify(Plan p, Classification claim) {
        return BalancedPairMasks.verify(p, claim, LIMITS, () -> false).value().orElseThrow();
    }
    private static BalancedPairMasks.Decoding decode(Plan p, List<Integer> powers) {
        return BalancedPairMasks.decode(p, powers, LIMITS, () -> false).value().orElseThrow();
    }
}
