package de.regelsuche.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.rules.RationalRules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class CalcDerivationFormatterTest {
    private final CalcDerivationFormatter formatter = new CalcDerivationFormatter();
    private final AstRewriteTransformationEngine engine = new AstRewriteTransformationEngine();

    @Test
    void rendersTheActualOrderedAstEngineTransformations() {
        String initial = "(x + 0) * 1";
        Transformation first = rewrite(engine, initial, "ast_add_zero_right");
        Transformation second = rewrite(engine, first.transformedExpression(), "ast_multiply_one_right");

        String result = formatter.format(initial, List.of(
            new CalcDerivationFormatter.Step(initial, first),
            new CalcDerivationFormatter.Step(first.transformedExpression(), second)));

        assertEquals("""
            -- Regelsuche derivation (display only; not a Lean proof)
            calc
              (x + 0) * 1
                = x * 1
                  -- rule: "ast_add_zero_right"; primitives: ["ast_add_zero_right"]
                  -- status: equivalence-preserving by construction
                  -- residual assumptions: []
                = x
                  -- rule: "ast_multiply_one_right"; primitives: ["ast_multiply_one_right"]
                  -- status: equivalence-preserving by construction
                  -- residual assumptions: []
            -- accumulated conditions: []
            """, result);
    }

    @Test
    void acceptsWhitespaceAndRedundantParenthesesAtSourceBoundaries() {
        Transformation first = rewrite(engine, "(x + 0) * 1", "ast_add_zero_right");
        Transformation second = rewrite(engine, "x * 1", "ast_multiply_one_right");
        List<CalcDerivationFormatter.Step> steps = List.of(
            new CalcDerivationFormatter.Step("\t((x+0)*1)\n", first),
            new CalcDerivationFormatter.Step(" ( x*1 ) ", second));

        String result = formatter.format(" (x+ 0) * 1 ", steps);

        assertTrue(result.contains("\n  (x + 0) * 1\n"));
        assertTrue(result.contains("\n    = x\n"));
        assertEquals(result, formatter.format("(x + 0) * 1", steps));
    }

    @Test
    void rejectsAStepWhoseSourceDoesNotMatchTheInitialExpression() {
        Transformation rewrite = rewrite(engine, "y + 0", "ast_add_zero_right");

        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
            () -> formatter.format("x + 0", List.of(
                new CalcDerivationFormatter.Step("y + 0", rewrite))));

        assertTrue(failure.getMessage().contains("Step 1"));
        assertTrue(failure.getMessage().contains("source"));
    }

    @Test
    void rejectsAnAlgebraicallyEquivalentButStructurallyDifferentNextSource() {
        String initial = "(x + y) + 0";
        Transformation first = rewrite(engine, initial, "ast_add_zero_right");
        Transformation second = new Transformation("identity", "y + x");

        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
            () -> formatter.format(initial, List.of(
                new CalcDerivationFormatter.Step(initial, first),
                new CalcDerivationFormatter.Step("y + x", second))));

        assertTrue(failure.getMessage().contains("Step 2"));
    }

    @Test
    void rejectsReassociationAndPreservesGroupingInTheDisplay() {
        Transformation identity = new Transformation("identity", "x + (y + z)");

        assertThrows(IllegalArgumentException.class,
            () -> formatter.format("(x + y) + z", List.of(
                new CalcDerivationFormatter.Step("x + (y + z)", identity))));
        assertTrue(formatter.format("x + (y + z)", List.of())
            .contains("\n  x + (y + z)\n"));
    }

    @Test
    void accumulatesSymbolicConditionsEvenAfterAnUnconditionalFinalStep() {
        AstRewriteTransformationEngine rational = new AstRewriteTransformationEngine(
            List.of(new RationalRules.CancelCommonFactorRule()));
        String initial = "(x*a)/(x*b) + (y*c)/(y*d) + 0";
        Transformation first = rational.transform(initial).stream()
            .filter(item -> item.assumptions().contains("x != 0"))
            .findFirst().orElseThrow();
        Transformation second = rational.transform(first.transformedExpression()).stream()
            .filter(item -> item.assumptions().contains("y != 0"))
            .findFirst().orElseThrow();
        Transformation third = rewrite(engine, second.transformedExpression(), "ast_add_zero_right");

        String result = formatter.format(initial, List.of(
            new CalcDerivationFormatter.Step(initial, first),
            new CalcDerivationFormatter.Step(first.transformedExpression(), second),
            new CalcDerivationFormatter.Step(second.transformedExpression(), third)));

        assertTrue(result.contains("-- residual assumptions: [\"b != 0\", \"x != 0\"]"));
        assertTrue(result.contains("-- residual assumptions: [\"d != 0\", \"y != 0\"]"));
        assertTrue(result.endsWith("""
                  -- residual assumptions: []
            -- accumulated conditions: ["b != 0", "d != 0", "x != 0", "y != 0"]
            """));
    }

    @Test
    void reportsUnverifiedDeclarationsWithoutClaimingAFormalProof() {
        Transformation declared = new Transformation("Algebra.remove_zero", "x",
            RewriteKind.SIMPLIFY, false, -1, false, "declared:1", List.of());

        String result = formatter.format("x + 0", List.of(
            new CalcDerivationFormatter.Step("x + 0", declared)));

        assertTrue(result.startsWith("-- Regelsuche derivation (display only; not a Lean proof)\n"));
        assertTrue(result.contains("-- status: declared/unverified"));
        assertFalse(result.contains("equivalence-preserving by construction"));
        assertFalse(result.contains("formally proved"));
    }

    @Test
    void retainsOrderedAndRepeatedPrimitiveIdsForAComposedTransformation() {
        Transformation composed = new Transformation("program:cleanup", "x",
            RewriteKind.SIMPLIFY, false, -3, false, "cleanup:1", List.of(),
            "core", "PROJECT", List.of("remove_zero", "remove_zero", "remove_one"));

        String result = formatter.format("(x + 0 + 0) * 1", List.of(
            new CalcDerivationFormatter.Step("(x + 0 + 0) * 1", composed)));

        assertTrue(result.contains("-- rule: \"program:cleanup\"; "
            + "primitives: [\"remove_zero\", \"remove_zero\", \"remove_one\"]"));
    }

    @Test
    void escapesRuleAndPrimitiveLabelsSoTheyCannotInjectDisplayLines() {
        Transformation labelled = new Transformation("rule\"\nforged\t\r\u001b\\", "x",
            RewriteKind.SIMPLIFY, false, -1, false, "labelled:1", List.of(),
            "core", "PROJECT", List.of("primitive\u2028next\u202e\u0085\u007f"));

        String result = formatter.format("x + 0", List.of(
            new CalcDerivationFormatter.Step("x + 0", labelled)));

        assertTrue(result.contains("rule: \"rule\\\"\\nforged\\t\\r\\u001b\\\\\""));
        assertTrue(result.contains("primitives: [\"primitive\\u2028next\\u202e\\u0085\\u007f\"]"));
        assertEquals(8, result.lines().count());
        assertFalse(result.contains("\nforged"));
    }

    @Test
    void escapesUnsafeCharactersInResidualConditionsToo() {
        Transformation conditional = new Transformation("conditional", "x",
            RewriteKind.SIMPLIFY, false, -1, false, "conditional:1",
            List.of("x != 0\u2028injected\u001bcondition"));

        String result = formatter.format("x + 0", List.of(
            new CalcDerivationFormatter.Step("x + 0", conditional)));

        assertTrue(result.contains("\"x != 0\\u2028injected\\u001bcondition\""));
        assertFalse(result.contains("\u2028"));
        assertFalse(result.contains("\u001b"));
    }

    @Test
    void formatsZeroStepsAsAnIdentityDerivation() {
        assertEquals("""
            -- Regelsuche derivation (display only; not a Lean proof)
            calc
              x + 0
            -- identity derivation (0 steps)
            -- accumulated conditions: []
            """, formatter.format(" (( x + 0 )) ", List.of()));
    }

    @Test
    void rejectsMalformedInitialSourceAndTargetExpressions() {
        assertThrows(IllegalArgumentException.class, () -> formatter.format("x +", List.of()));
        assertThrows(IllegalArgumentException.class, () -> formatter.format(" ", List.of()));
        assertThrows(IllegalArgumentException.class, () -> formatter.format("x", List.of(
            new CalcDerivationFormatter.Step("x +", new Transformation("bad_source", "x")))));
        assertThrows(IllegalArgumentException.class, () -> formatter.format("x", List.of(
            new CalcDerivationFormatter.Step("x", new Transformation("bad_target", "x +")))));
    }

    @Test
    void rejectsNullArgumentsAndStepMembers() {
        Transformation identity = new Transformation("identity", "x");

        assertThrows(NullPointerException.class, () -> formatter.format(null, List.of()));
        assertThrows(NullPointerException.class, () -> formatter.format("x", null));
        assertThrows(NullPointerException.class, () -> formatter.format("x", Collections.singletonList(null)));
        assertThrows(NullPointerException.class, () -> new CalcDerivationFormatter.Step(null, identity));
        assertThrows(NullPointerException.class, () -> new CalcDerivationFormatter.Step("x", null));
    }

    @Test
    void rejectsAMismatchedSourceAlreadyBoundByTransformationProvenance() {
        Transformation composite = sourceBoundCleanup();

        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
            () -> formatter.format("y + 0", List.of(
                new CalcDerivationFormatter.Step("y + 0", composite))));

        assertTrue(failure.getMessage().contains("provenance"));
    }

    @Test
    void permitsWhitespaceDifferencesInSourceBoundProvenance() {
        Transformation composite = sourceBoundCleanup();

        String result = formatter.format("(x+0)", List.of(
            new CalcDerivationFormatter.Step(" x +0 ", composite)));

        assertTrue(result.contains("\n    = x\n"));
        assertTrue(result.contains("primitives: [\"ast_add_zero_right\"]"));
    }

    private Transformation sourceBoundCleanup() {
        Transformation primitive = rewrite(engine, "x + 0", "ast_add_zero_right");
        var provenance = new TransformationProvenance.Sequence("x + 0", List.of(primitive));
        return new Transformation("program:cleanup", "x", RewriteKind.SIMPLIFY,
            false, -1, true, "cleanup:bound", List.of(), "core", "PROJECT",
            new ArrayList<>(primitive.primitiveRuleIds()), provenance);
    }

    private static Transformation rewrite(AstRewriteTransformationEngine engine, String source, String rule) {
        return engine.transform(source).stream()
            .filter(item -> rule.equals(item.rule()))
            .findFirst().orElseThrow();
    }
}
