package de.regelsuche.math.algorithms.design;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class PowerSearchTest {
    @Test void budgetAndObservedMaximumOnIrregularGrid() {
        for (PowerSearch.Method method : PowerSearch.Method.values()) {
            double[] grid = {0, .001, .01, .02, .04, 1, 2, 2.01, 3, 5, 6, 8, 10};
            var search = new PowerSearch(grid, grid.length, method);
            var seen = new HashSet<Integer>();
            for (int j = 0; j < grid.length; j++) {
                int k = search.next();
                assertEquals(k, search.next());
                assertTrue(seen.add(k));
                search.observe(10 - grid[k]);
            }
            assertEquals(9, search.bestIndex());
            assertEquals(-1, search.next());
            assertThrows(IllegalStateException.class, () -> search.observe(1));
        }
    }

    @Test void rejectInvalidInputsAndUnsolicitedObservations() {
        var mode = PowerSearch.Method.ADAPTIVE;
        assertThrows(IllegalArgumentException.class, () -> new PowerSearch(new double[]{1,1},2,mode));
        assertThrows(IllegalArgumentException.class, () -> new PowerSearch(new double[]{0,1},3,mode));
        var s = new PowerSearch(new double[]{0,1},2,mode);
        assertThrows(IllegalStateException.class, s::bestIndex);
        assertThrows(IllegalStateException.class, () -> s.observe(1));
        s.next();
        assertThrows(IllegalArgumentException.class, () -> s.observe(Double.NaN));
    }
}
