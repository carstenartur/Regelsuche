package example;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.signals.BinarySignalSearch;
import org.junit.jupiter.api.Test;

class SignalApproximationExamplesTest {
    @Test void externalSdkProgramsExposeBothImprovementsAndControl() {
        for (var outcome : SignalDesign.run()) {
            assertEquals(BinarySignalSearch.Status.COMPLETE_OPTIMUM, outcome.search().status());
            assertTrue(outcome.verification().valid());
        }
        var outcomes = OperatorApproximation.run();
        assertTrue(outcomes.get(0).search().improved());
        assertEquals(outcomes.get(0).directApplication().value(), outcomes.get(0).application().value());
        assertTrue(outcomes.get(1).search().improved());
        assertFalse(outcomes.get(2).search().improved());
        assertEquals(outcomes.get(2).directApplication().value(), outcomes.get(2).application().value());
    }
}
