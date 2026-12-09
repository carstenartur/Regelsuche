package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SearchDiagnosticsTest {
    @Test void snapshotsCannotChangeWhenTheSearchContinues() {
        var trace = new SearchDiagnostics(true);
        var stage = trace.stage("coupled", 0);
        stage.proposed();
        stage.screenRejected();
        stage.refit();
        stage.fitRejected();
        var first = trace.snapshot(EquationSearchDiagnostics.Termination.COMPLETED);
        stage.proposed();
        stage.accepted();
        assertEquals(1, first.stages().getFirst().proposed());
        assertEquals(1, first.stages().getFirst().rejections().get(EquationSearchDiagnostics.Rejection.SCREEN));
        assertEquals(2, trace.snapshot(EquationSearchDiagnostics.Termination.COMPLETED).stages().getFirst().proposed());
        assertThrows(UnsupportedOperationException.class, () -> first.stages().clear());
        assertThrows(UnsupportedOperationException.class, () -> first.stages().getFirst().rejections().clear());
        assertEquals(0, new SearchDiagnostics(true).snapshot(EquationSearchDiagnostics.Termination.COMPLETED).stages().size());
    }

    @Test void disabledDiagnosticsPublishNoPartialCounters() {
        var trace = new SearchDiagnostics(false);
        trace.stage("nested", 0).proposed();
        assertEquals(EquationSearchDiagnostics.empty(), trace.snapshot(EquationSearchDiagnostics.Termination.COMPLETED));
    }
}
