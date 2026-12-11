package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class ScientificFormulaFitTest {
    private static final EquationCandidateBudget BUDGET =
            new EquationCandidateBudget(256, 63, 12, 12, 40, 4_000_000, 24, 6, 4721);

    @Test void jointlyFitsInnerParametersAndSeparableOuterCoefficients() {
        var proposal = literal(1.0).multiply(input(0))
                .add(literal(0.9).multiply(input(1)).multiply(input(2))).sin();
        var expected = literal(0.8).add(literal(1.7).multiply(literal(1.3).multiply(input(0))
                .add(literal(0.6).multiply(input(1)).multiply(input(2))).sin()));
        var x = rows(96, 3, 312, 1);
        var result = ScientificFormulaFit.fit(proposal, x, values(expected, x), BUDGET);
        var model = result.model().orElseThrow();
        assertTrue(result.fittingNmse() < 1e-18, result.toString());
        assertEquals(4, result.parameterCount());
        for (var point : rows(61, 3, 973, 1.8)) {
            assertEquals(expected.applyAsDouble(point), model.predict(point), 1e-8);
        }
        assertTrue(model.formula().orElseThrow().portableTree().isPresent());
        assertTrue(result.evaluations() <= BUDGET.maxEvaluations());
    }

    @Test void profilesSeveralOuterTermsAndKeepsIntegerExponentsDiscrete() {
        var proposal = input(0).pow(literal(2)).add(literal(1).multiply(input(1)).cos());
        var expected = literal(2).add(literal(3).multiply(input(0).pow(literal(2))))
                .subtract(literal(0.7).multiply(literal(1.3).multiply(input(1)).cos()));
        var x = rows(96, 2, 135, 2);
        var result = ScientificFormulaFit.fit(proposal, x, values(expected, x), BUDGET);
        assertTrue(result.fittingNmse() < 1e-18, result.toString());
        assertEquals(4, result.parameterCount());
        for (var point : rows(37, 2, 918, 3)) {
            assertEquals(expected.applyAsDouble(point), result.model().orElseThrow().predict(point), 1e-8);
        }
    }

    @Test void reportsUndefinedRealDomainWithoutManufacturingAFit() {
        double[][] x = {{-3}, {-2}, {-1}, {-0.5}};
        var result = ScientificFormulaFit.fit(input(0).log(), x, new double[]{1, 2, 3, 4}, BUDGET);
        assertEquals(ScientificFormulaFit.Status.NONFINITE_DOMAIN, result.status());
        assertTrue(result.model().isEmpty());
    }

    @Test void equalParameterizedTermsKeepIndependentLiteralOccurrences() {
        var first = literal(1).multiply(input(0)).sin();
        var x = rows(64, 1, 719, 2);
        var y = values(first, x);
        for (double secondRate : new double[]{1, 1.000001}) {
            var proposal = first.add(literal(secondRate).multiply(input(0)).sin());
            var result = ScientificFormulaFit.fit(proposal, x, y, BUDGET);
            var formula = result.model().orElseThrow().formula().orElseThrow();
            assertEquals(5, result.parameterCount());
            long sineNodes = FormulaTreeOps.subtrees(formula.tree()).stream()
                    .filter(node -> node instanceof de.regelsuche.ast.FunctionExpr function && function.name().equals("sin"))
                    .count();
            assertEquals(2, sineNodes);
        }
    }

    @Test void onlyParameterFreeRepeatedTermsAreMerged() {
        var square = input(0).pow(literal(2));
        var x = rows(64, 1, 727, 2);
        var result = ScientificFormulaFit.fit(square.add(square), x, values(square, x), BUDGET);
        assertEquals(2, result.parameterCount());
        assertTrue(result.model().isPresent());
    }

    @Test void zeroWorkAndRepeatedExhaustionAreDeterministic() {
        var x = rows(32, 1, 19, 1);
        var target = values(input(0).sin(), x);
        var zero = new EquationCandidateBudget(10, 31, 8, 8, 12, 0, 8, 2, 73);
        var result = ScientificFormulaFit.fit(input(0).sin(), x, target, zero);
        assertEquals(ScientificFormulaFit.Status.EVALUATION_LIMIT, result.status());
        assertEquals(0, result.evaluations());
        assertTrue(result.model().isEmpty());
        var small = new EquationCandidateBudget(10, 31, 8, 8, 12, 40, 8, 2, 73);
        var first = ScientificFormulaFit.fit(input(0).sin(), x, target, small);
        var second = ScientificFormulaFit.fit(input(0).sin(), x, target, small);
        assertEquals(first.status(), second.status());
        assertEquals(first.evaluations(), second.evaluations());
        assertTrue(first.evaluations() <= 40);
    }

    @Test void structuralAssessmentSharesFitterParametersWithoutEvaluatingObservations() {
        var square = input(0).pow(literal(2));
        var parameterized = literal(1).multiply(input(0)).sin();
        var proposals = new ScientificFormula[]{square.add(square),
                literal(3).multiply(input(0).sin()).add(literal(2).multiply(input(0).sin())),
                parameterized.add(parameterized), input(0).log()};
        var x = rows(32, 1, 773, 1);
        var y = values(input(0), x);
        for (var proposal : proposals) {
            var assessment = ScientificFormulaFit.assessStructure(proposal, 1, x.length, BUDGET);
            var fitted = ScientificFormulaFit.fit(proposal, x, y, BUDGET);
            assertTrue(assessment.eligible());
            assertEquals(fitted.parameterCount(), assessment.parameterCount());
        }
        var tooFewRows = ScientificFormulaFit.assessStructure(input(0), 1, 2, BUDGET);
        assertEquals(ScientificFormulaFit.StructuralStatus.PARAMETER_LIMIT, tooFewRows.status());
        assertEquals(2, tooFewRows.parameterCount());
        assertEquals(ScientificFormulaFit.StructuralStatus.INVALID_FORMULA,
                ScientificFormulaFit.assessStructure(input(1), 1, 32, BUDGET).status());
        var noEvaluation = new EquationCandidateBudget(1, 63, 12, 12, 0, 0, 1, 0, 11);
        assertTrue(ScientificFormulaFit.assessStructure(input(0).log(), 1, 32, noEvaluation).eligible());
    }

    static double[][] rows(int count, int columns, long seed, double span) {
        var random = new Random(seed);
        var result = new double[count][columns];
        for (var row : result) for (int j = 0; j < columns; j++) row[j] = span * (2 * random.nextDouble() - 1);
        return result;
    }

    static double[] values(ScientificFormula formula, double[][] x) {
        var result = new double[x.length];
        for (int i = 0; i < x.length; i++) result[i] = formula.applyAsDouble(x[i]);
        return result;
    }
}
