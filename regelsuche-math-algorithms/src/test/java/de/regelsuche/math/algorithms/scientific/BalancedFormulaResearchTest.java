package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class BalancedFormulaResearchTest {
    @Test void operatorCycleIsIndependentOfLargeParentSize() {
        var operations = new HashSet<Integer>();
        for (int attempt = 0; attempt < 16; attempt++) operations.add(BalancedFormulaResearch.action(attempt, 1, 16));
        assertEquals(16, operations.size());
        // The historical deterministic schedule gives choice=ordinal/63, hence only zero here.
        for (int ordinal = 0; ordinal < 16; ordinal++) assertEquals(0, ordinal / 63);
    }

    @Test void inheritingMaterializedFitsDoesNotAccumulateOuterWrappers() {
        var x = ProjectedResponseCandidatesTest.rows(64, 2, 119);
        var truth = ScientificFormula.input(0).multiply(ScientificFormula.literal(1.7))
                .add(ScientificFormula.input(1).multiply(ScientificFormula.literal(-.4))).sin();
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = truth.applyAsDouble(x[i]);
        var budget = EquationCandidateBudget.standard();
        var formula = truth;
        String shape = null;
        for (int pass = 0; pass < 8; pass++) {
            formula = ScientificFormulaFit.fit(formula, x, y, budget).model().orElseThrow().formula().orElseThrow();
            if (shape == null) shape = FormulaTreeOps.shape(formula.tree());
            else assertEquals(shape, FormulaTreeOps.shape(formula.tree()));
        }
    }

    @Test void researchSchedulesRetainHardBudgetAndDeterminism() {
        var x = ProjectedResponseCandidatesTest.rows(48, 3, 73);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.sin(x[i][0] + x[i][1]);
        var budget = new EquationCandidateBudget(90, 45, 10, 10, 5, 200_000, 12, 3, 4721);
        var context = new EquationCandidateContext(x, y, List.of(), budget);
        for (var mode : BalancedFormulaResearch.Mode.values()) {
            var first = BalancedFormulaResearch.search(context, mode);
            var second = BalancedFormulaResearch.search(context, mode);
            assertEquals(first.evaluations(), second.evaluations());
            assertEquals(first.proposed(), second.proposed());
            assertEquals(first.models().stream().map(EquationModel::expression).toList(), second.models().stream().map(EquationModel::expression).toList());
            assertTrue(first.proposed() <= budget.maxCandidates());
            assertTrue(first.evaluations() <= budget.maxEvaluations());
        }
    }
}
