package de.regelsuche.solver.ir;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.assumption.AssumptionTruthValue;
import java.util.List;
import org.junit.jupiter.api.Test;

class TypedPremiseWitnessTest {
    private static final Assumption NON_ZERO = Assumption.nonZero("x");

    @Test void evaluatesBothWitnessesAndFailsClosedOnConflict() {
        var missing = TypedPremiseWitness.evaluateAgainstPremises(NON_ZERO, List.of());
        var trueResult = TypedPremiseWitness.evaluateAgainstPremises(NON_ZERO, List.of("x != 0"));
        var falseResult = TypedPremiseWitness.evaluateAgainstPremises(NON_ZERO, List.of("x = 0"));
        var conflict = TypedPremiseWitness.evaluateAgainstPremises(NON_ZERO, List.of("x != 0", "x = 0"));
        assertEquals(AssumptionTruthValue.UNKNOWN, missing.result());
        assertFalse(missing.conflicting());
        assertTrue(trueResult.isSatisfied());
        assertTrue(falseResult.isRejected());
        assertEquals(AssumptionTruthValue.UNKNOWN, conflict.result());
        assertTrue(conflict.conflicting());
        assertFalse(conflict.isSatisfied());
        assertFalse(conflict.isRejected());
        assertEquals(List.of("typed-complement-premise", "typed-identical-premise"),
            conflict.evidence().stream().map(e -> e.evaluatorId()).toList());
        assertEquals(List.of(AssumptionTruthValue.FALSE, AssumptionTruthValue.TRUE),
            conflict.evidence().stream().map(e -> e.result()).toList());
        assertEquals(List.of(SolverIr.sha256("x = 0"), SolverIr.sha256("x != 0")),
            conflict.evidence().stream().map(e -> e.evidenceReference()).toList());
        assertEquals(List.of("x = 0", "x != 0"),
            conflict.evidence().stream().map(e -> e.explanation()).toList());
        assertEquals(missing.evaluatorProfileHash(), conflict.evaluatorProfileHash());
        assertEquals(conflict, TypedPremiseWitness.evaluateAgainstPremises(NON_ZERO,
            List.of("x = 0", "x != 0", "x = 0")));
    }

    @Test void doesNotInferPremisesForDifferentSymbolsOrUnsupportedPredicates() {
        var unrelated = TypedPremiseWitness.evaluateAgainstPremises(NON_ZERO, List.of("y != 0"));
        var unsupported = TypedPremiseWitness.evaluateAgainstPremises(
            Assumption.real("x"), List.of("x != 0"));
        assertEquals(AssumptionTruthValue.UNKNOWN, unrelated.result());
        assertEquals(AssumptionTruthValue.UNKNOWN, unsupported.result());
        assertFalse(unrelated.conflicting());
        assertFalse(unsupported.conflicting());
        assertTrue(unrelated.evidence().stream().allMatch(e -> e.evidenceReference().isEmpty()));
        assertTrue(unsupported.evidence().stream().allMatch(e -> e.evidenceReference().isEmpty()));
    }
}
