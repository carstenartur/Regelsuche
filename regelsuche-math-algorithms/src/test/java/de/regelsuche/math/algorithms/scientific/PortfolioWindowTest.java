package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PortfolioWindowTest {
    private static final PortfolioWindow PLAN = new PortfolioWindow(
            CompositionPlan.standard(CompositionPrior.empty()).withSimpleStart());
    private static final long LIMIT = 32_000_000L;

    private static double[][] samples() {
        return IntStream.range(0, 60).mapToObj(i ->
                new double[]{0.4 + (i % 11) * 0.13, 0.8 + (i % 17) * 0.17}).toArray(double[][]::new);
    }

    private static double[] targets(double[][] x) {
        return Arrays.stream(x).mapToDouble(row -> {
            double u = row[0] + row[1];
            return Math.log(u) * Math.sin(row[0] * u);
        }).toArray();
    }

    private static PortfolioWindow.Result search(double[][] x, double[] y, double[] incumbent) {
        var clock = new AtomicLong();
        return PLAN.allocate(x, y, incumbent, "0.0", List.of(), LIMIT, clock::incrementAndGet);
    }

    @Test void boundedReservationOnlyAppliesToEnabledPlans() {
        assertThrows(IllegalArgumentException.class, () -> PLAN.reservationNanos(-1));
        assertEquals(0, PLAN.reservationNanos(7_999_999));
        assertEquals(2_000_000, PLAN.reservationNanos(8_000_000));
        assertEquals(8_000_000, PLAN.reservationNanos(200_000_000));
        assertEquals(0, new PortfolioWindow(CompositionPlan.disabled()).reservationNanos(LIMIT));
    }

    @Test void keepsOriginalSequenceWindowForRepeatedOrSparseInputs() {
        var x = IntStream.range(0, 20).mapToObj(i -> new double[]{0.5 * i}).toArray(double[][]::new);
        assertTrue(PortfolioWindow.canReallocate(x, LIMIT));
        assertFalse(PortfolioWindow.canReallocate(x, LIMIT - 1));
        assertFalse(PortfolioWindow.canReallocate(Arrays.copyOf(x, 15), LIMIT));
        x[19][0] = -0.0;
        assertFalse(PortfolioWindow.canReallocate(x, LIMIT));
        var repeat = IntStream.range(0, 60).mapToObj(i -> new double[]{i % 8}).toArray(double[][]::new);
        assertFalse(PortfolioWindow.canReallocate(repeat, LIMIT));
        assertTrue(PortfolioWindow.canReallocate(samples(), 8_000_000));
        assertFalse(PortfolioWindow.canReallocate(samples(), 7_999_999));
        assertThrows(IllegalArgumentException.class, () -> PortfolioWindow.canReallocate(samples(), -1));
    }

    @Test void confirmsSharedTermBeforeReconstruction() {
        var x = samples();
        var y = targets(x);
        var r = search(x, y, new double[y.length]);
        assertEquals(PortfolioWindow.Path.COMPOSITION, r.path());
        assertTrue(r.compositionNanos() < r.reservedNanos());
        assertTrue(r.elapsedNanos() < LIMIT);
        assertFalse(r.expired());
        assertTrue(CompositionSearch.matches(r.proposal().orElseThrow(), x, y, 1e-11));
    }

    @Test void confirmsSimpleUnivariateBeforeIsland() {
        double[][] x = IntStream.range(0, 20).mapToObj(i -> new double[]{0.1 + i * 0.13}).toArray(double[][]::new);
        assertTrue(BudgetedReconstruction.retainIslands(x));
        var y = Arrays.stream(x).mapToDouble(t -> Math.sin(t[0]) + t[0]).toArray();
        var r = search(x, y, new double[y.length]);
        assertEquals(PortfolioWindow.Path.COMPOSITION, r.path());
        assertTrue(CompositionSearch.matches(r.proposal().orElseThrow(), x, y, 1e-11));
    }

    @Test void disagreementOnEitherValidationFoldBlocksComposition() {
        var x = samples();
        var split = ValidationDesign.split(x);
        for (int fold : new int[]{1, 2}) {
            var y = targets(x);
            y[split[fold][0]] += 1;
            var r = search(x, y, new double[y.length]);
            assertNotEquals(PortfolioWindow.Path.COMPOSITION, r.path());
        }
    }

    @Test void exactIncumbentSkipsCompositionAndDoesNotMutateData() {
        var x = samples();
        var y = new double[x.length];
        int before = Arrays.deepHashCode(x);
        var r = search(x, y, y.clone());
        assertNotEquals(PortfolioWindow.Path.COMPOSITION, r.path());
        assertEquals(before, Arrays.deepHashCode(x));
        assertArrayEquals(new double[x.length], y);
    }

    @Test void lateProposalCannotReplaceIncumbent() {
        var x = samples();
        var y = targets(x);
        var clock = new AtomicLong();
        var r = PLAN.allocate(x, y, new double[x.length], "0", List.of(), LIMIT,
                () -> clock.getAndAdd(10_000_000L));
        assertTrue(r.expired());
        assertEquals(PortfolioWindow.Path.KEEP, r.path());
        assertTrue(r.proposal().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new PortfolioWindow.Result(
                Optional.of(ScientificFormula.literal(1)), PortfolioWindow.Path.COMPOSITION, 1, 1, 2, true));
    }

    @Test void rejectsMismatchedIncumbent() {
        var x = samples();
        assertThrows(IllegalArgumentException.class, () -> search(x, targets(x), new double[1]));
    }
}
