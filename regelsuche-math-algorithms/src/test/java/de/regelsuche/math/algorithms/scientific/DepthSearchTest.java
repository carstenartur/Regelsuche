package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class DepthSearchTest {
    private static final PairPrior PAIRS = PairPrior.train(2000, 170);
    private static final double[][] X = rows();

    private static double[][] rows() {
        var random = new SplittableRandom(289);
        double[][] x = new double[60][3];
        for (double[] row : x) {
            for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(.2, 1.4);
        }
        return x;
    }

    private static ScientificSearch.Builder search() {
        var structure = new StructurePlan(SubtermPrior.empty(), 100).withDepth(PAIRS);
        return ScientificSearch.builder().capabilities(Set.of())
                .graph(GraphPlan.standard(GraphPrior.empty()).withStructure(structure));
    }

    private static double[] unlikely() {
        return Arrays.stream(X).mapToDouble(r -> Math.atan2(r[1], r[0]) + 0.17234).toArray();
    }

    @Test void competingFrontiersReachEveryReservedLevel() {
        var trace = new StructureTrace();
        var config = search().build();
        var result = GraphSearch.propose(config, X, unlikely(), EquationSearchDeadline.unlimited(), trace);
        assertTrue(result.formula().isEmpty());
        assertEquals(60, trace.rounds);
        assertEquals(60, trace.reached);
        assertTrue(trace.sweeps > 0);
        assertTrue(trace.compared > 0);
        assertEquals(1, trace.backward);
        assertTrue(result.generationWork() <= config.budget().work().maxGenerationEvaluations());
        for (int depth = 3; depth <= 6; depth++) {
            boolean found = false;
            for (int i = 0; i < trace.graph.size(); i++) found |= trace.graph.get(i).depth == depth;
            assertTrue(found);
        }
    }

    @Test void neutralRankingCanReachFiveOperatorsInUnaryLanguage() {
        var plan = new GraphPlan(1000, 12, GraphPrior.empty())
                .withStructure(new StructurePlan(SubtermPrior.empty(), 100).withDepth(PairPrior.empty()));
        var config = search().graph(plan).allowedOperators(FormulaOperator.SIN).build();
        var y = Arrays.stream(X).mapToDouble(r -> Math.sin(Math.sin(Math.sin(Math.sin(Math.sin(r[2])))))).toArray();
        var found = config.graphProposal(X, y).formula().orElseThrow();
        assertEquals(5, found.boundedOperationCount());
        assertTrue(CompositionSearch.matches(found, X, y, 1e-12));
    }

    @Test void equivalentFitsCompeteBeforeOneConfirmation() {
        var trace = new StructureTrace();
        double[] y = Arrays.stream(X).mapToDouble(r -> Math.sin(r[0])).toArray();
        var config = search().build();
        var result = GraphSearch.propose(config, X, y, EquationSearchDeadline.unlimited(), trace);
        assertTrue(trace.finalists > 1);
        assertEquals(1, result.formula().orElseThrow().boundedOperationCount());
        for (int j : new int[]{1, 2}) {
            double[] corrupted = y.clone();
            corrupted[ValidationDesign.split(X)[j][0]] += 1;
            var test = new StructureTrace();
            var checked = GraphSearch.propose(config, X, corrupted, EquationSearchDeadline.unlimited(), test);
            assertTrue(checked.formula().isEmpty());
            assertEquals(1, checked.passes());
            assertEquals(trace.selected, test.selected);
            assertEquals(trace.finalists, test.finalists);
            assertEquals(result.nodes(), checked.nodes());
        }
    }

    @Test void restrictedSearchNeverBorrowsWorkOrOperators() {
        assertTrue(search().cpuBudget(Duration.ZERO).build().graphProposal(X, unlikely()).expired());
        for (int limit : new int[]{100, 1000, 5000, 40_000, 700_000}) {
            var trace = new StructureTrace();
            var config = search().allowedOperators(FormulaOperator.ADD)
                    .workBudget(new EquationCandidateWorkBudget(EquationCandidateBudget.standard(), limit)).build();
            var result = GraphSearch.propose(config, X, unlikely(), EquationSearchDeadline.unlimited(), trace);
            assertTrue(result.generationWork() <= limit);
            assertTrue(result.formula().isEmpty());
            for (int i = 0; i < trace.graph.size(); i++) {
                var operator = trace.graph.get(i).op;
                if (operator != null) assertEquals(ScientificFormula.Op.ADD, operator);
            }
        }
        assertThrows(NullPointerException.class, () -> StructurePlan.disabled().withDepth(null));
        assertTrue(StructurePlan.disabled().depth().isEmpty());
    }
}
