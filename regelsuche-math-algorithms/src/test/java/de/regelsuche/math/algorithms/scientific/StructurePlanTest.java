package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class StructurePlanTest {
    private static final SubtermPrior MODEL = SubtermPrior.train(2000, 76);
    private static final double[][] X = rows();

    private static double[][] rows() {
        var random = new SplittableRandom(289);
        double[][] x = new double[64][2];
        for (double[] row : x) {
            row[0] = random.nextDouble(.2, 1.4);
            row[1] = random.nextDouble(.1, 2.2);
        }
        return x;
    }

    private static double[] shared() {
        return Arrays.stream(X).mapToDouble(r -> Math.cos(r[0]) * Math.exp(r[0]) + r[1]).toArray();
    }

    private static ScientificSearch.Builder search(int percent) {
        return ScientificSearch.builder().capabilities(Set.of())
                .graph(GraphPlan.standard(GraphPrior.train(100, 91))
                        .withStructure(new StructurePlan(MODEL, percent)).withNeutralStart());
    }

    @Test void pairedSubgraphsAreMaterializedAndTraceable() {
        var data = Arrays.stream(X).mapToDouble(r -> {
            double u = Math.sin(r[0]), v = Math.cos(r[1]);
            return (u + Math.exp(v)) * (u - v * r[1]);
        }).toArray();
        var trace = new StructureTrace();
        var config = search(100).allowedOperators(FormulaOperator.SIN, FormulaOperator.COS, FormulaOperator.EXP,
                FormulaOperator.MULTIPLY, FormulaOperator.ADD, FormulaOperator.SUBTRACT).build();
        var result = GraphSearch.propose(config, X, data, EquationSearchDeadline.unlimited(), trace);
        assertTrue(trace.pairs > 0);
        assertTrue(trace.reduced > 0);
        assertTrue(result.sharedNodes() >= 2);
        assertTrue(result.formula().isPresent());
        assertTrue(CompositionSearch.matches(result.formula().orElseThrow(), X, data, 1e-12));
        assertEquals(1, result.passes());
        assertEquals(result.nodes(), trace.graph.size());
        assertTrue((trace.flags[trace.selected] & StructureTrace.FINALIST) != 0);
        assertEquals(result.formula().get().expression(), config.graphProposal(X, data).formula().orElseThrow().expression());
    }

    @Test void confirmationCannotTriggerRefitting() {
        var config = search(40).build();
        double[] y = shared();
        var result = config.graphProposal(X, y);
        assertTrue(result.formula().isPresent());
        assertEquals(1, result.passes());
        for (int j : new int[]{1, 2}) {
            double[] corrupted = y.clone();
            corrupted[ValidationDesign.split(X)[j][0]] += 2;
            var checked = config.graphProposal(X, corrupted);
            assertTrue(checked.formula().isEmpty());
            assertEquals(1, checked.passes());
            assertEquals(result.nodes(), checked.nodes());
        }
    }

    @Test void respectsGrammarAndPassesUnusedWorkOn() {
        var config = search(40).allowedOperators(FormulaOperator.ADD)
                .workBudget(new EquationCandidateWorkBudget(EquationCandidateBudget.standard(), 80000)).build();
        var result = config.graphProposal(X, shared());
        assertTrue(result.formula().isEmpty());
        assertEquals(3, result.passes());
        assertTrue(result.generationWork() <= 80000);
        assertTrue(search(40).cpuBudget(Duration.ZERO).build().graphProposal(X, shared()).expired());
        assertThrows(IllegalArgumentException.class, () -> new StructurePlan(MODEL, 101));
        assertThrows(IllegalArgumentException.class, () -> new StructurePlan(MODEL, -1));
        assertThrows(NullPointerException.class, () -> new StructurePlan(null, 50));
    }

    @Test void earlyDiscoveryUsesCommonValidationOnce() {
        var result = search(40).build().discover(X, shared());
        assertEquals("graph", result.run().result().best().orElseThrow().model().family());
        assertEquals(1, result.costs().stream().filter(c -> c.procedure().equals("GRAPH")).mapToLong(c -> c.calls()).sum());
    }

    @Test void threePassesCannotRestartAnExpiredClock() {
        var clock = new java.util.concurrent.atomic.AtomicLong();
        var limit = new EquationSearchDeadline(1200, () -> clock.addAndGet(25), null);
        var config = search(40).build();
        var result = GraphSearch.propose(config, X, shared(), limit);
        assertTrue(result.expired());
        assertTrue(result.formula().isEmpty());
        assertTrue(limit.stopRequested());
    }
}
