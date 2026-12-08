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
        boolean agreement = observation.status() == OracleValidationStatus.AGREE;
        boolean disagreement = observation.status() == OracleValidationStatus.DISAGREE;
        try {
            var domain = new DeterministicCounterexampleSearchService().compareRealDomains(before, after);
            if (domain.witness().isPresent()) {
                var value = domain.witness().orElseThrow();
                return OracleValidation.disagrees("Exaktes Gegenbeispiel (" + String.join(", ", value.assignments())
                    + "): " + value.leftValue() + " ≠ " + value.rightValue());
            }
            if ((agreement && domain.sameNonemptyDomain()) || (disagreement && domain.bothTotal())) return observation;
        } catch (IllegalArgumentException unsupported) {
            // Inputs outside the checked fragment cannot establish the real domain.
        }
        if (agreement || disagreement) {
            return OracleValidation.unavailable("Der reelle Definitionsbereich trägt dieses Urteil nicht.");
        }
        return observation;
    }
}
