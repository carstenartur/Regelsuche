package de.regelsuche.sdk.optimization;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.PairedAllocationSelection;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PairedAllocationSdkTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(1_000, 128, 2, 10_000);

    @Test void arbitraryCheckedPlanTypesUseExactlyTheCoreDecisionAndAccounting() {
        record Plan(String name) { }
        var baseline = new Plan("baseline");
        var proposed = new Plan("proposed");
        PairedAllocationSelection.Probe<Plan> probe = (candidate, limits, cancellation) ->
                new PairedAllocationSelection.Measurement(candidate == baseline ? 120 : 100, 2);
        var sdk = PairedAllocationSdk.choose(baseline, proposed, false, probe, BUDGET, CancellationToken.NONE);
        var core = PairedAllocationSelection.choose(baseline, proposed, false, probe,
                new IterationLimits(BUDGET.maximumWork(), BUDGET.maximumStates(), BUDGET.timeoutMillis()), () -> false);
        assertEquals(core, sdk);
        assertSame(proposed, sdk.value().orElseThrow());
    }

    @Test void facadePreservesCandidateLimitsAndCancellationWithoutCallingProbes() {
        var calls = new AtomicInteger();
        PairedAllocationSelection.Probe<String> probe = (candidate, limits, cancellation) -> {
            calls.incrementAndGet();
            return new PairedAllocationSelection.Measurement(10, 1);
        };
        var one = new OptimizationBudget(1_000, 128, 1, 10_000);
        var limited = PairedAllocationSdk.choose("baseline", "proposed", false, probe, one, CancellationToken.NONE);
        assertEquals("CANDIDATE_LIMIT", limited.reason());
        assertEquals(0, calls.get());
        var same = PairedAllocationSdk.choose("baseline", "proposed", true, probe, one, CancellationToken.NONE);
        assertEquals("IDENTICAL_PLANS", same.reason());
        assertEquals(0, calls.get());
        var cancelled = PairedAllocationSdk.choose("baseline", "proposed", false, probe, BUDGET, () -> true);
        assertEquals("CANCELLED", cancelled.reason());
        assertEquals(0, calls.get());
    }
}
