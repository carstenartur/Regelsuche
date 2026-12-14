package de.regelsuche.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.plugin.RuleFileCompiler;
import de.regelsuche.plugin.RuleFileParser;
import de.regelsuche.plugin.RuleRegistry;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.transform.ConditionalPatternRewriteRule;
import de.regelsuche.transform.PatternExpr;
import de.regelsuche.transform.RequiredAssumptionTemplate;
import de.regelsuche.transform.RewriteKind;
import de.regelsuche.transform.RuleValueRange;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class RuleDeclarationExporterTest {
    private static final PatternExpr X = PatternExpr.var("X");
    private final ExpressionParser parser = new ExpressionParser();
    @TempDir
    Path directory;

    @ParameterizedTest(name = "round trip Java range {0}")
    @MethodSource("ranges")
    void javaRangesKeepExactRationalEndpointsAndBoundaryKinds(String name,
            RuleValueRange range, List<Boolean> accepted) throws IOException {
        var original = removeZero(range.requirements(X));
        var restored = roundTrip(original);
        var values = List.of("-1 / 2", "-1 / 3", "0", "2 / 3", "3 / 4");
        for (int index = 0; index < values.size(); index++) {
            var input = parser.parseTerm("(" + values.get(index) + ") + 0");
            assertEquals(accepted.get(index), original.matches(input), values.get(index));
            assertEquals(accepted.get(index), restored.matches(input), values.get(index));
            if (accepted.get(index)) {
                assertEquals(List.of(), restored.assumptions(input));
                assertEquals(parser.parseTerm(values.get(index)), restored.apply(input));
            } else {
                assertThrows(IllegalArgumentException.class, () -> restored.apply(input));
            }
        }
        var symbolic = parser.parseTerm("z + 0");
        assertTrue(restored.matches(symbolic));
        assertEquals(3, restored.assumptions(symbolic).size());
        assertTrue(restored.assumptions(symbolic).contains(Assumption.real("z")));
        assertEquals(original.requiredAssumptions().stream().map(RequiredAssumptionTemplate::kind).toList(),
            restored.requiredAssumptions().stream().map(RequiredAssumptionTemplate::kind).toList());
        assertTrue(original.isEquivalencePreservingByConstruction());
        assertFalse(restored.isEquivalencePreservingByConstruction());
        assertEquals(-7, restored.estimatedCostDelta());
    }

    private static Stream<Arguments> ranges() {
        ExactRational lower = ExactRational.fromCanonicalText("-1/3");
        ExactRational upper = ExactRational.fromCanonicalText("2/3");
        return Stream.of(
            Arguments.of("closed", RuleValueRange.closed(lower, upper), List.of(false, true, true, true, false)),
            Arguments.of("open", RuleValueRange.open(lower, upper), List.of(false, false, true, false, false)),
            Arguments.of("closedOpen", RuleValueRange.closedOpen(lower, upper), List.of(false, true, true, false, false)),
            Arguments.of("openClosed", RuleValueRange.openClosed(lower, upper), List.of(false, false, true, true, false)));
    }

    @Test
    void everySupportedTypedConditionSurvivesLegacySerialization() throws IOException {
        var kinds = List.of(Assumption.Kind.REAL, Assumption.Kind.RATIONAL, Assumption.Kind.INTEGER,
            Assumption.Kind.NATURAL, Assumption.Kind.INVERTIBLE, Assumption.Kind.NON_ZERO,
            Assumption.Kind.POSITIVE, Assumption.Kind.NON_NEGATIVE);
        var restored = roundTrip(removeZero(kinds.stream()
            .map(kind -> new RequiredAssumptionTemplate(kind, X)).toList()));

        assertEquals(kinds, restored.requiredAssumptions().stream().map(RequiredAssumptionTemplate::kind).toList());
        assertTrue(restored.matches(parser.parseTerm("3 + 0")));
        assertEquals(List.of(), restored.assumptions(parser.parseTerm("3 + 0")));
        assertFalse(restored.matches(parser.parseTerm("(3 / 2) + 0")));
        assertFalse(restored.matches(parser.parseTerm("0 + 0")));
        assertEquals(8, restored.assumptions(parser.parseTerm("z + 0")).size());
    }

    @Test
    void finiteFractionalLiteralPatternsRemainAtomicNumbers() throws IOException {
        var source = PatternExpr.op(BinaryOperator.ADD, PatternExpr.num(ExactRational.fromCanonicalText("1/8")), X);
        var original = conditional("finite-literal", source, X, List.of(RequiredAssumptionTemplate.positive(X)));
        var restored = roundTrip(original);

        assertEquals(source, restored.source());
        assertTrue(restored.matches(parser.parseTerm("0.125 + 3")));
        assertFalse(restored.matches(parser.parseTerm("(1 / 8) + 3")));
        assertEquals(parser.parseTerm("3"), restored.apply(parser.parseTerm("0.125 + 3")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"source", "target"})
    void nonterminatingNumericPatternLiteralsAreRejectedExplicitly(String position) {
        var fraction = PatternExpr.num(ExactRational.fromCanonicalText("1/3"));
        var original = position.equals("source")
            ? conditional("nonterminating-source", PatternExpr.op(BinaryOperator.ADD, fraction, X), X, List.of())
            : conditional("nonterminating-target", X, fraction, List.of());

        var failure = assertThrows(IllegalArgumentException.class,
            () -> RuleDeclarationExporter.write(registration(original)));
        assertTrue(failure.getMessage().contains(original.id()), failure.getMessage());
        assertTrue(failure.getMessage().toLowerCase().contains("literal"), failure.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"source", "target", "condition"})
    void fixedLiteralVariablesCannotSilentlyBecomePlaceholders(String position) {
        var literal = PatternExpr.variable("fixed");
        var original = switch (position) {
            case "source" -> conditional("fixed-source", literal, literal, List.of());
            case "target" -> conditional("fixed-target", X, literal, List.of());
            default -> conditional("fixed-condition", X, X, List.of(RequiredAssumptionTemplate.positive(literal)));
        };

        var failure = assertThrows(IllegalArgumentException.class,
            () -> RuleDeclarationExporter.write(registration(original)));
        assertTrue(failure.getMessage().contains(original.id()), failure.getMessage());
        assertTrue(failure.getMessage().toLowerCase().contains("literal variable"), failure.getMessage());
    }

    @Test
    void anAtomicNegativeMatchLiteralIsRejectedWhenTheGrammarWouldChangeItsShape() {
        var original = conditional("negative-source",
            PatternExpr.op(BinaryOperator.ADD, PatternExpr.num(-1), X), X, List.of());
        assertTrue(original.matches(new BinaryExpr(new NumberExpr(-1), BinaryOperator.ADD, new VariableExpr("a"))));

        var failure = assertThrows(IllegalArgumentException.class,
            () -> RuleDeclarationExporter.write(registration(original)));
        assertTrue(failure.getMessage().contains("negative-source"), failure.getMessage());
        assertTrue(failure.getMessage().contains("source"), failure.getMessage());
    }

    @Test
    void operationGroupingSurvivesTheSharedCompiler() throws IOException {
        var y = PatternExpr.var("Y");
        var z = PatternExpr.var("Z");
        var source = PatternExpr.op(BinaryOperator.POW,
            PatternExpr.op(BinaryOperator.POW, X, y), z);
        var restored = roundTrip(conditional("left-associated-power", source, X, List.of()));

        assertEquals(source, restored.source());
        assertTrue(restored.matches(parser.parseTerm("(a ^ b) ^ c")));
        assertFalse(restored.matches(parser.parseTerm("a ^ (b ^ c)")));
    }

    @Test
    void unrepresentablePriorityHasAClearRuleScopedError() {
        var original = new ConditionalPatternRewriteRule("minimum-cost", X, X, List.of(),
            RewriteKind.NORMALIZE, false, Integer.MIN_VALUE, true);
        var failure = assertThrows(IllegalArgumentException.class,
            () -> RuleDeclarationExporter.write(registration(original)));

        assertTrue(failure.getMessage().contains("minimum-cost"), failure.getMessage());
        assertTrue(failure.getMessage().toLowerCase().contains("priority"), failure.getMessage());
    }

    private ConditionalPatternRewriteRule roundTrip(ConditionalPatternRewriteRule original) throws IOException {
        String text = RuleDeclarationExporter.write(registration(original));
        Path file = directory.resolve("export.rules");
        Files.writeString(file, text, StandardCharsets.UTF_8);
        var parsed = new RuleFileParser().parse(file);
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        assertEquals(1, parsed.entries().size());
        var declaration = (RuleFileParser.RuleDefinition) parsed.entries().getFirst();
        return (ConditionalPatternRewriteRule) new RuleFileCompiler().compile(declaration).getFirst();
    }

    private static RuleRegistry.RuleRegistration registration(ConditionalPatternRewriteRule rule) {
        return new RuleRegistry.RuleRegistration(rule.id(), rule, "java", "Exact Java condition",
            List.of("range"), List.of(), true);
    }

    private static ConditionalPatternRewriteRule removeZero(List<RequiredAssumptionTemplate> requirements) {
        return conditional("java-range", PatternExpr.op(BinaryOperator.ADD, X, PatternExpr.num(0)), X, requirements);
    }

    private static ConditionalPatternRewriteRule conditional(String id, PatternExpr source, PatternExpr target,
            List<RequiredAssumptionTemplate> requirements) {
        return new ConditionalPatternRewriteRule(id, source, target, requirements,
            RewriteKind.NORMALIZE, false, -7, true);
    }
}
