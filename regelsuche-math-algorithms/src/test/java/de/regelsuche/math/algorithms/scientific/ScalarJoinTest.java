package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Optional;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ScalarJoinTest {
    private static final StructurePlan DEPTH = new StructurePlan(SubtermPrior.empty(), 100);
    private static final StructurePlan INDEX = DEPTH.withScalarIndex(PairPrior.empty());

    private static double[][] rows(long seed) {
        var random = new SplittableRandom(seed);
        double[][] x = new double[48][4];
        for (var row : x) for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(.15, 1.1);
        return x;
    }

    private static double[] target(double[][] x) {
        return Arrays.stream(x).mapToDouble(r ->
                Math.sin(r[0]) / r[1] + Math.sqrt(r[2]) + r[3]).toArray();
    }

    private static ScientificSearch.Builder search(long work) {
        return ScientificSearch.builder().graph(new GraphPlan(6144, 24, GraphPrior.empty()).withStructure(INDEX))
                .workBudget(EquationCandidateBudget.standard().withGenerationEvaluations(work));
    }

    @Test void anchorsAreOnlyProposalsAndTheTablesCanBeReused() {
        var engine = search(2_000_000).build();
        var probe = rows(971);
        for (int seed = 0; seed < 4; seed++) {
            var x = rows(seed);
            var y = target(x);
            var trace = new StructureTrace();
            var proposal = GraphSearch.propose(engine, x, y, EquationSearchDeadline.unlimited(), trace);
            assertTrue(trace.virtualNodes > 0 && trace.scalarFits > 0);
            assertTrue(CompositionSearch.matches(proposal.formula().orElseThrow(), probe, target(probe), 1e-11));
            assertTrue(proposal.generationWork() <= 2_000_000);
            y[ValidationDesign.split(x)[1][0]] += 1;
            var rejected = engine.graphProposal(x, y);
            assertTrue(rejected.formula().isEmpty());
            assertEquals(proposal.generationWork(), rejected.generationWork());
        }
    }

    @Test void unavailableOperationsAndSmallBudgetsStayBinding() {
        var x = rows(1);
        var y = target(x);
        var restricted = search(2_000_000).allowedOperators(FormulaOperator.SIN, FormulaOperator.ADD,
                FormulaOperator.SQRT).build();
        assertTrue(restricted.graphProposal(x, y).formula().isEmpty());
        for (long limit : new long[]{0, 100, 1200, 30000}) {
            var proposal = search(limit).build().graphProposal(x, y);
            assertTrue(proposal.generationWork() <= limit);
        }
        assertFalse(DEPTH.withDepth(PairPrior.empty()).scalarIndex());
        assertFalse(DEPTH.withLinkedBranches(PairPrior.empty()).scalarIndex());
        assertThrows(IllegalArgumentException.class, () -> new StructurePlan(SubtermPrior.empty(),
                100, Optional.empty(), false, true));
        assertThrows(IllegalArgumentException.class, () -> new StructurePlan(SubtermPrior.empty(),
                100, Optional.of(PairPrior.empty()), true, true));
    }

    @Test void challengeComplexApproximationsButProtectNearExactOnes() {
        var x = rows(12);
        var y = target(x);
        var model = y.clone();
        for (int i = 0; i < model.length; i++) model[i] += (i % 2 == 0 ? 1 : -1) * .002;
        var engine = search(2_000_000).build();
        assertEquals(0, GraphContinuation.proposeCompact(engine, x, y, Optional.of(model), 3).nodes());
        assertTrue(GraphContinuation.proposeCompact(engine, x, y, Optional.of(model), 4).formula().isPresent());
        assertEquals(0, GraphContinuation.proposeCompact(engine, x, y, Optional.of(y), 4).nodes());
        assertThrows(IllegalArgumentException.class, () ->
                GraphContinuation.proposeCompact(engine, x, y, Optional.of(model), -1));
    }
}
