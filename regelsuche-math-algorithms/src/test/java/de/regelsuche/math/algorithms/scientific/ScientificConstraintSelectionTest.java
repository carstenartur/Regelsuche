package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ScientificConstraintSelectionTest {
    @Test void commonFitCanInvalidateAPositivePrototypeAndSelectionChecksTheFinalModel() {
        var prototype = input(0).multiply(input(0)).add(literal(1));
        var x = ScientificFormulaFitTest.rows(50, 1, 832, 1);
        var y = ScientificFormulaFitTest.values(prototype.multiply(literal(-2)), x);
        var fit = ScientificFormulaFit.fit(prototype, x, y, EquationCandidateBudget.standard());
        var policy = policy(100_000, 8);
        assertEquals(ScientificFormulaConstraints.Status.CERTIFIED,
                ScientificFormulaConstraints.check(prototype, policy.box(), policy.requirements(), 4, policy.limits()).status());
        var result = ScientificConstraintSelection.select(search(List.of(rank(fit.model().orElseThrow(), 0))), policy);
        assertTrue(result.prediction().isEmpty());
        assertEquals(ScientificFormulaConstraints.Status.VIOLATED, result.checks().getFirst().constraints().status());
    }

    @Test void aPolarityOrDomainViolationCannotWinEvenWhenItsNumericalScoreIsBest() {
        var pole = model(input(0).divide(input(0)));
        var safe = model(input(0).multiply(input(0)).add(literal(1)));
        var result = ScientificConstraintSelection.select(search(List.of(rank(pole, 0), rank(safe, .001))), policy(200_000, 8));
        assertEquals(safe, result.prediction().orElseThrow().model());
        assertEquals(1, result.ranked().size());
        assertEquals("COMPLETED", result.termination());
    }

    @Test void holdoutRankCannotChangeWhichModelsReceiveTheBoundedProofBudget() {
        var first = model(input(0).multiply(input(0)).add(literal(1)));
        var second = model(input(0).multiply(input(0)).add(literal(2)));
        var a = ScientificConstraintSelection.select(search(List.of(rank(first, 0), rank(second, 1))), policy(200_000, 1));
        var b = ScientificConstraintSelection.select(search(List.of(rank(second, 0), rank(first, 1))), policy(200_000, 1));
        assertEquals(a.checks(), b.checks());
        assertEquals(a.work(), b.work());
        assertEquals(1, a.untestedModels());
        assertEquals("MODEL_LIMIT", a.termination());
    }

    @Test void collidingDisplayMetadataCannotChooseTheFormulaThatReceivesTheProof() {
        var positive = new EquationModel("collision", "same display", 1, 0, literal(1));
        var negative = new EquationModel("collision", "same display", 1, 0, literal(-1));
        var a = ScientificConstraintSelection.select(search(List.of(rank(positive, 0), rank(negative, 1))), policy(200_000, 1));
        var b = ScientificConstraintSelection.select(search(List.of(rank(negative, 0), rank(positive, 1))), policy(200_000, 1));
        assertEquals(a.checks(), b.checks());
        assertEquals(a.work(), b.work());
        assertEquals(positive, a.prediction().orElseThrow().model());
        assertEquals(positive, b.prediction().orElseThrow().model());
        assertEquals(1, a.untestedModels());
        assertEquals("MODEL_LIMIT", a.termination());
    }

    @Test void proofKeysDistinguishLiteralBitsAndOperatorStructure() {
        for (var pair : List.of(List.of(literal(0.0), literal(-0.0)),
                List.of(literal(1), literal(Math.nextUp(1.0))),
                List.of(input(0).add(literal(1)), input(0).multiply(literal(1))))) {
            var first = new EquationModel("collision", "same display", 1, 0, pair.getFirst());
            var second = new EquationModel("collision", "same display", 1, 0, pair.getLast());
            var a = ScientificConstraintSelection.select(search(List.of(rank(first, 0), rank(second, 1))), policy(200_000, 1));
            var b = ScientificConstraintSelection.select(search(List.of(rank(second, 0), rank(first, 1))), policy(200_000, 1));
            assertEquals(a.checks(), b.checks());
            assertEquals(a.work(), b.work());
            assertEquals(1, a.checks().size());
            assertEquals(1, a.untestedModels(), "distinct syntax must not share a proof group");
            assertEquals("MODEL_LIMIT", a.termination());
        }
    }

    @Test void identicalTreesWithDifferentMetadataShareOneProofAndAcceptEveryAlias() {
        var first = new EquationModel("first family", "z display", 1, 0, input(0).multiply(input(0)).add(literal(1)));
        var second = new EquationModel("second family", "a display", 7, 2, input(0).multiply(input(0)).add(literal(1)));
        var a = ScientificConstraintSelection.select(search(List.of(rank(first, 0), rank(second, 1))), policy(200_000, 1));
        var b = ScientificConstraintSelection.select(search(List.of(rank(second, 0), rank(first, 1))), policy(200_000, 1));
        assertEquals(2, a.checks().size());
        assertSame(a.checks().getFirst().constraints(), a.checks().getLast().constraints());
        assertSame(b.checks().getFirst().constraints(), b.checks().getLast().constraints());
        assertEquals(a.checks().getFirst().constraints(), b.checks().getFirst().constraints());
        assertEquals(a.work(), b.work());
        assertEquals(0, a.untestedModels());
        assertEquals("COMPLETED", a.termination());
        assertEquals(2, a.ranked().size());
        assertEquals(first, a.prediction().orElseThrow().model());
        assertEquals(second, b.prediction().orElseThrow().model());
    }

    @Test void opaquePredictorsAreRejectedWithoutEvaluatingOrExpandingTheirNamedTree() {
        var opaque = deepFormula().withDirectEvaluator(row -> { throw new AssertionError("opaque evaluator called"); }, 1);
        var first = new EquationModel("opaque", "same display", 1, 0, opaque);
        var second = new EquationModel("opaque", "same display", 1, 0,
                row -> { throw new AssertionError("opaque evaluator called"); });
        var a = ScientificConstraintSelection.select(search(List.of(rank(first, 0), rank(second, 1))), policy(200_000, 1));
        var b = ScientificConstraintSelection.select(search(List.of(rank(second, 0), rank(first, 1))), policy(200_000, 1));
        assertTrue(a.prediction().isEmpty());
        assertEquals(2, a.checks().size());
        assertSame(a.checks().getFirst().constraints(), a.checks().getLast().constraints());
        assertEquals(ScientificFormulaConstraints.Status.UNSUPPORTED, a.checks().getFirst().constraints().status());
        assertEquals("OPAQUE_PREDICTOR", a.checks().getFirst().constraints().reason());
        assertEquals(a.work(), b.work());
        assertEquals(0, a.untestedModels());
        assertEquals("COMPLETED", a.termination());
    }

    @Test void boundedKeyPreparationNeverTraversesAnUnboundedTreeOrAdmitsAPartialRankedPrefix() {
        var deep = new EquationModel("deep", "short display", 1, 0, deepFormula());
        var safe = model(literal(1));
        var a = ScientificConstraintSelection.select(search(List.of(rank(safe, 0), rank(deep, 1))), policy(200_000, 1));
        var b = ScientificConstraintSelection.select(search(List.of(rank(deep, 0), rank(safe, 1))), policy(200_000, 1));
        assertEquals("EXPRESSION_DEPTH", a.termination());
        assertEquals("EXPRESSION_DEPTH", b.termination());
        assertTrue(a.checks().isEmpty());
        assertTrue(b.checks().isEmpty());
        assertEquals(2, a.untestedModels());
        assertTrue(a.prediction().isEmpty());
        var tiny = ScientificConstraintSelection.select(search(List.of(rank(deep, 0))), policy(1, 1));
        assertEquals("WORK_LIMIT", tiny.termination());
        assertTrue(tiny.work() <= 1);
        assertTrue(tiny.prediction().isEmpty());
        var limitedPolicy = new ScientificConstraintSelection.Policy(policy(200_000, 1).box(),
                policy(200_000, 1).requirements(), 4, 1, new IterationLimits(200_000, 8, 10_000));
        var limited = ScientificConstraintSelection.select(search(List.of(rank(safe, 0))), limitedPolicy);
        assertEquals("TERM_LIMIT", limited.termination());
        assertTrue(limited.checks().isEmpty());
    }

    @Test void duplicateKeyScratchCannotMakeTightCellBudgetDependOnRank() {
        var formula = input(0);
        for (int i = 0; i < 30; i++) formula = formula.sin();
        var first = new EquationModel("first", "first display", 1, 0, formula);
        var duplicate = new EquationModel("second", "second display", 1, 0, formula);
        var safe = model(literal(1));
        var normal = policy(200_000, 1);
        var tight = new ScientificConstraintSelection.Policy(normal.box(), normal.requirements(),
                4, 1, new IterationLimits(200_000, 380, 10_000));
        var a = ScientificConstraintSelection.select(search(List.of(rank(first, 0), rank(duplicate, 1), rank(safe, 2))), tight);
        var b = ScientificConstraintSelection.select(search(List.of(rank(safe, 0), rank(duplicate, 1), rank(first, 2))), tight);
        assertEquals("TERM_LIMIT", a.termination());
        assertEquals(a.termination(), b.termination());
        assertTrue(a.checks().isEmpty());
        assertTrue(b.checks().isEmpty());
        assertTrue(a.prediction().isEmpty());
        assertTrue(b.prediction().isEmpty());
        assertEquals(3, a.untestedModels());
        assertEquals(3, b.untestedModels());
    }

    @Test void exhaustedAndUnsupportedChecksNeverBecomeAcceptedPredictions() {
        var impossible = ScientificConstraintSelection.select(search(List.of(rank(model(input(0).sin()), 0))), policy(200_000, 8));
        assertTrue(impossible.prediction().isEmpty());
        assertEquals(ScientificFormulaConstraints.Status.UNSUPPORTED, impossible.checks().getFirst().constraints().status());
        var limited = ScientificConstraintSelection.select(search(List.of(rank(model(input(0).multiply(input(0))), 0))), policy(1, 8));
        assertTrue(limited.prediction().isEmpty());
        assertTrue(limited.work() <= 1);
    }

    private static ScientificConstraintSelection.Policy policy(long work, int models) {
        return new ScientificConstraintSelection.Policy(List.of(new BernsteinPositivity.Interval(ExactRational.NEGATIVE_ONE,
                ExactRational.ONE)), new ScientificFormulaConstraints.Requirements(true, List.of()),
                4, models, new IterationLimits(work, 20_000, 10_000));
    }
    private static EquationModel model(ScientificFormula formula) {
        return new EquationModel("test", formula.expression(), formula.boundedOperationCount() + 1, 0, formula);
    }
    private static ScientificFormula deepFormula() {
        var formula = input(0);
        for (int i = 0; i < 20_000; i++) formula = formula.sin();
        return formula;
    }
    private static RankedEquation rank(EquationModel model, double error) { return new RankedEquation(model, error, error, error); }
    private static EquationSearchResult search(List<RankedEquation> ranked) {
        return new EquationSearchResult(1, 30, 10, 10, ranked, Optional.empty(), Optional.empty());
    }
}
