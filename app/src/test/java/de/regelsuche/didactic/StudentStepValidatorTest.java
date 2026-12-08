package de.regelsuche.didactic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.equivalence.EquivalenceService;
import de.regelsuche.equivalence.SymPyEquivalenceService;
import de.regelsuche.validation.OracleValidator.OracleValidationStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class StudentStepValidatorTest {

    /** A trivial in-memory equivalence service for deterministic tests. */
    private static final class FixedEquivalence implements EquivalenceService {
        private final boolean answer;
        FixedEquivalence(boolean answer) { this.answer = answer; }
        @Override public boolean areEquivalent(String l, String r) { return answer; }
    }

    @Test
    void studentStepValidationRejectsWrongTransformation() {
        // The student "simplified" (a + b)/b to just a — a classical
        // misconception. The validator must reject and surface the rule.
        StudentStepValidator validator =
            new StudentStepValidator(new FixedEquivalence(false));

        StudentStepValidator.Result result =
            validator.validate("(a + b) / b", "a");

        assertFalse(result.correct(),
            "result.correct() must be false for non-equivalent step");
        assertTrue(result.misconception().isPresent(),
            "the validator should surface the misconception rule");
        assertTrue(result.message().toLowerCase().contains("typischer fehler"),
            "the message should clearly tell the student a misconception was detected");
    }

    @Test
    void studentStepValidationAcceptsEquivalentStep() {
        // (x + 0) is equivalent to x; the validator must accept it.
        StudentStepValidator validator =
            new StudentStepValidator(new SymPyEquivalenceService());

        StudentStepValidator.Result result =
            validator.validate("x + 0", "x");

        assertTrue(result.correct(), "equivalent step must be accepted");
        assertTrue(result.misconception().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aBooleanBackendCannotDecideAnUnsupportedStep(boolean answer) {
        var validator = new StudentStepValidator(new FixedEquivalence(answer));
        var result = validator.validate("sin(x)", "cos(x)");
        assertFalse(result.decided());
        assertEquals(OracleValidationStatus.UNAVAILABLE, result.evidence().status());
        assertTrue(result.misconception().isEmpty());
    }

    @Test
    void samplesCannotAssignAMisconceptionToAnUndefinedOrUnsupportedStep() {
        var validator = new StudentStepValidator(new SymPyEquivalenceService());
        for (String before : java.util.List.of("(a + b) / 0", "(sin(a) + b) / b")) {
            var result = validator.validate(before, before.contains("sin") ? "sin(a)" : "a");
            assertFalse(result.decided());
            assertTrue(result.misconception().isEmpty());
        }
    }

    @Test
    void schoolStepsRequireTheSameNonemptyRealDomainForEquality() {
        var validator = new StudentStepValidator(new SymPyEquivalenceService());
        for (String before : java.util.List.of("0^0", "x^0", "(x-x)^0", "(x-x)^0 + 0")) {
            assertFalse(validator.validate(before, "1").decided(), before);
        }
        assertFalse(validator.validate("(x-x)^0", "(x-x)^0 + 0").decided());
        assertFalse(validator.validate("x^0", "(x-1)^0").decided());
        assertTrue(validator.validate("2^0", "1").correct());
        assertTrue(validator.validate("(-2)^0", "1").correct());
        assertTrue(validator.validate("x^0", "x^0 + 0").correct());
        assertTrue(validator.validate("(x+1)^0", "(-2-2*x)^0").correct());
    }

    @Test
    void aRefutingAssignmentMustSatisfyEveryRealDomainObligation() {
        var validator = new StudentStepValidator(new SymPyEquivalenceService());
        assertFalse(validator.validate("0^0", "2").decided());
        var wrong = validator.validate("(2*x-1)^0", "2");
        assertEquals(OracleValidationStatus.DISAGREE, wrong.evidence().status());
        assertTrue(wrong.evidence().evidence().contains("x=-0.5"), wrong.evidence()::evidence);
        assertFalse(wrong.evidence().evidence().contains("x=0.5"));
        var catalogueShape = validator.validate("(a + 0^0) / 0^0", "a");
        assertFalse(catalogueShape.decided());
        assertTrue(catalogueShape.misconception().isEmpty());
    }

    @Test
    void studentStepValidationRejectsEmptyInput() {
        StudentStepValidator validator =
            new StudentStepValidator(new FixedEquivalence(true));

        StudentStepValidator.Result result = validator.validate("x", "");
        assertFalse(result.correct());
    }
}
