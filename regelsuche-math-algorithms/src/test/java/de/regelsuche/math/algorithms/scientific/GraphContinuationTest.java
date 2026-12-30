package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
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

    @Test void preciseGuardUsesTheCenteredNormAndChecksChangesOfUnits() {
        double[] y = {-1, 0, 1};
        assertTrue(GraphContinuation.protectsPrecise(y, new double[]{-1, 1.3e-10, 1}, 4));
        assertFalse(GraphContinuation.protectsPrecise(y, new double[]{-1, 1.5e-10, 1}, 4));
        assertTrue(GraphContinuation.protectsPrecise(y, new double[]{-1, .05, 1}, 3));
        assertFalse(GraphContinuation.protectsPrecise(y, new double[]{-1, .08, 1}, 3));
        assertTrue(GraphContinuation.protectsPrecise(y, new double[]{9, 10, 11}, 5));
        assertTrue(GraphContinuation.protectsPrecise(y, new double[]{2, 0, -2}, 5));
        double[] shifted = {9, 10 + 1e-8, 11};
        assertTrue(GraphContinuation.protects(y, shifted, .05));
        assertFalse(GraphContinuation.protectsPrecise(y, shifted, 3));
        assertTrue(GraphContinuation.protectsPrecise(y, new double[]{2, 1e-11, -2}, 5));
        assertFalse(GraphContinuation.protectsPrecise(y, new double[]{2, 1e-10, -2}, 5));
        assertFalse(GraphContinuation.protectsPrecise(y, new double[]{2, Double.NaN, -2}, 5));
    }

    @Test void preciseContinuationChallengesOnlyTheMoreComplexApproximation() {
        var search = ScientificSearch.builder().graph(GraphPlan.standard(GraphPrior.empty())).build();
        var x = new double[36][1];
        var y = new double[x.length];
        var model = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i / 17.0;
            y[i] = Math.sin(x[i][0]);
            model[i] = y[i] + (i % 2 == 0 ? 1e-8 : -1e-8);
        }
        var previous = Optional.of(model);
        assertEquals(0, GraphContinuation.proposeCompact(search, x, y, previous, 4).nodes());
        assertEquals(0, GraphContinuation.proposePrecise(search, x, y, previous, 3).nodes());
        assertTrue(GraphContinuation.proposePrecise(search, x, y, previous, 4).formula().isPresent());
        assertEquals(0, GraphContinuation.proposePrecise(search, x, y, Optional.of(y), 4).nodes());
        assertThrows(IllegalArgumentException.class, () ->
                GraphContinuation.proposePrecise(search, x, y, Optional.empty(), -1));
    }

    @Test void coefficientCheckCanRunBeforeComputingPredictions() {
        assertThrows(IllegalArgumentException.class, () -> GraphContinuation.warrantsPrecisionCheck(-1));
        assertFalse(GraphContinuation.warrantsPrecisionCheck(3));
        assertTrue(GraphContinuation.warrantsPrecisionCheck(4));
        assertTrue(GraphContinuation.warrantsPrecisionCheck(5));
    }

    @Test void conservativePrecisionWindowStartsAtTenMilliseconds() {
        assertFalse(GraphContinuation.warrantsPrecisionCheck(Duration.ofNanos(9_999_999), 4));
        assertTrue(GraphContinuation.warrantsPrecisionCheck(Duration.ofMillis(10), 4));
        assertFalse(GraphContinuation.warrantsPrecisionCheck(Duration.ofMillis(20), 3));
        assertThrows(IllegalArgumentException.class, () ->
                GraphContinuation.warrantsPrecisionCheck(Duration.ofNanos(-1), 4));
        assertThrows(IllegalArgumentException.class, () ->
                GraphContinuation.warrantsPrecisionCheck(Duration.ZERO, -1));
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
