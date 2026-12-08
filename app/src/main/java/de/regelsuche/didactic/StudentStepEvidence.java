package de.regelsuche.didactic;

import de.regelsuche.equivalence.EquivalenceService;
import de.regelsuche.validation.DeterministicCounterexampleSearchService;
import de.regelsuche.validation.OracleValidator;
import de.regelsuche.validation.OracleValidator.OracleValidation;
import de.regelsuche.validation.OracleValidator.OracleValidationStatus;

/** Evidence shared by the student verdict and the misconception catalogue. */
final class StudentStepEvidence {
    private StudentStepEvidence() {}

    static OracleValidation assess(EquivalenceService equivalence, String before, String after) {
        OracleValidation observation;
        try {
            observation = equivalence instanceof OracleValidator oracle ? oracle.validateEquivalence(before, after)
                : OracleValidation.unavailable("The backend supplies no typed equivalence evidence.");
        } catch (RuntimeException unavailable) {
            observation = OracleValidation.unavailable("The equivalence check could not be completed.");
        }
        if (observation == null) observation = OracleValidation.unavailable("The backend returned no evidence.");
        if (observation.status() == OracleValidationStatus.AGREE || observation.status() == OracleValidationStatus.DISAGREE) {
            return observation;
        }
        try {
            var witness = new DeterministicCounterexampleSearchService().findExactRationalCounterexample(before, after);
            if (witness.isPresent()) {
                var value = witness.orElseThrow();
                return OracleValidation.disagrees("Exaktes Gegenbeispiel (" + String.join(", ", value.assignments())
                    + "): " + value.leftValue() + " ≠ " + value.rightValue());
            }
        } catch (IllegalArgumentException unsupported) {
            // Parsing outside the exact rational fragment cannot decide a step.
        }
        return observation;
    }
}
