package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BackwardChainTest {
    private static final double[] INPUT = {2.1, -0.5, 0.9, 3.2, 1.4};
    private static final double[] KNOWN = {3, 5, 7, 9, 11};

    private static final class Checker implements BackwardChain.Builder {
        final ExpressionGraph graph;
        final FormulaLanguage language;
        final ArrayList<Integer> made = new ArrayList<>();
        int remaining = 100000;
        boolean stopped;

        Checker(FormulaOperator... allowed) {
            language = new FormulaLanguage(Set.of(allowed), Set.of(), Set.of());
            graph = new ExpressionGraph(1024, EquationCandidateBudget.standard(), language);
            graph.leaf(0, 0, INPUT);
            graph.leaf(1, 0, KNOWN);
        }

        @Override public boolean spend(int rows) {
            assertFalse(stopped);
            assertTrue(rows > 0);
            stopped = (remaining -= rows) < 0;
            return !stopped;
        }

        @Override public int extend(ScientificFormula.Op op, int left, int right) {
            assertFalse(stopped);
            assertTrue(language.allows(GraphSearch.operator(op)));
            int id = graph.intern(op, left, right);
            if (id >= 0) made.add(id);
            return id;
        }

        int search(double[] y) {
            return BackwardChain.search(graph, y, language, new int[]{1}, new int[]{0}, this);
        }

        void solves(double[] y) {
            assertTrue(search(y) > 0);
            assertTrue(made.stream().anyMatch(i -> Arrays.equals(graph.get(i).values, y)));
        }
    }

    @Test void undoesNoncommutativeOperationsInBothDirections() {
        double[] y = new double[INPUT.length];
        for (int i = 0; i < y.length; i++) y[i] = KNOWN[i] / (KNOWN[i] - INPUT[i]);
        new Checker(SUBTRACT, DIVIDE).solves(y);
        for (int i = 0; i < y.length; i++) y[i] = INPUT[i] / KNOWN[i] - KNOWN[i];
        new Checker(SUBTRACT, DIVIDE).solves(y);
    }

    @Test void acceptsDifferentBranchesAcrossObservations() {
        var y = Arrays.stream(INPUT).map(x -> Math.exp(Math.sin(x))).toArray();
        new Checker(EXP, SIN).solves(y);
        assertEquals(0, new Checker(EXP, COS).search(y));
        new Checker(LOG, MULTIPLY).solves(Arrays.stream(INPUT).map(x -> Math.log(x * x)).toArray());
    }

    @Test void aSingleMatchingObservationCannotGenerateAFormula() {
        var y = Arrays.stream(INPUT).map(x -> Math.exp(Math.sin(x))).toArray();
        y[4] += .2;
        var check = new Checker(EXP, SIN);
        assertEquals(0, check.search(y));
        assertTrue(check.made.isEmpty());
    }

    @Test void returnsImmediatelyAtEveryPossibleBudgetCut() {
        var y = Arrays.stream(INPUT).map(x -> Math.exp(Math.sin(x))).toArray();
        for (int units = 0; units < 200; units++) {
            var check = new Checker(EXP, SIN);
            check.remaining = units * INPUT.length;
            check.search(y);
            if (!check.stopped) {
                assertFalse(check.made.isEmpty());
                return;
            }
        }
        fail("No completed run");
    }

    @Test void handlesEmptyPoolsAndSingularInverses() {
        var check = new Checker(DIVIDE, LOG, SQRT);
        assertEquals(0, check.search(new double[INPUT.length]));
        assertEquals(0, BackwardChain.search(check.graph, INPUT, check.language, new int[0], new int[0], check));
        assertTrue(check.made.isEmpty());
    }
}
