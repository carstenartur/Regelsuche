package de.regelsuche.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.plugin.RuleFileParser.RuleDefinition;
import de.regelsuche.plugin.RuleFileParser.RuleDirection;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class RuleFileWriterTest {
    private final RuleFileParser parser = new RuleFileParser();
    private final RuleFileWriter writer = new RuleFileWriter();

    @ParameterizedTest
    @EnumSource(RuleDirection.class)
    void typedRulesPreserveBindersHypothesesQualifiedIdsAndAllMetadata(RuleDirection direction) {
        RuleDefinition original = rule("""
            namespace Algebra
            @[simp, search]
            rule bounded (x y : ℝ) (lower : 0 ≤ x) (upper : x < 1 / 3) :
              x + y = y + x
              direction: %s
              priority: -7
              tags:
                - custom tag
                - "quote: "inside""
              conditions:
                - x: expression
                - domain: x >= 0
              explanation: "Größen über ℝ, "quoted", C:\\tmp\\rules"
              difficulty: " advanced "
            end Algebra
            """.formatted(direction.name().toLowerCase(java.util.Locale.ROOT)));

        String output = writer.write(original);
        RuleDefinition roundTrip = rule(output);

        assertSameDefinition(original, roundTrip);
        assertTrue(output.startsWith("rule Algebra.bounded"));
        assertTrue(output.contains("(x : Real)"));
        assertTrue(output.contains("(lower : 0 ≤ x)"));
        assertFalse(output.contains("verified:"));
        assertFalse(output.contains("proof_status:"));
        assertEquals(output, writer.write(roundTrip));
    }

    @Test
    void legacyRulesKeepLegacySemanticsAndLiteralQuotesBackslashesAndEmptyMetadata() {
        RuleDefinition original = rule("""
            rule legacy:
              pattern: A / A
              replace: 1
              direction: backward
              priority: 2147483647
              tags:
                - "'literal quotes'"
              conditions:
                - nonzero: A
              explanation: ""
              difficulty: "path\\new\\text"
            """);

        String output = writer.write(original);

        assertSameDefinition(original, rule(output));
        assertTrue(output.contains("pattern:"));
        assertFalse(rule(output).typed());
    }

    @Test
    void writesMixedRuleListsInOrderAndKeepsParameterFreeTypedEquationsTyped() {
        RuleDefinition legacy = rule("rule old:\n  pattern: A + 0\n  replace: A\n");
        RuleDefinition typed = rule("rule constant: 1 + 1 = 2\n");

        String output = writer.writeRules(List.of(legacy, typed));
        var parsed = parser.parse(Path.of("roundtrip.rules"), output.lines().toList());

        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        assertEquals(List.of("old", "constant"), parsed.entries().stream().map(RuleFileParser.Entry::id).toList());
        assertSameDefinition(legacy, (RuleDefinition) parsed.entries().getFirst());
        assertSameDefinition(typed, (RuleDefinition) parsed.entries().getLast());
        assertEquals("", writer.writeRules(List.of()));
    }

    @Test
    void rejectsDuplicateOutputIdsAndNullInputs() {
        RuleDefinition definition = rule("rule same: 1 = 1\n");
        assertThrows(IllegalArgumentException.class, () -> writer.writeRules(List.of(definition, definition)));
        assertThrows(NullPointerException.class, () -> writer.write(null));
        assertThrows(NullPointerException.class, () -> writer.writeRules(null));
    }

    @Test
    void rejectsUnrepresentableValuesInsteadOfSilentlyLosingThem() {
        RuleDefinition original = rule("rule literal: 1 = 1\n");
        for (RuleDefinition invalid : List.of(
                copy(original, "line one\nline two", original.tags(), original.typed()),
                copy(original, "line one\rline two", original.tags(), original.typed()),
                copy(original, original.explanation(), List.of("duplicate", "duplicate"), original.typed()))) {
            assertThrows(IllegalArgumentException.class, () -> writer.write(invalid));
        }
        RuleDefinition typed = rule("rule typed (x : Real) : x = x\n");
        assertThrows(IllegalArgumentException.class,
            () -> writer.write(copy(typed, typed.explanation(), typed.tags(), false)));
    }

    private RuleDefinition rule(String source) {
        var parsed = parser.parse(Path.of("input.rules"), source.lines().toList());
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        assertEquals(1, parsed.entries().size());
        return (RuleDefinition) parsed.entries().getFirst();
    }

    private static RuleDefinition copy(RuleDefinition definition, String explanation,
            List<String> tags, boolean typed) {
        return new RuleDefinition(definition.id(), definition.line(), definition.pattern(), definition.replace(),
            definition.direction(), definition.priority(), tags, definition.conditions(), explanation,
            definition.difficulty(), definition.parameters(), definition.hypotheses(), typed);
    }

    private static void assertSameDefinition(RuleDefinition expected, RuleDefinition actual) {
        assertEquals(new RuleDefinition(expected.id(), actual.line(), expected.pattern(), expected.replace(),
            expected.direction(), expected.priority(), expected.tags(), expected.conditions(), expected.explanation(),
            expected.difficulty(), expected.parameters(), expected.hypotheses(), expected.typed()), actual);
    }
}
