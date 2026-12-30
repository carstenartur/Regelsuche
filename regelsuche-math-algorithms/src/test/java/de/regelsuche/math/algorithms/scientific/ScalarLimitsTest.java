package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class ScalarLimitsTest {
    private static final class Probe implements BackwardChain.Builder {
        private final ExpressionGraph graph = new ExpressionGraph(128, EquationCandidateBudget.standard(),
                FormulaLanguage.unrestricted());
        private final double[] check;
        private int left;
        private int misses;
        private boolean found;
        private CyclicBarrier barrier;

        Probe(int budget, double... check) {
            left = budget;
            this.check = check;
        }

        void run(double start) {
            double[] values = {start, .75, 1, 1.25};
            for (int i = 0; i < check.length; i++) graph.leaf(i, 0, values);
            for (int n : new int[]{1, 0, 2, -1}) {
                double[] literal = new double[values.length];
                Arrays.fill(literal, n);
                graph.leaf(-1, n, literal);
            }
            for (int i = 0; i < check.length; i++) graph.intern(MULTIPLY, i, i);
            double[] target = Arrays.stream(values).map(x -> x * x + 2 * x).toArray();
            ScalarJoin.search(graph, target, new Op[]{ADD}, new Op[0], check.length, this, null);
        }

        @Override public boolean spend(int work) {
            if (barrier != null && work == 256) {
                try {
                    barrier.await(5, TimeUnit.SECONDS);
                } catch (Exception e) {
                    throw new AssertionError(e);
                }
                barrier = null;
            }
            if (found || work > left) return false;
            left -= work;
            return true;
        }

        @Override public int extend(Op op, int a, int b) {
            assertEquals(ADD, op);
            int id = graph.intern(op, a, b);
            if (graph.get(id).size == 7) {
                double x = check[check.length - 1];
                found = graph.formula(id).applyAsDouble(check) == x * x + 2 * x;
                if (!found) misses++;
            }
            return id;
        }
    }

    @Test void collidingColumnsCanDisagreeOnTheRemainingFittingRows() {
        var probe = new Probe(1_000, 2, 3);
        probe.run(.5);
        assertTrue(probe.misses > 0);
        assertTrue(probe.found);
    }

    @Test void aPartialBlockCanPayExactlyForOneCandidate() {
        // 4 rows + 6 graph nodes, one offer, one collision, replay and two extensions.
        int exact = 4 + 6 + 7 + 1 + 4 * (7 + 2);
        for (int n : new int[]{exact - 1, exact}) {
            var probe = new Probe(n, 2);
            probe.run(.5);
            assertEquals(n == exact, probe.found);
            assertTrue(probe.left >= 0);
        }
    }

    @Test void parallelCallsCanOutnumberTheCachedTables() throws Exception {
        var barrier = new CyclicBarrier(6);
        try (var pool = Executors.newFixedThreadPool(6)) {
            var results = new ArrayList<Future<Boolean>>();
            for (int i = 0; i < 6; i++) {
                double start = .5 + i / 64.0;
                results.add(pool.submit(() -> {
                    var probe = new Probe(1_000, 2, 3);
                    probe.barrier = barrier;
                    probe.run(start);
                    return probe.misses > 0 && probe.found;
                }));
            }
            for (var result : results) assertTrue(result.get());
        }
    }
}
