package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class GraphSearchTest {
    private static final GraphPlan PLAN = GraphPlan.standard(GraphPrior.train(2000, 932L));
    private static final double[][] X = IntStream.range(0, 54)
            .mapToObj(i -> new double[]{0.27 + (i % 13) * 0.11, 0.81 + ((7 * i) % 17) * 0.09})
            .toArray(double[][]::new);

    private static double[] shared() {
        return Arrays.stream(X).mapToDouble(row -> {
            double u = row[0] + row[1];
            return Math.sin(u) * Math.exp(u);
        }).toArray();
    }

    private static ScientificSearch.Builder search() {
        return ScientificSearch.builder().capabilities(Set.of()).graph(PLAN);
    }

    @Test void graphSpansTwoBranchesAndSharesTheIntermediate() {
        var proposal = search().build().graphProposal(X, shared());
        assertTrue(proposal.formula().isPresent());
        assertTrue(proposal.sharedNodes() > 0);
        assertTrue(proposal.joins() > 0);
        assertTrue(proposal.duplicates() > 0);
        assertTrue(CompositionSearch.matches(proposal.formula().orElseThrow(), X, shared(), 1e-12));
        assertEquals(proposal.formula().orElseThrow().expression(),
                search().build().graphProposal(X, shared()).formula().orElseThrow().expression());
    }

    @Test void integratedDiscoveryUsesItsUsualValidationAndRecordsCosts() {
        var result = search().build().discover(X, shared());
        assertEquals("graph", result.run().result().best().orElseThrow().model().family());
        assertTrue(result.costs().stream().anyMatch(x -> x.procedure().equals("GRAPH") && x.calls() == 1
                && x.generated() == 1 && x.admitted() == 1 && x.validated() == 1 && x.winner()));
    }

    @Test void lockedProposalMustPassBothConfirmationSets() {
        var folds = ValidationDesign.split(X);
        for (int k : new int[]{1, 2}) {
            var y = shared();
            y[folds[k][0]] += 1;
            var proposal = search().build().graphProposal(X, y);
            assertTrue(proposal.formula().isEmpty());
            assertEquals(search().build().graphProposal(X, shared()).nodes(), proposal.nodes());
        }
    }

    @Test void languageAndBudgetRemainHardLimits() {
        var restricted = search().allowedOperators(FormulaOperator.ADD, FormulaOperator.MULTIPLY).build();
        assertTrue(restricted.graphProposal(X, shared()).formula().isEmpty());
        double[] target = Arrays.stream(X).mapToDouble(r -> r[0] * r[1] + r[1]).toArray();
        assertTrue(restricted.language().allows(restricted.graphProposal(X, target).formula().orElseThrow()));
        var tiny = new EquationCandidateWorkBudget(EquationCandidateBudget.standard(), 200);
        var r = search().workBudget(tiny).build().graphProposal(X, shared());
        assertTrue(r.generationWork() <= 200);
        assertTrue(r.formula().isEmpty());
        var timed = search().cpuBudget(Duration.ZERO).build().graphProposal(X, shared());
        assertTrue(timed.expired());
        assertTrue(timed.formula().isEmpty());
        assertEquals(0, ScientificSearch.builder().build().graphProposal(X, shared()).nodes());
    }

    @Test void promotesDistinctCoordinatesForDeeperGenerations() {
        var y = IntStream.range(0, X.length).mapToDouble(i -> Math.cos(0.0307 * i)).toArray();
        var config = search().graph(new GraphPlan(4096, 8, PLAN.prior())).build();
        var result = config.graphProposal(X, y);
        assertTrue(result.promoted() > 0);
        assertTrue(result.nodes() <= 4096);
        assertTrue(result.formula().isEmpty());
        assertFalse(result.expired());
    }

    @Test void algebraicInterningPreservesPolesAndInputIdentity() {
        var g = new ExpressionGraph(100, EquationCandidateBudget.standard(), FormulaLanguage.unrestricted());
        int a = g.leaf(0, 0, new double[]{0, 2});
        int b = g.leaf(1, 0, new double[]{0, 2});
        int zero = g.leaf(-1, 0, new double[]{0, 0});
        int one = g.leaf(-1, 1, new double[]{1, 1});
        assertNotEquals(a, b);
        assertEquals(g.intern(ADD, a, b), g.intern(ADD, b, a));
        assertEquals(g.intern(MULTIPLY, a, b), g.intern(MULTIPLY, b, a));
        assertNotEquals(g.intern(SUBTRACT, a, b), g.intern(SUBTRACT, b, a));
        assertEquals(a, g.intern(MULTIPLY, one, a));
        assertEquals(a, g.intern(SUBTRACT, zero, g.intern(SUBTRACT, zero, a)));
        assertEquals(-1, g.intern(DIVIDE, a, a));
        assertEquals(-1, g.intern(LOG, a, -1));
    }

    @Test void rejectsInvalidObservationsAndBounds() {
        assertThrows(IllegalArgumentException.class, () -> new GraphPlan(-1, 10, PLAN.prior()));
        assertThrows(IllegalArgumentException.class, () -> new GraphPlan(32, 129, PLAN.prior()));
        assertThrows(IllegalArgumentException.class, () -> search().build().graphProposal(X, new double[1]));
        var y = shared();
        y[1] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> search().build().graphProposal(X, y));
    }

    @Test void finalAvailableNodeIsStillChecked() {
        var single = IntStream.range(1, 25).mapToObj(i -> new double[]{0.25 * i}).toArray(double[][]::new);
        var y = Arrays.stream(single).mapToDouble(r -> r[0] + 1).toArray();
        var proposal = search().graph(new GraphPlan(7, 0, GraphPrior.empty()))
                .allowedOperators(FormulaOperator.ADD).build().graphProposal(single, y);
        assertEquals(7, proposal.nodes());
        assertTrue(proposal.formula().isPresent());
        assertTrue(CompositionSearch.matches(proposal.formula().orElseThrow(), single, y, 1e-12));
    }

    @Test void compositionAndGraphCannotSpendTheSameWorkTwice() {
        var config = search().composition(CompositionPlan.standard(CompositionPrior.empty()))
                .workBudget(new EquationCandidateWorkBudget(EquationCandidateBudget.standard(), 200_000)).build();
        assertTrue(GraphSearch.discover(config, X, shared(), EquationSearchDeadline.unlimited()).isEmpty());
        assertTrue(config.graphProposal(X, shared()).formula().isPresent());
    }

    @Test void neutralAndLearnedOrdersShareWorkAndUseOneConfirmation() {
        var y = IntStream.range(0, X.length).mapToDouble(i -> Math.cos(0.0307 * i)).toArray();
        var plan = new GraphPlan(64, 4, PLAN.prior()).withNeutralStart();
        var b = new EquationCandidateWorkBudget(EquationCandidateBudget.standard(), 200_000);
        var config = search().graph(plan).workBudget(b).build();
        var result = config.graphProposal(X, y);
        assertEquals(2, result.passes());
        assertTrue(result.nodes() <= 2 * plan.capacity());
        assertTrue(result.generationWork() <= b.maxGenerationEvaluations());
        assertTrue(result.formula().isEmpty());
        double[] altered = shared();
        altered[ValidationDesign.split(X)[1][0]] += 1;
        var locked = search().graph(PLAN.withNeutralStart()).build().graphProposal(X, altered);
        assertTrue(locked.formula().isEmpty());
        assertEquals(1, locked.passes());
    }

    @Test void misleadingScreenJoinCannotRenumberTheRemainingInputs() {
        double[][] x = IntStream.range(1, 82)
                .mapToObj(i -> new double[]{i * .1, Math.cos(i), Math.sin(i)})
                .toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(r -> r[0] + r[0]).toArray();
        int[] fit = ValidationDesign.split(x)[0];
        y[fit[1]] += 1;
        var plan = PLAN.withStructure(new StructurePlan(SubtermPrior.empty(), 100).withDepth(PairPrior.empty()));
        var trace = new StructureTrace();
        var proposal = GraphSearch.propose(search().graph(plan).build(), x, y, EquationSearchDeadline.unlimited(), trace);
        assertTrue(proposal.joins() > 0);
        assertTrue(proposal.formula().isEmpty());
        for (int j = 0; j < 3; j++) {
            assertNull(trace.graph.get(j).op);
            assertEquals(j, trace.graph.get(j).left);
        }
        assertEquals(0.0, trace.graph.get(4).literal);
    }

    @Test void depthBudgetCountsOperationsAboveLeaves() {
        var b = new EquationCandidateBudget(3, 10, 2, 2, 0, 100000, 6, 0, 1);
        var graph = new ExpressionGraph(10, b, FormulaLanguage.unrestricted());
        int first = graph.leaf(0, 0, new double[]{.2});
        int second = graph.intern(SIN, first, -1);
        int third = graph.intern(SIN, second, -1);
        assertEquals(2, graph.formula(third).depth());
        assertEquals(-1, graph.intern(SIN, third, -1));
    }
}
