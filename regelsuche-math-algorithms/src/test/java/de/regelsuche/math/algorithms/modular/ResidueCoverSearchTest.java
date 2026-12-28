package de.regelsuche.math.algorithms.modular;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.modular.ResidueCoverSearch.Choice;
import de.regelsuche.math.algorithms.modular.ResidueCoverSearch.Quota;
import de.regelsuche.math.algorithms.modular.ResidueCoverSearch.Request;
import de.regelsuche.math.algorithms.modular.ResidueCoverSearch.Status;
import de.regelsuche.math.algorithms.modular.ResidueCoverSearch.Verdict;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResidueCoverSearchTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000, 1_000, 10_000);
    private static final Request BACKTRACK = new Request(List.of(0L, 1L, 3L),
            List.of(new Quota(2, 1), new Quota(3, 1)));

    @Test void matchesIndependentEnumerationOfAllClassMasks() {
        for (int mask = 0; mask < 64; mask++) {
            var points = new ArrayList<Long>();
            for (int i = 0; i < 6; i++) if ((mask & (1 << i)) != 0) points.add(i - 3L);
            for (int a = 1; a <= 2; a++) for (int b = 1; b <= 3; b++) for (int c = 1; c <= 4; c++) {
                var request = new Request(points, List.of(new Quota(2, a), new Quota(3, b), new Quota(4, c)));
                assertMatches(request);
            }
            assertMatches(new Request(points, List.of(new Quota(4, 1), new Quota(2, 1))));
            assertMatches(new Request(points, List.of(new Quota(2, 1), new Quota(3, 1))));
        }
    }

    private static void assertMatches(Request request) {
        boolean possible = enumerate(request, 0, new ArrayList<>());
        var result = ResidueCoverSearch.search(request, LIMITS, () -> false);
        assertEquals(possible ? Status.FOUND : Status.IMPOSSIBLE, result.status(), request::toString);
        if (possible) {
            assertTrue(request.positions().stream().allMatch(x -> contains(result.witness(), x)));
            assertEquals(Verdict.VALID, check(request, result.witness()));
        } else {
            assertTrue(result.witness().isEmpty());
        }
    }

    private static boolean enumerate(Request request, int index, List<Choice> choices) {
        if (index == request.quotas().size())
            return request.positions().stream().allMatch(x -> contains(choices, x));
        var quota = request.quotas().get(index);
        for (int mask = 0; mask < (1 << quota.modulus()); mask++) {
            if (Integer.bitCount(mask) > quota.maximumClasses()) continue;
            var next = new ArrayList<>(choices);
            for (int r = 0; r < quota.modulus(); r++)
                if ((mask & (1 << r)) != 0) next.add(new Choice(quota.modulus(), r));
            if (enumerate(request, index + 1, next)) return true;
        }
        return false;
    }

    // Only the small enumeration uses subtraction, with inputs between -3 and 3.
    private static boolean contains(List<Choice> choices, long x) {
        return choices.stream().anyMatch(c -> (x - c.residue()) % c.modulus() == 0);
    }

    @Test void restoresCoveredPositionsBeforeTryingAnotherModulus() {
        var result = ResidueCoverSearch.search(BACKTRACK, LIMITS, () -> false);
        assertEquals(Status.FOUND, result.status());
        assertEquals(List.of(new Choice(3, 0), new Choice(2, 1)), result.witness());
        assertThrows(UnsupportedOperationException.class, () -> result.witness().clear());
    }

    @Test void treatsEmptyAndSparseDomainsWithoutAllocatingByModulus() {
        assertMatches(new Request(List.of(), List.of()));
        assertMatches(new Request(List.of(1L), List.of()));
        assertMatches(new Request(List.of(-1L, 0L, 2L), List.of(new Quota(1, 1))));
        var extremes = new Request(List.of(Long.MIN_VALUE, -1L, Long.MAX_VALUE), List.of(new Quota(4, 2)));
        assertEquals(List.of(new Choice(4, 0), new Choice(4, 3)),
                ResidueCoverSearch.search(extremes, LIMITS, () -> false).witness());
        var sparse = new Request(List.of(0L, -(long) Integer.MAX_VALUE), List.of(new Quota(Integer.MAX_VALUE, 1)));
        assertEquals(Status.FOUND, ResidueCoverSearch.search(sparse, LIMITS, () -> false).status());
    }

    @Test void rejectsMissingExtraDuplicateAndNoncanonicalChoices() {
        var request = new Request(List.of(1L), List.of(new Quota(3, 1)));
        var ok = new Choice(3, 1);
        assertEquals(Verdict.INVALID, check(request, List.of()));
        assertEquals(Verdict.INVALID, check(request, List.of(new Choice(3, 0))));
        assertEquals(Verdict.INVALID, check(request, List.of(ok, new Choice(3, 2))));
        assertEquals(Verdict.INVALID, check(request, List.of(ok, new Choice(7, 1))));
        assertEquals(Verdict.INVALID, check(request, List.of(new Choice(3, -2))));
        assertEquals(Verdict.INVALID, check(request, List.of(new Choice(3, 4))));
        var two = new Request(List.of(1L), List.of(new Quota(3, 2)));
        assertEquals(Verdict.INVALID, check(two, List.of(ok, ok)));
        assertEquals(Verdict.VALID, check(two, List.of(ok)));
    }

    private static Verdict check(Request request, List<Choice> witness) {
        return ResidueCoverSearch.verify(request, witness, LIMITS, () -> false).verdict();
    }

    @Test void neverClaimsImpossibilityOnInterruptionOrPartialVerification() {
        var full = ResidueCoverSearch.search(BACKTRACK, LIMITS, () -> false);
        var shortBudget = LIMITS.withMaximumWork(full.work() - 1);
        var small = new IterationLimits(100_000, 2, 10_000);
        for (var attempted : List.of(
                ResidueCoverSearch.search(BACKTRACK, shortBudget, () -> false),
                ResidueCoverSearch.search(BACKTRACK, small, () -> false),
                ResidueCoverSearch.search(BACKTRACK, LIMITS, () -> true))) {
            assertEquals(Status.UNAVAILABLE, attempted.status());
            assertTrue(attempted.witness().isEmpty());
        }
        assertEquals(Verdict.UNAVAILABLE,
                ResidueCoverSearch.verify(BACKTRACK, full.witness(), LIMITS, () -> true).verdict());
        assertEquals(Verdict.UNAVAILABLE, ResidueCoverSearch.verify(
                BACKTRACK, full.witness(), LIMITS.withMaximumWork(1), () -> false).verdict());
    }

    @Test void repairRespectsLockedClassesAndAbstainsOnFailure() {
        var seed = List.of(new Choice(2, 1), new Choice(3, 2));
        var lock = java.util.Set.of(2);
        var ok = ResidueCoverSearch.repair(BACKTRACK, seed, lock, 42, 1, LIMITS, () -> false);
        assertEquals(Status.FOUND, ok.status());
        assertEquals(List.of(new Choice(2, 1), new Choice(3, 0)), ok.witness());
        assertEquals(Verdict.VALID, check(BACKTRACK, ok.witness()));
        assertEquals(Status.UNAVAILABLE,
                ResidueCoverSearch.repair(BACKTRACK, seed, lock, 42, 0, LIMITS, () -> false).status());
        assertEquals(Status.UNAVAILABLE,
                ResidueCoverSearch.repair(BACKTRACK, seed, lock, 42, 1, LIMITS, () -> true).status());
        assertThrows(IllegalArgumentException.class, () ->
                ResidueCoverSearch.repair(BACKTRACK, seed, java.util.Set.of(7), 42, 1, LIMITS, () -> false));
    }

    @Test void validatesInputsAndCopiesThePositionList() {
        assertThrows(IllegalArgumentException.class, () -> new Quota(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Quota(3, 0));
        assertThrows(IllegalArgumentException.class, () -> new Quota(3, 4));
        assertThrows(IllegalArgumentException.class, () -> new Request(List.of(0L, 0L), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new Request(List.of(1L), List.of(new Quota(4, 1), new Quota(4, 2))));
        var points = new ArrayList<>(List.of(1L));
        var request = new Request(points, List.of());
        points.clear();
        assertEquals(List.of(1L), request.positions());
    }
}
