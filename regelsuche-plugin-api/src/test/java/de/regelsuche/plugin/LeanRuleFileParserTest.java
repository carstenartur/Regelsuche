package de.regelsuche.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class LeanRuleFileParserTest {
    private final RuleFileParser parser = new RuleFileParser();

    @Test
    void parsesTypedEquationWithNamedHypothesisAndNamespace() {
        var parsed = parse("""
            namespace Algebra
            @[simp]
            rule cancel_self (x : Real) (hx : x != 0) :
              x / x = 1
              priority: 4
            end Algebra
            """);
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        assertEquals(1, parsed.entries().size());
        var rule = (RuleFileParser.RuleDefinition) parsed.entries().getFirst();
        assertEquals("Algebra.cancel_self", rule.id());
        assertEquals("x / x", rule.pattern());
        assertEquals("1", rule.replace());
        assertEquals(4, rule.priority());
        assertTrue(rule.tags().contains("simp"));
    }

    @Test
    void acceptsGroupedRealParametersUnicodeAndInlineEquality() {
        var parsed = parse("""
            rule distribute (x y z : ℝ) : x * (y + z) = x*y + x*z
              direction: both
            """);
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        var rule = (RuleFileParser.RuleDefinition) parsed.entries().getFirst();
        assertEquals(RuleFileParser.RuleDirection.BOTH, rule.direction());
        assertEquals("x * (y + z)", rule.pattern());
    }

    @Test
    void preservesBothIntervalBoundsAsNamedHypotheses() {
        var parsed = parse("""
            rule bounded (x : Real) (lower : 0 ≤ x) (upper : x < 1) :
              x + 0 = x
            """);
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        assertEquals(1, parsed.entries().size());
    }

    @Test
    void reportsUnsupportedTypesDuplicateBindersAndUnclosedScopes() {
        for (String source : List.of(
                "rule bad (x : Nat) : x - x = 0",
                "rule bad (x : Real) (x : Real) : x = x",
                "namespace Algebra\nrule bad (x : Real) : x = x",
                "namespace Algebra\nend Different",
                "@[proved]\nrule bad (x : Real) : x = 0")) {
            assertTrue(parse(source).hasErrors(), source);
        }
    }

    @Test
    void preservesLegacyBlocksAlongsideTypedDeclarations() {
        var parsed = parse("""
            rule old:
              pattern: A + 0
              replace: A
            rule typed (x : Real) : x * 1 = x
            """);
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        assertEquals(2, parsed.entries().size());
    }

    @Test
    void repeatedFieldsCannotSilentlyReplaceEarlierConditions() {
        var parsed = parse("""
            rule duplicate (x : Real) : x + 0 = x
              conditions:
                - nonzero: x
              conditions:
                - real: x
            """);
        assertTrue(parsed.hasErrors());
        assertTrue(parsed.diagnostics().stream().anyMatch(d -> d.message().contains("Duplicate property 'conditions'")));
    }

    @Test
    void tabsAreAcceptedAtDeclarationBoundaries() {
        var parsed = parse("namespace\tAlgebra\nrule\tfirst (x : Real) : x + 0 = x\n"
            + "rule\tsecond (x : Real) : x * 1 = x\nend\tAlgebra\n");
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        assertEquals(List.of("Algebra.first", "Algebra.second"), parsed.entries().stream().map(RuleFileParser.Entry::id).toList());
    }

    @Test
    void recoversFromAnInvalidHeaderWithoutLosingPendingAttributesOrNamespace() {
        var parsed = parse("""
            namespace Algebra
            @[simp]
            invalid declaration
            rule first (x : Real) : x + 0 = x
              tags:
                # comments do not end a property list
                - local
              priority: 2
            rule second (x : Real) : x * 1 = x
            end Algebra
            """);
        assertEquals(List.of(3), parsed.diagnostics().stream().map(RuleFileParser.RuleFileDiagnostic::line).toList());
        assertEquals(List.of("Algebra.first", "Algebra.second"), parsed.entries().stream().map(RuleFileParser.Entry::id).toList());
        var first = (RuleFileParser.RuleDefinition) parsed.entries().getFirst();
        assertTrue(first.tags().containsAll(List.of("local", "simp")));
        assertEquals(2, first.priority());
        assertFalse(((RuleFileParser.RuleDefinition) parsed.entries().getLast()).tags().contains("simp"));
    }

    @Test
    void duplicateListPropertyRetainsItsFirstValueAndFollowingDeclarationDiagnostics() {
        var parsed = parse("""
            rule first (x : Real) : x + 0 = x
              conditions:
                # retain the original condition
                - nonzero: x
              conditions:
                - real: x
            rule second (x : Real) : x + 0 = x
            """);
        assertEquals(List.of(5, 7), parsed.diagnostics().stream().map(RuleFileParser.RuleFileDiagnostic::line).toList());
        assertEquals(List.of(RuleFileParser.Severity.ERROR, RuleFileParser.Severity.WARNING),
            parsed.diagnostics().stream().map(RuleFileParser.RuleFileDiagnostic::severity).toList());
        var first = (RuleFileParser.RuleDefinition) parsed.entries().getFirst();
        assertEquals(List.of(new RuleFileParser.RuleCondition("nonzero", "x")), first.conditions());
        assertEquals("second", parsed.entries().getLast().id());
    }

    @Test
    void preservesNestedParenthesesInsideNamedHypotheses() {
        var parsed = parse("rule grouped (x y : Real) (h : (x + (y * 2)) > 0) : x + y = y + x");
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        var rule = (RuleFileParser.RuleDefinition) parsed.entries().getFirst();
        assertEquals(List.of("x", "y"), rule.parameters().stream().map(RuleFileParser.RuleParameter::name).toList());
        assertEquals(List.of(new RuleFileParser.RuleHypothesis("h", "(x + (y * 2)) > 0")), rule.hypotheses());
    }

    private RuleFileParser.RulePackage parse(String source) {
        return parser.parse(Path.of("typed.regelsuche"), source.lines().toList());
    }
}
