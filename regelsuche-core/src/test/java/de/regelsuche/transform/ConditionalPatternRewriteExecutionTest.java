package de.regelsuche.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.parse.ExpressionParser;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConditionalPatternRewriteExecutionTest {
    @Test
    void astAndPreparedConsumersRetainSymbolicConditions() {
        var rule = squareRoot(true);
        for (TransformationEngine engine : List.of(new AstRewriteTransformationEngine(List.of(rule)),
                new PreparedAstRewriteTransformationEngine(List.of(rule)),
                new PreparedAstRewriteTransformationEngine(List.of(rule)).withRuleIndex())) {
            var transformations = engine.transform("sqrt(a^2)");
            assertEquals(1, transformations.size());
            assertEquals("a", transformations.getFirst().transformedExpression());
            assertEquals(List.of("a >= 0"), transformations.getFirst().assumptions());
            assertEquals(List.of(), engine.transform("sqrt((-2)^2)"));
            var numeric = engine.transform("sqrt(2^2)");
            assertEquals(1, numeric.size());
            assertEquals("2", numeric.getFirst().transformedExpression());
            assertEquals(List.of(), numeric.getFirst().assumptions());
        }
    }

    @Test
    void preparedAstTransportRetainsConditions() {
        var engine = new PreparedAstRewriteTransformationEngine(List.of(squareRoot(true)));
        var transformations = engine.transformPreparedStructurally(
            new ExpressionParser().parseTerm("sqrt(a^2)")).transformations();

        assertEquals(1, transformations.size());
        assertEquals(List.of("a >= 0"), transformations.getFirst().assumptions());
        var transport = engine.astTransport();
        var steps = transport.generate(new ExpressionParser().parseTerm("sqrt(a^2)"));
        assertEquals(1, steps.size());
        assertEquals(List.of("a >= 0"), steps.getFirst().assumptions());
        assertFalse(transport.hasBoundedExecutionInventory());
    }

    @Test
    void nativeCursorRejectsConditionalRulesBeforeEnumeration() {
        var engine = new PreparedAstRewriteTransformationEngine(List.of(squareRoot(true)));

        assertThrows(IllegalArgumentException.class, () -> engine.openCursor("sqrt(a^2)"));
        assertThrows(IllegalArgumentException.class, () -> engine.openResumableCursor("sqrt(a^2)", 32));
    }

    @Test
    void unverifiedRuleMetadataCannotBecomeConstructionEquivalence() {
        var rule = squareRoot(false);
        var transformation = new PreparedAstRewriteTransformationEngine(List.of(rule))
            .transform("sqrt(2^2)").getFirst();

        assertFalse(transformation.equivalencePreservingByConstruction());
        assertEquals(RewriteApplicabilitySchema.CoverageStatus.OUTSIDE_SAFE_PROFILE_NOT_EQUIVALENCE_PRESERVING,
            RewriteApplicabilitySchema.coverageOf(rule).status());
    }

    private static ConditionalPatternRewriteRule squareRoot(boolean equivalent) {
        var x = PatternExpr.var("X");
        return new ConditionalPatternRewriteRule("nonnegative-square-root",
            PatternExpr.fn("sqrt", PatternExpr.op(BinaryOperator.POW, x, PatternExpr.num(2))), x,
            List.of(RequiredAssumptionTemplate.nonNegative(x)), RewriteKind.SIMPLIFY, false, -3, equivalent);
    }
}
