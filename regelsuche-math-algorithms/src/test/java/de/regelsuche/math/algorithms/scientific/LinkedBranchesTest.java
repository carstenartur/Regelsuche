package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class LinkedBranchesTest implements BackwardChain.Builder {
    private static final Op[] ALL = {ADD, MULTIPLY, SUBTRACT, DIVIDE};
    private final ExpressionGraph graph = new ExpressionGraph(1024, EquationCandidateBudget.standard(),
            FormulaLanguage.unrestricted());
    private final double[][] x = new double[64][3];
    private final double[] y = new double[64];
    private final int pivot;
    private final int end;
    private int remaining = 100000;
    private int last = -1;

    LinkedBranchesTest() {
        var random = new SplittableRandom(3499);
        for (int i = 0; i < x.length; i++) {
            double a = x[i][0] = random.nextDouble(.9, 2);
            double b = x[i][1] = random.nextDouble(.8, 2);
            double c = x[i][2] = random.nextDouble(.2, 1);
            double u = a + b, v = Math.sin(c);
            y[i] = (u + a * v) / (u - Math.cos(v));
        }
        for (int i = 0; i < 3; i++) {
            int k = i;
            graph.leaf(i, 0, Arrays.stream(x).mapToDouble(r -> r[k]).toArray());
        }
        pivot = graph.intern(ADD, 0, 1);
        int v = graph.intern(SIN, 2, -1);
        graph.intern(MULTIPLY, 0, v);
        graph.intern(COS, v, -1);
        end = graph.size();
    }

    @Override public boolean spend(int work) {
        assertTrue(remaining >= 0);
        return (remaining -= work) >= 0;
    }

    @Override public int extend(Op op, int a, int b) {
        assertTrue(remaining >= 0);
        return last = graph.intern(op, a, b);
    }

    private int run(Op... ops) {
        return LinkedBranches.search(graph, y, ops, new int[]{pivot}, end, this, null);
    }

    @Test void linksTwoUnmaterialisedChildren() {
        assertEquals(1, run(ALL));
        assertEquals(end + 3, graph.size());
        assertTrue(graph.shared(last) >= 2);
        assertTrue(CompositionSearch.matches(graph.formula(last), x, y, 1e-12));
    }

    @Test void anchorIsNeverEnough() {
        y[5] += .2;
        assertEquals(0, run(ALL));
        assertEquals(end, graph.size());
    }

    @Test void missingRootAndStoppedClockLeaveNoCandidates() {
        assertEquals(0, run(ADD, MULTIPLY, SUBTRACT));
        remaining = y.length + end;
        assertEquals(0, run(ALL));
        assertEquals(end, graph.size());
    }

    @Test void graphProposesOnceAndConfirmationCannotRedirectSearch() {
        var plan = new StructurePlan(SubtermPrior.empty(), 100).withLinkedBranches(PairPrior.empty());
        var search = ScientificSearch.builder().graph(GraphPlan.standard(GraphPrior.empty()).withStructure(plan))
                .allowedOperators(FormulaOperator.SIN, FormulaOperator.COS, FormulaOperator.ADD,
                        FormulaOperator.SUBTRACT, FormulaOperator.MULTIPLY, FormulaOperator.DIVIDE).build();
        var trace = new StructureTrace();
        var result = GraphSearch.propose(search, x, y, EquationSearchDeadline.unlimited(), trace);
        assertTrue(trace.virtualNodes > 0);
        assertTrue(trace.linkedFits > 0);
        assertTrue(result.formula().isPresent());
        assertTrue(result.generationWork() <= search.budget().work().maxGenerationEvaluations());
        y[ValidationDesign.split(x)[1][0]] += 1;
        var checked = search.graphProposal(x, y);
        assertTrue(checked.formula().isEmpty());
        assertEquals(result.nodes(), checked.nodes());
    }
}
