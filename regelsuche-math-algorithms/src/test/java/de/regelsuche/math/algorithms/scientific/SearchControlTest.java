package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class SearchControlTest {
    @Test void expiresAgainstAnInjectedMonotonicClock() {
        var clock = new AtomicLong(100);
        var control = new SearchControl(new EquationSearchBudget(2, 4, 32, 1), clock::get);
        assertTrue(control.tryRefit());
        clock.addAndGet(1_999_999);
        assertFalse(control.stopped());
        clock.incrementAndGet();
        assertTrue(control.stopped());
        assertFalse(control.tryRefit());
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, control.termination());
    }

    @Test void lastPermittedRefitCanFinishBeforeAnotherAttemptIsDenied() {
        var control = new SearchControl(new EquationSearchBudget(1000, 1, 32, 1), () -> 0);
        assertTrue(control.tryRefit());
        assertFalse(control.stopped());
        assertFalse(control.tryRefit());
        assertEquals(1, control.refits());
        assertEquals(EquationSearchDiagnostics.Termination.REFIT_LIMIT, control.termination());
    }

    @Test void zeroTimeAllowsNoAdditionalWork() {
        var control = new SearchControl(new EquationSearchBudget(0, 2, 32, 1), () -> 0);
        assertTrue(control.stopped());
        assertFalse(control.tryRefit());
    }

    @Test void interruptionIsObservedWithoutClearingIt() {
        var control = new SearchControl(EquationSearchBudget.standard());
        Thread.currentThread().interrupt();
        try {
            assertTrue(control.stopped());
            assertTrue(Thread.currentThread().isInterrupted());
            assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, control.termination());
        } finally {
            Thread.interrupted();
        }
    }

    @Test void rejectsInvalidBudgetBeforeSearching() {
        assertThrows(IllegalArgumentException.class, () -> new EquationSearchBudget(-1, 2, 32, 1));
        assertThrows(IllegalArgumentException.class, () -> new EquationSearchBudget(10, -1, 32, 1));
        assertThrows(IllegalArgumentException.class, () -> new EquationSearchBudget(10, 2, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new EquationSearchBudget(10, 2, 32, 4));
    }
}
