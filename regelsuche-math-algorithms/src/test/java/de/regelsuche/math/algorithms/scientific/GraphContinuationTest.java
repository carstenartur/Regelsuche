package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class GraphContinuationTest {
    @Test void nearExactOffsetAndScaleProtectTheIncumbent() {
        double[] y = {-1, 0, 1};
        assertTrue(GraphContinuation.protects(y, y));
        assertTrue(GraphContinuation.protects(y, new double[]{-1, .0001, 1}));
        assertTrue(GraphContinuation.protects(y, new double[]{-7, -6, -5}));
        assertTrue(GraphContinuation.protects(y, new double[]{2, 0, -2}));
        assertTrue(GraphContinuation.protects(new double[3], y));
        assertFalse(GraphContinuation.protects(y, new double[]{-1, .01, 1}));
        assertFalse(GraphContinuation.protects(y, new double[]{0, 0, 0}));
        assertFalse(GraphContinuation.protects(y, new double[]{-1, Double.NaN, 1}));
        assertThrows(IllegalArgumentException.class, () -> GraphContinuation.protects(y, new double[1]));
        assertThrows(IllegalArgumentException.class,
                () -> GraphContinuation.protects(new double[]{Double.NaN}, new double[1]));
    }

    @Test void smallWindowCannotLaunchAnotherGraph() {
        var search = ScientificSearch.builder().graph(GraphPlan.standard(GraphPrior.empty())).build();
        var x = new double[36][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i / 17.0;
            y[i] = Math.sin(x[i][0]);
        }
        assertEquals(0, GraphContinuation.propose(search, x, y, Optional.of(y)).nodes());
        assertTrue(GraphContinuation.propose(search, x, y, Optional.empty()).formula().isPresent());
        var small = new EquationSearchDeadline(5_999_999L, () -> 0L, null);
        assertEquals(0, GraphContinuation.propose(search, x, y, Optional.empty(), small).nodes());
        var exact = new EquationSearchDeadline(6_000_000L, () -> 0L, null);
        assertTrue(GraphContinuation.propose(search, x, y, Optional.empty(), exact).formula().isPresent());
        var ticks = new AtomicLong();
        var shrinking = new EquationSearchDeadline(10_000_000L, () -> ticks.addAndGet(1_600_000L), null);
        assertEquals(0, GraphContinuation.propose(search, x, y, Optional.of(new double[y.length]), shrinking).nodes());
        assertThrows(IllegalArgumentException.class,
                () -> GraphContinuation.propose(search, x, y, Optional.of(new double[0])));
    }

    @Test void linkedContinuationProtectsNoisyFitsAndReservesExportTime() {
        var steps = new StructurePlan(SubtermPrior.empty(), 100).withLinkedBranches(PairPrior.empty());
        var plan = GraphPlan.standard(GraphPrior.empty()).withStructure(steps);
        var search = ScientificSearch.builder().graph(plan).build();
        var x = new double[36][1];
        var y = new double[x.length];
        var prior = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i / 17.0;
            y[i] = Math.sin(x[i][0]);
            prior[i] = y[i] + (i % 2 == 0 ? .01 : -.01);
        }
        assertFalse(GraphContinuation.protects(y, prior));
        var exact = new EquationSearchDeadline(2_000_000L, () -> 0L, null);
        assertEquals(0, GraphContinuation.propose(search, x, y, Optional.of(prior), exact, true).nodes());
        assertTrue(GraphContinuation.propose(search, x, y, Optional.empty(), exact, true).formula().isPresent());
        var shortTime = new EquationSearchDeadline(1_999_999L, () -> 0L, null);
        assertEquals(0, GraphContinuation.propose(search, x, y, Optional.empty(), shortTime, true).nodes());
        assertTrue(GraphContinuation.proposeCompact(search, x, y, Optional.empty()).formula().isPresent());
        assertEquals(0, GraphContinuation.propose(search, x, y, Optional.empty(), exact).nodes());
        assertEquals(24_576, search.graph().capacity());
        assertEquals(2048, search.withGraphCapacity(2048).graph().capacity());
        assertSame(search, search.withGraphCapacity(30_000));
    }
}
