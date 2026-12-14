package de.regelsuche.egraph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.transform.ConditionalPatternRewriteRule;
import de.regelsuche.transform.PatternExpr;
import de.regelsuche.transform.RequiredAssumptionTemplate;
import de.regelsuche.transform.RewriteKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConditionalPatternRewriteSaturationTest {
    private final ExpressionParser parser = new ExpressionParser();

    @Test
    void unresolvedConditionsNeverCreateUnconditionalEqualityClasses() {
        var graph = new EGraph();
        var input = parser.parseTerm("sqrt(a^2)");
        var root = graph.addExpression(input);
        var target = graph.addExpression(parser.parseTerm("a"));
        var rule = squareRoot(true);
        var result = new EqualitySaturation(List.of(rule)).saturate(graph, root, node -> 1);

        assertEquals(input, result.expression());
        assertFalse(graph.areEquivalent(root, target));
        assertTrue(result.diagnostics().count(SaturationDiagnostics.Outcome.UNRESOLVED_CONDITIONS) > 0);
        assertEquals(List.of(rule.id()), result.diagnostics().referenceBridgeRules());
        assertEquals(0, result.diagnostics().count(SaturationDiagnostics.Outcome.RULE_FAILURE));
    }

    @Test
    void exactNumericDischargeAllowsTheGenericPathToRewrite() {
        var graph = new EGraph();
        var root = graph.addExpression(parser.parseTerm("sqrt((1 / 3)^2)"));
        var target = graph.addExpression(parser.parseTerm("1 / 3"));
        var rule = squareRoot(true);
        var result = new EqualitySaturation(List.of(rule)).saturate(graph, root, node -> 1);

        assertEquals(parser.parseTerm("1 / 3"), result.expression());
        assertTrue(graph.areEquivalent(root, target));
        assertTrue(result.stats().appliedRules().containsKey(rule.id()));
        assertEquals(List.of(rule.id()), result.diagnostics().referenceBridgeRules());
    }

    @Test
    void falseNumericConditionsCannotBeBypassedByNativePatternMatching() {
        var graph = new EGraph();
        var input = parser.parseTerm("sqrt((-2)^2)");
        var root = graph.addExpression(input);
        var target = graph.addExpression(parser.parseTerm("-2"));
        var rule = squareRoot(true);
        var result = new EqualitySaturation(List.of(rule)).saturate(graph, root, node -> 1);

        assertEquals(input, result.expression());
        assertFalse(graph.areEquivalent(root, target));
        assertFalse(result.stats().appliedRules().containsKey(rule.id()));
        assertEquals(0, result.diagnostics().count(SaturationDiagnostics.Outcome.RULE_FAILURE));
    }

    @Test
    void unverifiedConditionalRulesCannotGrantEquivalenceAfterNumericDischarge() {
        var graph = new EGraph();
        var input = parser.parseTerm("sqrt(2^2)");
        var root = graph.addExpression(input);
        var target = graph.addExpression(parser.parseTerm("2"));
        var rule = squareRoot(false);
        var result = new EqualitySaturation(List.of(rule)).saturate(graph, root, node -> 1);

        assertEquals(input, result.expression());
        assertFalse(graph.areEquivalent(root, target));
        assertTrue(result.diagnostics().count(SaturationDiagnostics.Outcome.NOT_EQUIVALENCE_PRESERVING) > 0);
        assertFalse(result.stats().appliedRules().containsKey(rule.id()));
    }

    private static ConditionalPatternRewriteRule squareRoot(boolean equivalent) {
        var x = PatternExpr.var("X");
        return new ConditionalPatternRewriteRule("nonnegative-square-root",
            PatternExpr.fn("sqrt", PatternExpr.op(BinaryOperator.POW, x, PatternExpr.num(2))), x,
            List.of(RequiredAssumptionTemplate.nonNegative(x)), RewriteKind.SIMPLIFY, false, -3, equivalent);
    }
}
