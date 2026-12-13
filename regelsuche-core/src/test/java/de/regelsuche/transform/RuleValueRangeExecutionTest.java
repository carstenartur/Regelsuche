package de.regelsuche.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class RuleValueRangeExecutionTest {
    @Test
    void exactMixedBoundsAreEnforcedByAnOrdinaryJavaRule() {
        PatternExpr x = PatternExpr.var("x");
        var range = RuleValueRange.closedOpen(
            new ExactRational(BigInteger.ONE, BigInteger.valueOf(3)), ExactRational.integer(1));
        var rule = new ConditionalPatternRewriteRule("bounded_identity",
            PatternExpr.op(BinaryOperator.ADD, x, PatternExpr.num(0)), x, range.requirements(x));
        var parser = new ExpressionParser();
        assertTrue(rule.matches(parser.parseTerm("(1/3) + 0")));
        assertTrue(rule.matches(parser.parseTerm("(2/3) + 0")));
        assertFalse(rule.matches(parser.parseTerm("0.333333333333333333333333333333 + 0")));
        assertFalse(rule.matches(parser.parseTerm("1 + 0")));
        assertEquals(parser.parseTerm("1/3"), rule.apply(parser.parseTerm("(1/3) + 0")));
        assertTrue(rule.assumptions(parser.parseTerm("(1/3) + 0")).isEmpty());
        var residual = rule.assumptions(parser.parseTerm("a + 0"));
        assertEquals(3, residual.size());
        assertTrue(residual.stream().anyMatch(a -> a.kind() == Assumption.Kind.REAL));
        assertTrue(residual.stream().anyMatch(a -> a.kind() == Assumption.Kind.NON_NEGATIVE));
        assertTrue(residual.stream().anyMatch(a -> a.kind() == Assumption.Kind.POSITIVE));
    }

    @Test
    void singletonAndOneSidedRangesEnforceTheirBoundaryKinds() {
        PatternExpr x = PatternExpr.var("x");
        PatternExpr source = PatternExpr.op(BinaryOperator.ADD, x, PatternExpr.num(0));
        var singleton = new ConditionalPatternRewriteRule("singleton", source, x, RuleValueRange.closed(2, 2).requirements(x));
        var positive = new ConditionalPatternRewriteRule("positive", source, x, RuleValueRange.greaterThan(0).requirements(x));
        var parser = new ExpressionParser();
        assertTrue(singleton.matches(parser.parseTerm("2 + 0")));
        assertFalse(singleton.matches(parser.parseTerm("3 + 0")));
        assertFalse(positive.matches(parser.parseTerm("0 + 0")));
        assertTrue(positive.matches(parser.parseTerm("(1/1000000) + 0")));
    }
}
