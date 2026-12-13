package de.regelsuche.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.transform.ConditionalPatternRewriteRule;
import de.regelsuche.transform.RewriteRule;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RuleFileCompilerTest {
    private final RuleFileCompiler compiler = new RuleFileCompiler();
    private final ExpressionParser expressions = new ExpressionParser();

    @Test
    void typedCancellationRejectsZeroAndRetainsSymbolicConditions() {
        RewriteRule rule = compile("rule cancel (x : Real) (hx : x != 0) : x / x = 1");
        assertFalse(rule.matches(expressions.parseTerm("0 / 0")));
        assertTrue(rule.matches(expressions.parseTerm("3 / 3")));
        assertTrue(rule.assumptions(expressions.parseTerm("3 / 3")).isEmpty());
        var symbolic = expressions.parseTerm("a / a");
        assertTrue(rule.matches(symbolic));
        assertEquals(List.of(Assumption.real("a"), Assumption.nonZero("a")), rule.assumptions(symbolic));
        assertFalse(rule.isEquivalencePreservingByConstruction());
    }

    @Test
    void closedLowerAndOpenUpperBoundsAreOperational() {
        RewriteRule rule = compile("rule bounded (x : ℝ) (lo : 0 ≤ x) (hi : x < 1) : x + 0 = x");
        assertTrue(rule.matches(expressions.parseTerm("0 + 0")));
        assertTrue(rule.matches(expressions.parseTerm("(1/3) + 0")));
        assertFalse(rule.matches(expressions.parseTerm("1 + 0")));
        assertFalse(rule.matches(expressions.parseTerm("-0.1 + 0")));
        var symbolic = expressions.parseTerm("y + 0");
        assertEquals(3, rule.assumptions(symbolic).size());
        assertTrue(rule.assumptions(symbolic).stream().anyMatch(a -> a.kind() == Assumption.Kind.POSITIVE));
        assertTrue(rule.assumptions(symbolic).stream().anyMatch(a -> a.kind() == Assumption.Kind.NON_NEGATIVE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"x > 0", "0 < x", "x >= 1", "1 ≤ x", "x ≠ 0", "(x != 0)", "x = 1"})
    void supportsAsciiAndUnicodeComparisons(String predicate) {
        RewriteRule rule = compile("rule guarded (x : Real) (h : " + predicate + ") : x + 0 = x");
        assertTrue(rule.matches(expressions.parseTerm("1 + 0")));
        assertFalse(rule.matches(expressions.parseTerm("0 + 0")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "rule bad (x : Real) : x + y = x",
        "rule bad (x : Real) (h : y > 0) : x + 0 = x",
        "rule bad (x : Real) : x - x = 0\n  direction: backward",
        "rule bad (x : Real) (h : mystery(x)) : x + 0 = x",
        "rule bad (x : Real) : x + 0 = x\n  conditions:\n    - mystery: x",
        "rule bad:\n  pattern: x + 0\n  replace: y",
        "rule bad:\n  pattern: x + 0\n  replace: x\n  conditions:\n    - commutative_addition: false",
        "rule bad (x : Real) : x + 0 = x\n  priority: -2147483648"
    })
    void rejectsUndeclaredOrUnboundDataAndUnsupportedSemantics(String source) {
        RuleFileParser.RuleDefinition definition = definition(source);
        assertThrows(IllegalArgumentException.class, () -> compiler.compile(definition));
    }

    @Test
    void bothDirectionsHaveDistinctIdentitiesWithoutLosingGuards() {
        var rules = compiler.compile(definition("""
            rule swap (x y : Real) (h : x > 0) : x + y = y + x
              direction: both
              priority: 7
            """));
        assertEquals(List.of("swap.forward", "swap.backward"), rules.stream().map(RewriteRule::id).toList());
        assertEquals(-7, rules.getFirst().estimatedCostDelta());
        assertFalse(rules.getFirst().matches(expressions.parseTerm("0 + 2")));
        assertFalse(rules.getLast().matches(expressions.parseTerm("2 + 0")));
    }

    @Test
    void legacyAnnotationsRemainCompatibleButNumericConditionsExecute() {
        RewriteRule rule = compile("""
            rule old:
              pattern: A / A
              replace: 1
              conditions:
                - A: expression
                - commutative_multiplication: true
                - nonzero: A
            """);
        assertFalse(rule.matches(expressions.parseTerm("0 / 0")));
        assertTrue(rule.matches(expressions.parseTerm("5 / 5")));
        assertFalse(rule.isEquivalencePreservingByConstruction());
    }

    @Test
    void exactDecimalLiteralsAreNotRestrictedToInt32() {
        RewriteRule rule = compile("rule exact (x : Real) : x + 0.125 = x + 1/8");
        assertTrue(rule.matches(expressions.parseTerm("2 + 0.125")));
    }

    @Test
    void inferredTargetDenominatorsAreKeptWithoutAnExplicitGuard() {
        var rule = (ConditionalPatternRewriteRule) compile("rule declared (x : Real) : x + 0 = 1 / x");
        assertFalse(rule.matches(expressions.parseTerm("0 + 0")));
        assertTrue(rule.requiredAssumptions().stream().anyMatch(a -> a.kind() == Assumption.Kind.NON_ZERO));
        assertFalse(rule.isEquivalencePreservingByConstruction());
    }

    private RewriteRule compile(String source) {
        return compiler.compile(definition(source)).getFirst();
    }

    private RuleFileParser.RuleDefinition definition(String source) {
        var parsed = new RuleFileParser().parse(Path.of("compiler.regelsuche"), source.lines().toList());
        assertFalse(parsed.hasErrors(), parsed.diagnostics().toString());
        return (RuleFileParser.RuleDefinition) parsed.entries().getFirst();
    }
}
