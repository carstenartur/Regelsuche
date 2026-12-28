package de.regelsuche.math.algorithms.modular;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.modular.PeriodicSelection.Request;
import de.regelsuche.math.algorithms.modular.PeriodicSelection.Separation;
import de.regelsuche.math.algorithms.modular.PeriodicSelection.Status;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class PeriodicSelectionTest {
    private static final IterationLimits LIMIT = new IterationLimits(2_000_000, 10_000, 10_000);

    @Test
    void agreesWithIndependentSubsetEnumeration() {
        for (int d = 0; d <= 9; d++) for (int k = 1; k <= 6; k++)
            for (boolean anchor : List.of(true, false))
                for (List<Integer> periods : List.of(List.<Integer>of(), List.of(1),
                        List.of(2, 3), List.of(3, 4, 3), List.of(4, 6, 9)))
                    for (int gap : List.of(0, 4, 7)) {
                        var request = new Request(k, d, anchor, periods, List.of(new Separation(2, gap)));
                        var result = PeriodicSelection.search(request, LIMIT, () -> false);
                        boolean expected = bruteForce(request);
                        assertEquals(expected ? Status.FOUND : Status.IMPOSSIBLE, result.status(), request::toString);
                        if (expected) assertTrue(PeriodicSelection.verify(request, result.positions(), LIMIT, () -> false));
                        else assertTrue(result.positions().isEmpty());
                    }
    }

    private static boolean bruteForce(Request q) {
        outer: for (int bits = 1; bits < (1 << (q.maximum()+1)); bits++) {
            if (Integer.bitCount(bits) != q.count() || (q.anchorZero() && (bits&1) == 0)) continue;
            var a = new ArrayList<Integer>();
            for (int x = 0; x <= q.maximum(); x++) if ((bits & (1<<x)) != 0) a.add(x);
            for (int p : q.periods()) {
                var used = new HashSet<Integer>();
                for (int x : a) used.add(x % p);
                if (used.size() == p) continue outer;
            }
            for (int i = 0; i < a.size(); i++)
                for (int j = i+1; j < a.size(); j++)
                    for (var s : q.separations())
                        if (j-i == s.lag() && a.get(j) - a.get(i) < s.distance()) continue outer;
            return true;
        }
        return false;
    }

    @Test
    void overlappingBansAndIndependentVerification() {
        var q = new Request(4, 9, true, List.of(2,3), List.of(new Separation(2,6)));
        var result = PeriodicSelection.search(q, LIMIT, () -> false);
        assertEquals(Status.FOUND, result.status());
        assertTrue(PeriodicSelection.verify(q, List.of(0,2,6,8), LIMIT, () -> false));
        assertFalse(PeriodicSelection.verify(q, List.of(0,2,4,8), LIMIT, () -> false));
        assertFalse(PeriodicSelection.verify(q, List.of(0,2,6,9), LIMIT, () -> false));
        assertFalse(PeriodicSelection.verify(q, result.positions(), LIMIT, () -> true));
        assertThrows(UnsupportedOperationException.class, () -> result.positions().add(0));
    }

    @Test
    void budgetsOverflowAndInput() {
        var q = new Request(4, 9, true, List.of(2,3), List.of());
        assertEquals(Status.UNAVAILABLE, PeriodicSelection.search(q, LIMIT, () -> true).status());
        assertEquals(Status.UNAVAILABLE, PeriodicSelection.search(q, LIMIT.withMaximumWork(2), () -> false).status());
        var huge = new Request(1, Integer.MAX_VALUE, false, List.of(), List.of());
        assertEquals(Status.UNAVAILABLE, PeriodicSelection.search(huge, LIMIT, () -> false).status());
        var far = new Request(3, 8, true, List.of(), List.of(new Separation(1,Integer.MAX_VALUE)));
        assertEquals(Status.IMPOSSIBLE, PeriodicSelection.search(far, LIMIT, () -> false).status());
        assertThrows(IllegalArgumentException.class, () -> new Separation(0,1));
        assertThrows(IllegalArgumentException.class, () -> new Request(1,1,true,List.of(0),List.of()));
    }
}
