package de.regelsuche.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.equivalence.SymPyEquivalenceService;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.transform.Transformation;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RewriteRuleValidationServiceTest {
    @Test
    void closeNumericSamplesCannotValidateAnIncorrectRewrite() {
        var source = "sin(x)";
        var target = "sin(x) + 0.000000001";
        var oracle = new SymPyEquivalenceService();
        assertEquals(OracleValidator.OracleValidationStatus.SAMPLE_AGREEMENT,
            oracle.validateEquivalence(source, target).status());
        var validator = new RewriteRuleValidationService(
            input -> List.of(new Transformation("candidate", target)), oracle);

        var result = validator.validate(List.of(source)).getFirst();
        assertEquals(RewriteValidationStatus.SAMPLE_AGREEMENT, result.status());
        assertEquals(oracle.validateEquivalence(source, target).evidence(), result.evidence());
        assertFalse(validator.allValidated(List.of(source)));
    }

    @ParameterizedTest
    @CsvSource({
        "x + x, 2*x, VALIDATED",
        "x + x, 3*x, REJECTED",
        "sin(x), sin(x) + 1, SAMPLE_DISAGREEMENT",
        "1 / 0, 1 / 0, UNKNOWN"
    })
    void retainsTheKindOfEvidenceForAnUnguardedRewrite(String source, String target, RewriteValidationStatus expected) {
        var validator = new RewriteRuleValidationService(
            input -> List.of(new Transformation("candidate", target)), new SymPyEquivalenceService());
        assertEquals(expected, validator.validate(List.of(source)).getFirst().status());
        assertEquals(expected == RewriteValidationStatus.VALIDATED, validator.allValidated(List.of(source)));
    }

    @ParameterizedTest
    @CsvSource({"true, SAMPLE_AGREEMENT", "false, SAMPLE_DISAGREEMENT"})
    void booleanOnlyBackendsProvideObservations(boolean agrees, RewriteValidationStatus expected) {
        var validator = new RewriteRuleValidationService(
            input -> List.of(new Transformation("candidate", "x")), (left, right) -> agrees);
        assertEquals(expected, validator.validate(List.of("y")).getFirst().status());
        assertFalse(validator.allValidated(List.of("y")));
    }

    @Test
    void missingCheckerLeavesAnUnguardedRewriteUndecided() {
        var validator = new RewriteRuleValidationService(
            input -> List.of(new Transformation("candidate", "2*x")), null);
        assertEquals(RewriteValidationStatus.UNKNOWN, validator.validate(List.of("x+x")).getFirst().status());
        assertFalse(validator.allValidated(List.of("x+x")));
    }

    @Test
    void distinguishesExactAndSampleAgreementForAtomicRewriteRules() {
        RewriteRuleValidationService validator = new RewriteRuleValidationService(
            new AstRewriteTransformationEngine(),
            new SymPyEquivalenceService()
        );
        List<String> expressions = new ArrayList<>(List.of(
            "x + 0",
            "0 + x",
            "x * 1",
            "1 * x",
            "x * 0",
            "0 * x",
            "x - 0",
            "x / 1",
            "x + x",
            "x * x",
            "x^2",
            "x^2 * x^3",
            "(x^2)^3",
            "x * (y + 1)",
            "(y + 1) * x",
            "x * (y - 1)",
            "(y - 1) * x",
            "x*y + x*z",
            "y*x + z*x"
        ));
        expressions.addAll(new RandomExpressionGenerator(42, List.of("x", "y"), 3).generate(10, 2));

        List<RewriteRuleValidationResult> results = validator.validate(expressions);

        assertFalse(results.isEmpty());
        var statuses = results.stream().map(RewriteRuleValidationResult::status).collect(Collectors.toSet());
        assertEquals(Set.of(RewriteValidationStatus.VALIDATED, RewriteValidationStatus.SAMPLE_AGREEMENT), statuses);
        assertTrue(results.stream().map(RewriteRuleValidationResult::ruleId).distinct().count() >= 10);
    }

    @Test
    void canonicalizationDoesNotChangeMeaningForRandomExpressions() {
        SymPyEquivalenceService equivalence = new SymPyEquivalenceService();
        ExpressionCanonicalizer canonicalizer = new ExpressionCanonicalizer();
        for (String expression : new RandomExpressionGenerator(7, List.of("x", "y", "z"), 4).generate(20, 3)) {
            assertTrue(equivalence.areEquivalent(expression, canonicalizer.canonicalize(expression)), expression);
        }
    }
}
