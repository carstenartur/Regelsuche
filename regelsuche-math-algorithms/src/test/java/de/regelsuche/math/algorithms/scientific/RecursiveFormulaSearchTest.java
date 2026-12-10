package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecursiveFormulaSearchTest {
    @Test void buildsMultipleRecursiveGenerationsFromBareMeasurementInputs() {
        var expected = input(0).sin().exp();
        var x = ScientificFormulaFitTest.rows(96, 1, 983, 3);
        var budget = new EquationCandidateBudget(768, 45, 10, 10, 12, 10_000_000, 24, 6, 4721);
        var result = RecursiveFormulaSearch.search(new EquationCandidateContext(x,
                ScientificFormulaFitTest.values(expected, x), List.of(), budget));
        assertTrue(result.generations() >= 2);
        for (var point : ScientificFormulaFitTest.rows(31, 1, 373, 5)) {
            assertEquals(expected.applyAsDouble(point), result.models().getFirst().predict(point), 1e-8,
                    result.models().getFirst().expression());
        }
    }

    @Test void evolvesANonRootSubtreeInANestedThreeInputFormula() {
        var seed = input(0).add(input(1).sin()).cos();
        var expected = literal(1.2).add(literal(0.9).multiply(
                input(0).add(input(1).multiply(input(2)).sin()).cos()));
        var x = ScientificFormulaFitTest.rows(80, 3, 619, 1.6);
        var budget = new EquationCandidateBudget(900, 45, 10, 10, 16, 20_000_000, 32, 6, 7741);
        var context = new EquationCandidateContext(x, ScientificFormulaFitTest.values(expected, x), List.of(seed), budget);
        var result = RecursiveFormulaSearch.search(context);
        var best = result.models().getFirst();
        for (var row : ScientificFormulaFitTest.rows(43, 3, 1531, 2)) {
            assertEquals(expected.applyAsDouble(row), best.predict(row), 1e-7, best.expression());
        }
        assertTrue(result.generations() > 0);
        assertTrue(result.proposed() <= budget.maxCandidates());
        assertTrue(result.evaluations() <= budget.maxEvaluations());
        assertNotEquals(seed.expression(), best.expression());
    }

    @Test void contextCopiesFittingArraysAndHasImmutableSeedList() {
        double[][] x = {{1, 2}, {3, 4}, {5, 6}, {7, 8}};
        double[] y = {3, 7, 11, 15};
        var seeds = new ArrayList<>(List.of(input(0)));
        var context = new EquationCandidateContext(x, y, seeds, EquationCandidateBudget.standard());
        x[0][0] = 100;
        y[0] = 100;
        seeds.clear();
        context.measurements()[0][0] = 200;
        context.targets()[0] = 200;
        assertEquals(1, context.measurements()[0][0]);
        assertEquals(3, context.targets()[0]);
        assertEquals(1, context.seeds().size());
        assertThrows(UnsupportedOperationException.class, () -> context.seeds().clear());
        assertEquals(2, context.featureCount());
        assertEquals(4, context.observationCount());
    }

    @Test void candidateAndEvaluationLimitsRemainDeterministic() {
        var x = ScientificFormulaFitTest.rows(40, 2, 99, 1);
        var y = ScientificFormulaFitTest.values(input(0).sin().add(input(1).exp()), x);
        var budget = new EquationCandidateBudget(7, 31, 8, 8, 8, 4_000, 8, 5, 743);
        var context = new EquationCandidateContext(x, y, List.of(), budget);
        var first = RecursiveFormulaSearch.search(context);
        var second = RecursiveFormulaSearch.search(context);
        assertEquals(first.proposed(), second.proposed());
        assertEquals(first.evaluations(), second.evaluations());
        assertEquals(first.termination(), second.termination());
        assertEquals(first.models().stream().map(EquationModel::expression).toList(),
                second.models().stream().map(EquationModel::expression).toList());
        assertTrue(first.proposed() <= budget.maxCandidates());
        assertTrue(first.evaluations() <= budget.maxEvaluations());
    }

    @Test void overdeepCrossoverIsRejectedBeforePortableReconstruction() {
        var parent = input(0);
        for (int i = 0; i < 32; i++) parent = parent.multiply(literal(1));
        var donor = input(0);
        for (int i = 0; i < 30; i++) donor = donor.sin();
        var x = new double[8][1];
        var y = new double[8];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = (i + 1) * 0.25;
            y[i] = x[i][0];
        }
        var budget = new EquationCandidateBudget(30, 512, 32, 12, 0, 1_000_000, 3, 1, 2132);
        var context = new EquationCandidateContext(x, y, List.of(parent, donor), budget);
        var diagnostics = new SearchDiagnostics(true);
        var result = assertDoesNotThrow(() -> RecursiveFormulaSearch.search(context, new FormulaSearchWork(budget), diagnostics));
        assertEquals(30, result.proposed());
        assertEquals(EquationSearchDiagnostics.Termination.CANDIDATE_LIMIT, result.termination());
        assertTrue(result.evaluations() <= budget.maxEvaluations());
        assertTrue(!result.models().isEmpty());
        assertTrue(diagnostics.snapshot(result.termination()).stages().stream()
                .mapToLong(stage -> stage.rejections().getOrDefault(EquationSearchDiagnostics.Rejection.INVALID_FORMULA, 0L)).sum() > 0);
    }
}
