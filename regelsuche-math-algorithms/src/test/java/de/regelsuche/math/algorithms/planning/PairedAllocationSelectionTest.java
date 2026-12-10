package de.regelsuche.math.algorithms.planning;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class PairedAllocationSelectionTest {
    private static final IterationLimits LIMITS = new IterationLimits(1_000, 128, 10_000);

    @Test void preservesAlternatingPairsAndTheFourStrictWinsRule() {
        for (int wins : new int[]{0, 3, 4, 5}) {
            var order = new ArrayList<String>();
            var result = PairedAllocationSelection.choose("baseline", "proposed", false, (candidate, limits, cancellation) -> {
                int pair = order.size() / 2;
                order.add(candidate);
                return new PairedAllocationSelection.Measurement(candidate.equals("proposed") && pair < wins ? 80 : 100, 2);
            }, LIMITS, () -> false);
            assertTrue(result.complete());
            assertEquals(wins >= 4 ? "proposed" : "baseline", result.value().orElseThrow());
            assertEquals(List.of("baseline", "proposed", "proposed", "baseline", "baseline", "proposed",
                    "proposed", "baseline", "baseline", "proposed"), order);
            assertEquals(5, result.samples().size());
            for (int i = 0; i < 5; i++) {
                assertEquals(new PairedAllocationSelection.Pair(100, i < wins ? 80 : 100), result.samples().get(i));
            }
            assertThrows(UnsupportedOperationException.class, () -> result.samples().clear());
        }
    }

    @Test void identicalPlansNeedNoProbeButLimitsAndCancellationRemainExplicit() {
        var result = PairedAllocationSelection.choose("baseline", "proposed", true, (candidate, limits, cancellation) -> {
            throw new AssertionError("identical plans must not be measured");
        }, 1, LIMITS, () -> false);
        assertTrue(result.complete());
        assertEquals("IDENTICAL_PLANS", result.reason());
        assertEquals("baseline", result.value().orElseThrow());
        assertTrue(result.samples().isEmpty());
        var cancelled = PairedAllocationSelection.choose("baseline", "proposed", false,
                (candidate, limits, cancellation) -> { throw new AssertionError("cancelled call measured"); }, LIMITS, () -> true);
        assertEquals("CANCELLED", cancelled.reason());
        assertTrue(cancelled.value().isEmpty());
    }

    @Test void unavailableMeasurementsKeepCompletedPairsAndCannotChooseAWinner() {
        var calls = new AtomicInteger();
        var result = PairedAllocationSelection.choose("baseline", "proposed", false, (candidate, limits, cancellation) ->
                new PairedAllocationSelection.Measurement(calls.incrementAndGet() == 5 ? -1 : 100, 3), LIMITS, () -> false);
        assertEquals("MEASUREMENT_UNAVAILABLE", result.reason());
        assertFalse(result.complete());
        assertTrue(result.value().isEmpty());
        assertEquals(2, result.samples().size());
        assertEquals(5, calls.get());
        assertTrue(result.work() >= 15);
    }

    @Test void callbacksReceiveAndDebitOneSharedRemainingBudget() {
        var allowances = new ArrayList<Long>();
        var reported = new AtomicLong();
        var result = PairedAllocationSelection.choose("baseline", "proposed", false, (candidate, limits, cancellation) -> {
            allowances.add(limits.maximumWork());
            assertEquals(LIMITS.maximumTerms() - PairedAllocationSelection.TRACE_CELLS, limits.maximumTerms());
            assertTrue(limits.timeoutMillis() <= LIMITS.timeoutMillis());
            long work = Math.min(7, limits.maximumWork());
            reported.addAndGet(work);
            return new PairedAllocationSelection.Measurement(100, work);
        }, LIMITS.withMaximumWork(30), () -> false);
        assertEquals("WORK_LIMIT", result.reason());
        assertTrue(result.value().isEmpty());
        assertTrue(allowances.size() < 10);
        for (int i = 1; i < allowances.size(); i++) assertTrue(allowances.get(i) < allowances.get(i - 1));
        assertTrue(result.work() >= reported.get());
        assertTrue(result.work() <= 30);
        var small = PairedAllocationSelection.choose("baseline", "proposed", false,
                (candidate, limits, cancellation) -> { throw new AssertionError("insufficient state measured"); },
                new IterationLimits(1_000, 1, 10_000), () -> false);
        assertEquals("TERM_LIMIT", small.reason());
    }

    @Test void cancellationAfterTheCallbackStillAccountsForCompletedWork() {
        var cancelled = new AtomicBoolean();
        var result = PairedAllocationSelection.choose("baseline", "proposed", false, (candidate, limits, cancellation) -> {
            cancelled.set(true);
            return new PairedAllocationSelection.Measurement(80, 7);
        }, LIMITS, cancelled::get);
        assertEquals("CANCELLED", result.reason());
        assertTrue(result.value().isEmpty());
        assertTrue(result.work() >= 7);
        var stopped = PairedAllocationSelection.choose("baseline", "proposed", false,
                (candidate, limits, cancellation) -> { throw new CertificateWork.Stop("CANCELLED"); }, LIMITS, () -> false);
        assertEquals("CANCELLED", stopped.reason());
        assertEquals(LIMITS.maximumWork(), stopped.work());
    }

    @Test void providerWorkAndCandidateBoundsAreChecked() {
        assertThrows(IllegalStateException.class, () -> PairedAllocationSelection.choose("baseline", "proposed", false,
                (candidate, limits, cancellation) -> new PairedAllocationSelection.Measurement(80, limits.maximumWork() + 1),
                LIMITS, () -> false));
        assertThrows(IllegalArgumentException.class, () -> new PairedAllocationSelection.Measurement(80, -1));
        var result = PairedAllocationSelection.choose("baseline", "proposed", false,
                (candidate, limits, cancellation) -> { throw new AssertionError("one candidate cannot request paired probes"); },
                1, LIMITS, () -> false);
        assertEquals("CANDIDATE_LIMIT", result.reason());
        assertTrue(result.value().isEmpty());
    }
}
