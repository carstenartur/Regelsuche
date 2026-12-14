package de.regelsuche.transform;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.knowledge.RuleInventoryFingerprint;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.retention.RetainedGraph;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ConditionalPatternRewriteRuleTest {
    private static final PatternExpr X = PatternExpr.var("X");
    private static final PatternExpr Y = PatternExpr.var("Y");
    private final ExpressionParser parser = new ExpressionParser();

    @Test
    void zeroDenominatorsRejectMatchesAndDirectApplication() {
        var rule = cancellation(List.of());
        Expr zero = parser.parseTerm("0 / 0");

        assertFalse(rule.matches(zero));
        assertThrows(IllegalArgumentException.class, () -> rule.apply(zero));
        assertEquals(List.of(), rule.assumptions(zero));
        assertEquals(List.of(RequiredAssumptionTemplate.nonZero(X)),
            rule.requiredAssumptions());
    }

    @ParameterizedTest
    @MethodSource("numericGuards")
    void exactNumericGuardsAreDischargedOrRejectTheApplication(
            Assumption.Kind kind, String value, boolean accepted) {
        var rule = removeZero(List.of(new RequiredAssumptionTemplate(kind, X)));
        Expr input = parser.parseTerm("(" + value + ") + 0");

        assertEquals(accepted, rule.matches(input));
        if (accepted) {
            assertEquals(parser.parseTerm(value), rule.apply(input));
            assertEquals(List.of(), rule.assumptions(input));
        } else {
            assertThrows(IllegalArgumentException.class, () -> rule.apply(input));
        }
    }

    private static Stream<Arguments> numericGuards() {
        return Stream.of(
            Arguments.of(Assumption.Kind.NON_ZERO, "1 / 3", true),
            Arguments.of(Assumption.Kind.NON_ZERO, "0.1 + 0.2 - 0.3", false),
            Arguments.of(Assumption.Kind.POSITIVE, "2 / 3 - 1 / 2", true),
            Arguments.of(Assumption.Kind.POSITIVE, "-1 / 3", false),
            Arguments.of(Assumption.Kind.POSITIVE, "1 / -3", false),
            Arguments.of(Assumption.Kind.POSITIVE, "-1 / -3", true),
            Arguments.of(Assumption.Kind.POSITIVE, "0", false),
            Arguments.of(Assumption.Kind.NON_NEGATIVE, "0", true),
            Arguments.of(Assumption.Kind.NON_NEGATIVE, "-1 / 3", false),
            Arguments.of(Assumption.Kind.NON_NEGATIVE, "(-1 / 3) + 1 / 4", false),
            Arguments.of(Assumption.Kind.NON_ZERO, "(-1 / 3) + 1 / 3", false),
            Arguments.of(Assumption.Kind.INTEGER, "6 / 3", true),
            Arguments.of(Assumption.Kind.INTEGER, "1 / 3", false),
            Arguments.of(Assumption.Kind.NATURAL, "0", true),
            Arguments.of(Assumption.Kind.NATURAL, "-1", false),
            Arguments.of(Assumption.Kind.NATURAL, "1 / 2", false),
            Arguments.of(Assumption.Kind.INVERTIBLE, "-1 / 3", true),
            Arguments.of(Assumption.Kind.INVERTIBLE, "0", false),
            Arguments.of(Assumption.Kind.REAL, "1 / 3", true),
            Arguments.of(Assumption.Kind.RATIONAL, "1 / 3", true));
    }

    @Test
    void rationalComparisonTemplatesUseExactArithmetic() {
        var difference = PatternExpr.op(BinaryOperator.SUB, X,
            PatternExpr.op(BinaryOperator.DIV, PatternExpr.num(1), PatternExpr.num(3)));
        var rule = removeZero(List.of(RequiredAssumptionTemplate.positive(difference)));

        assertTrue(rule.matches(parser.parseTerm("(1 / 2) + 0")));
        assertEquals(List.of(), rule.assumptions(parser.parseTerm("(1 / 2) + 0")));
        assertFalse(rule.matches(parser.parseTerm("(1 / 4) + 0")));
        assertThrows(IllegalArgumentException.class,
            () -> rule.apply(parser.parseTerm("(1 / 3) + 0")));
    }

    @Test
    void unresolvedSymbolicConditionsSurviveBothConsumerCallOrders() {
        var rule = removeZero(List.of(RequiredAssumptionTemplate.positive(X)));
        Expr input = parser.parseTerm("a + 0");

        assertEquals(List.of(Assumption.positive("a")), rule.assumptions(input));
        assertEquals(parser.parseTerm("a"), rule.apply(input));
        assertTrue(rule.matches(input));
        assertEquals(parser.parseTerm("a"), rule.apply(input));
        assertEquals(List.of(Assumption.positive("a")), rule.assumptions(input));
    }

    @Test
    void explicitAndInferredConditionsAreMergedAndDeduplicated() {
        var rule = new ConditionalPatternRewriteRule("guarded-factor-cancel",
            PatternExpr.op(BinaryOperator.DIV,
                PatternExpr.op(BinaryOperator.MUL, X, Y), X), Y,
            List.of(RequiredAssumptionTemplate.positive(Y),
                RequiredAssumptionTemplate.nonZero(X), RequiredAssumptionTemplate.nonZero(X)),
            RewriteKind.SIMPLIFY, false, -3, true);

        assertEquals(List.of(RequiredAssumptionTemplate.positive(Y),
            RequiredAssumptionTemplate.nonZero(X)), rule.requiredAssumptions());
        assertEquals(List.of(Assumption.positive("b"), Assumption.nonZero("a")),
            rule.assumptions(parser.parseTerm("(a * b) / a")));
        assertEquals(List.of(Assumption.positive("b")),
            rule.assumptions(parser.parseTerm("(2 * b) / 2")));
        assertFalse(rule.matches(parser.parseTerm("(0 * b) / 0")));
        assertFalse(rule.matches(parser.parseTerm("(2 * -3) / 2")));
    }

    @Test
    void targetDenominatorsAlsoConstrainAnInverseDirection() {
        var rule = new ConditionalPatternRewriteRule("expand-cancel", X,
            PatternExpr.op(BinaryOperator.DIV,
                PatternExpr.op(BinaryOperator.MUL, X, X), X), List.of(),
            RewriteKind.EXPAND, true, 4, true);

        assertEquals(List.of(RequiredAssumptionTemplate.nonZero(X)),
            rule.requiredAssumptions());
        assertFalse(rule.matches(parser.parseTerm("0")));
        assertThrows(IllegalArgumentException.class, () -> rule.apply(parser.parseTerm("0")));
        assertEquals(List.of(Assumption.nonZero("a")), rule.assumptions(parser.parseTerm("a")));
        assertEquals(parser.parseTerm("(a * a) / a"), rule.apply(parser.parseTerm("a")));
    }

    @Test
    void sharedDenominatorInferenceIncludesBothSidesAndFunctionArguments() {
        var target = PatternExpr.fn("f", PatternExpr.op(BinaryOperator.DIV,
            PatternExpr.num(1), PatternExpr.op(BinaryOperator.MUL, X,
                PatternExpr.op(BinaryOperator.POW, Y, PatternExpr.num(2)))));

        assertEquals(List.of(RequiredAssumptionTemplate.nonZero(X),
            RequiredAssumptionTemplate.nonZero(Y)),
            RewriteApplicabilitySchema.inferNonZeroDenominatorAssumptions(X, target));
    }

    @Test
    void unboundReplacementAndConditionPlaceholdersFailAtConstruction() {
        assertThrows(IllegalArgumentException.class,
            () -> new ConditionalPatternRewriteRule("unbound-target", X,
                PatternExpr.fn("f", Y), List.of()));
        assertThrows(IllegalArgumentException.class,
            () -> new ConditionalPatternRewriteRule("unbound-condition", X, X,
                List.of(RequiredAssumptionTemplate.positive(PatternExpr.fn("f", Y)))));
        assertThrows(IllegalArgumentException.class,
            () -> new ConditionalPatternRewriteRule("invalid-inverse", PatternExpr.num(1),
                PatternExpr.op(BinaryOperator.DIV, X, X), List.of()));
        assertThrows(IllegalArgumentException.class,
            () -> new ConditionalPatternRewriteRule("literal-is-not-a-binding",
                PatternExpr.variable("X"), X, List.of()));
    }

    @Test
    void literalZeroDenominatorsFailAtConstruction() {
        assertThrows(IllegalArgumentException.class,
            () -> new ConditionalPatternRewriteRule("zero-target", X,
                PatternExpr.op(BinaryOperator.DIV, X, PatternExpr.num(0)), List.of()));
    }

    @Test
    void guardExpressionDenominatorsArePartOfTheApplicabilityContract() {
        var reciprocal = PatternExpr.op(BinaryOperator.DIV, PatternExpr.num(1), X);
        var rule = removeZero(List.of(RequiredAssumptionTemplate.positive(reciprocal)));

        assertEquals(List.of(RequiredAssumptionTemplate.positive(reciprocal),
            RequiredAssumptionTemplate.nonZero(X)), rule.applicabilitySchema().requiredAssumptions());
        assertEquals(List.of(Assumption.positive("1 / a"), Assumption.nonZero("a")),
            rule.assumptions(parser.parseTerm("a + 0")));
        assertFalse(rule.matches(parser.parseTerm("0 + 0")));
        assertThrows(IllegalArgumentException.class, () -> rule.apply(parser.parseTerm("0 + 0")));
    }

    @Test
    void literalZeroDenominatorsInsideGuardsFailAtConstruction() {
        assertThrows(IllegalArgumentException.class,
            () -> removeZero(List.of(RequiredAssumptionTemplate.positive(
                PatternExpr.op(BinaryOperator.DIV, X, PatternExpr.num(0))))));
    }

    @Test
    void knownUndefinedDivisionsInsideBindingsCannotBecomeResidualConditions() {
        var rule = removeZero(List.of(new RequiredAssumptionTemplate(Assumption.Kind.REAL, X)));
        for (String value : List.of("1 / 0", "1 / (2 - 2)", "sqrt(1 / 0)")) {
            Expr input = parser.parseTerm("(" + value + ") + 0");
            assertFalse(rule.matches(input), value);
            assertThrows(IllegalArgumentException.class, () -> rule.apply(input), value);
        }
    }

    @Test
    void wildcardBindingsWithKnownZeroDenominatorsAreRejectedWithoutExplicitGuards() {
        var rule = removeZero(List.of());
        Expr input = parser.parseTerm("(1 / (3 - 3)) + 0");

        assertFalse(rule.matches(input));
        assertThrows(IllegalArgumentException.class, () -> rule.apply(input));
    }

    @Test
    void canonicalizationCannotDischargeAConditionByAssumingSymbolicDivisionDefined() {
        var ratio = PatternExpr.op(BinaryOperator.DIV, X, X);
        var rule = removeZero(List.of(RequiredAssumptionTemplate.positive(ratio)));

        assertEquals(List.of(Assumption.positive("a / a"), Assumption.nonZero("a")),
            rule.assumptions(parser.parseTerm("a + 0")));

        var difference = PatternExpr.op(BinaryOperator.SUB, X, X);
        var partial = removeZero(List.of(RequiredAssumptionTemplate.nonNegative(difference)));
        assertEquals(List.of(Assumption.nonNegative("1 / a - 1 / a")),
            partial.assumptions(parser.parseTerm("(1 / a) + 0")));
    }

    @Test
    void failedOrDifferentMatchesCannotReuseOldBindings() {
        var rule = removeZero(List.of(RequiredAssumptionTemplate.positive(X)));
        Expr first = parser.parseTerm("a + 0");
        Expr second = parser.parseTerm("b + 0");
        Expr invalid = parser.parseTerm("-1 + 0");

        assertTrue(rule.matches(first));
        assertEquals(parser.parseTerm("b"), rule.apply(second));
        assertEquals(List.of(Assumption.positive("b")), rule.assumptions(second));
        assertFalse(rule.matches(invalid));
        assertThrows(IllegalArgumentException.class, () -> rule.apply(invalid));
        assertThrows(IllegalArgumentException.class,
            () -> rule.apply(parser.parseTerm("b * 1")));
    }

    @Test
    void preparedApplicationsAreIsolatedAcrossThreads() throws Exception {
        var rule = removeZero(List.of(RequiredAssumptionTemplate.positive(X)));
        var matched = new CountDownLatch(2);
        var apply = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> prepareThenApply(rule, "a", matched, apply));
            var second = executor.submit(() -> prepareThenApply(rule, "b", matched, apply));
            assertTrue(matched.await(5, TimeUnit.SECONDS));
            apply.countDown();
            assertEquals(List.of(Assumption.positive("a")), first.get(5, TimeUnit.SECONDS));
            assertEquals(List.of(Assumption.positive("b")), second.get(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void applicabilitySchemaRetainsTheOuterExecutorAndCompleteConditions() {
        var rule = cancellation(List.of(RequiredAssumptionTemplate.positive(X)));
        var schema = rule.applicabilitySchema();

        assertSame(rule, schema.executor());
        assertEquals(rule.source(), schema.pattern());
        assertEquals(rule.requiredAssumptions(), schema.requiredAssumptions());
        assertEquals(RecognitionProfile.exact(), schema.recognitionProfile());
        assertEquals(RewriteApplicabilitySchema.CoverageStatus.EXPLICIT_CUSTOM_SCHEMA,
            RewriteApplicabilitySchema.coverageOf(rule).status());
        assertTrue(schema.contentHash().matches("sha256:[0-9a-f]{64}"));
    }

    @Test
    void fingerprintsBindEveryConditionAndBothPatternsWithoutSchemaRecursion() {
        var positive = removeZero(List.of(RequiredAssumptionTemplate.positive(X)));
        var nonNegative = removeZero(List.of(RequiredAssumptionTemplate.nonNegative(X)));
        var otherExpression = removeZero(List.of(RequiredAssumptionTemplate.positive(
            PatternExpr.op(BinaryOperator.ADD, X, PatternExpr.num(1)))));
        var otherSource = new ConditionalPatternRewriteRule(positive.id(),
            PatternExpr.op(BinaryOperator.SUB, X, PatternExpr.num(0)), X,
            positive.requiredAssumptions());
        var otherTarget = new ConditionalPatternRewriteRule(positive.id(),
            positive.source(), PatternExpr.op(BinaryOperator.MUL, X, PatternExpr.num(1)),
            positive.requiredAssumptions());

        for (var different : List.of(nonNegative, otherExpression, otherSource, otherTarget)) {
            assertNotEquals(RuleInventoryFingerprint.ruleContentHash(positive),
                RuleInventoryFingerprint.ruleContentHash(different));
            assertNotEquals(RuleInventoryFingerprint.contentHash(List.of(positive)),
                RuleInventoryFingerprint.contentHash(List.of(different)));
            assertNotEquals(positive.applicabilitySchema().contentHash(),
                different.applicabilitySchema().contentHash());
        }
        assertEquals(RuleInventoryFingerprint.ruleContentHash(positive),
            RuleInventoryFingerprint.ruleContentHash(
                removeZero(List.of(RequiredAssumptionTemplate.positive(X)))));
    }

    @Test
    void requirementOrderDoesNotChangeTheInventoryFingerprint() {
        var first = removeZero(List.of(RequiredAssumptionTemplate.positive(X),
            RequiredAssumptionTemplate.nonZero(X)));
        var reordered = removeZero(List.of(RequiredAssumptionTemplate.nonZero(X),
            RequiredAssumptionTemplate.positive(X)));

        assertEquals(RuleInventoryFingerprint.ruleContentHash(first),
            RuleInventoryFingerprint.ruleContentHash(reordered));
        assertEquals(first.applicabilitySchema().contentHash(), reordered.applicabilitySchema().contentHash());
    }

    @Test
    void requirementsAreImmutableAndTheirOwnedGraphIsMeasurable() {
        var requirements = new ArrayList<>(List.of(RequiredAssumptionTemplate.positive(
            PatternExpr.fn("conditionOnlyFunction", X))));
        var rule = removeZero(requirements);
        requirements.clear();

        assertTrue(rule.mayEmitAssumptions());
        assertEquals(1, rule.requiredAssumptions().size());
        assertThrows(UnsupportedOperationException.class, () -> rule.requiredAssumptions().clear());
        var measured = assertDoesNotThrow(() -> RetainedGraph.measure(rule));
        assertTrue(measured.retained().characters() >= "conditionOnlyFunction".length());
        assertTrue(rule.matches(parser.parseTerm("a + 0")));
        assertDoesNotThrow(() -> RetainedGraph.measure(rule));
        assertDoesNotThrow(() -> RetainedGraph.measure(rule.requiredAssumptions()));
    }

    private List<Assumption> prepareThenApply(ConditionalPatternRewriteRule rule, String symbol,
            CountDownLatch matched, CountDownLatch apply) throws Exception {
        Expr input = parser.parseTerm(symbol + " + 0");
        assertTrue(rule.matches(input));
        matched.countDown();
        assertTrue(apply.await(5, TimeUnit.SECONDS));
        assertEquals(parser.parseTerm(symbol), rule.apply(input));
        return rule.assumptions(input);
    }

    private static ConditionalPatternRewriteRule cancellation(List<RequiredAssumptionTemplate> requirements) {
        return new ConditionalPatternRewriteRule("cancel-self",
            PatternExpr.op(BinaryOperator.DIV, X, X), PatternExpr.num(1), requirements);
    }

    private static ConditionalPatternRewriteRule removeZero(List<RequiredAssumptionTemplate> requirements) {
        return new ConditionalPatternRewriteRule("remove-zero",
            PatternExpr.op(BinaryOperator.ADD, X, PatternExpr.num(0)), X, requirements);
    }
}
