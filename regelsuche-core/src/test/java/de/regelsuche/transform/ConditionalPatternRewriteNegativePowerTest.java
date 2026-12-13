package de.regelsuche.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConditionalPatternRewriteNegativePowerTest {
    private static final PatternExpr X = PatternExpr.var("X");
    private final ExpressionParser parser = new ExpressionParser();

    @Test
    void anExactNegativePowerCannotCrossAnOpenRationalBoundary() {
        var range = RuleValueRange.greaterThan(ExactRational.parse("1/2"));
        var rule = new ConditionalPatternRewriteRule("guarded-identity", X, X, range.requirements(X));
        assertFalse(range.contains(ExactRational.parse("1/2")));
        assertFalse(rule.matches(parser.parseTerm("2^(-1)")));
    }

    @Test
    void anExactNegativePowerDischargesAClosedRationalBoundary() {
        var range = RuleValueRange.atLeast(ExactRational.parse("1/2"));
        var rule = new ConditionalPatternRewriteRule("guarded-identity", X, X, range.requirements(X));
        assertTrue(rule.matches(parser.parseTerm("2^(-1)")));
        assertEquals(List.of(), rule.assumptions(parser.parseTerm("2^(-1)")));
    }

    @Test
    void anExactNegativePowerCannotHideAnUndefinedDivision() {
        var rule = new ConditionalPatternRewriteRule("subtract-self",
            PatternExpr.op(BinaryOperator.SUB, X, X), PatternExpr.num(0), List.of());
        var input = parser.parseTerm("1/(2^(-1)-1/2) - 1/(2^(-1)-1/2)");
        assertFalse(rule.matches(input));
        assertThrows(IllegalArgumentException.class, () -> rule.apply(input));
    }

    @Test
    void reciprocalPowersPreserveNegativeBasesAndNestedRationalValues() {
        var positive = new ConditionalPatternRewriteRule("positive", X, X,
            RuleValueRange.greaterThan(0).requirements(X));
        assertFalse(positive.matches(parser.parseTerm("(-1/2)^(-3)")));
        for (String value : List.of("(-1/2)^(-2)", "(2^(-1))^(-1)", "2^(-3)")) {
            assertTrue(positive.matches(parser.parseTerm(value)), value);
            assertEquals(List.of(), positive.assumptions(parser.parseTerm(value)), value);
        }
        var singleton = new ConditionalPatternRewriteRule("singleton", X, X,
            RuleValueRange.closed(ExactRational.parse("1/8"), ExactRational.parse("1/8")).requirements(X));
        assertTrue(singleton.matches(parser.parseTerm("2^(-3)")));
        assertEquals(List.of(), singleton.assumptions(parser.parseTerm("2^(-3)")));
    }

    @Test
    void zeroNonpositiveIntegralPowersRejectSourceGuardAndTargetWithoutArithmeticFailure() {
        var identity = new ConditionalPatternRewriteRule("identity", X, X, List.of());
        for (String value : List.of("0^(-1)", "0^0", "(2-2)^(-2)", "0^(1-1)")) {
            var input = parser.parseTerm(value);
            assertFalse(identity.matches(input), value);
            assertEquals(List.of(), identity.assumptions(input), value);
            assertThrows(IllegalArgumentException.class, () -> identity.apply(input), value);
        }
        var zeroPower = PatternExpr.op(BinaryOperator.POW, PatternExpr.num(0), X);
        var guarded = new ConditionalPatternRewriteRule("guarded", X, X,
            List.of(new RequiredAssumptionTemplate(Assumption.Kind.REAL, zeroPower)));
        var target = new ConditionalPatternRewriteRule("invalid-target", X, zeroPower, List.of());
        for (String value : List.of("-1", "0")) {
            assertFalse(guarded.matches(parser.parseTerm(value)), value);
            assertFalse(target.matches(parser.parseTerm(value)), value);
        }
    }

    @Test
    void oversizedNegativeIntegralPowersRemainUndecidedWithinExistingFoldingBounds() {
        var rule = new ConditionalPatternRewriteRule("bounded", X, X,
            RuleValueRange.greaterThan(0).requirements(X));
        var input = parser.parseTerm("2^(-2147483648)");
        assertTrue(rule.matches(input));
        assertEquals(2, rule.assumptions(input).size());
    }
}
