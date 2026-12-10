package de.regelsuche.sdk.optimization.power;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class FixedPowerPortfolioSdkTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(1_000_000, 20_000, 6, 10_000);
    private static final FixedPowerCostModel COSTS = new FixedPowerCostModel(10, 1, 1, 0);
    private static final BigInteger EXPONENT = BigInteger.ONE.shiftLeft(127).subtract(BigInteger.ONE);

    @Test void facadePreservesTheCoreDecisionMetricsAndPaidWork() {
        var sdk = new FixedPowerOptimizer().searchBest(EXPONENT, 6, COSTS, true, BUDGET, CancellationToken.NONE);
        var core = new de.regelsuche.math.algorithms.power.FixedPowerOptimizer().searchBest(EXPONENT, 6,
                COSTS.core(), true, new IterationLimits(BUDGET.maximumWork(), BUDGET.maximumStates(), BUDGET.timeoutMillis()),
                () -> false);
        assertTrue(sdk.complete());
        assertEquals(core.reason(), sdk.reason());
        assertEquals(core.work(), sdk.work());
        assertEquals(core.selectedWidth(), sdk.selectedWidth());
        assertEquals(core.plan().orElseThrow(), sdk.plan().orElseThrow().core());
        assertEquals(core.selectedCost().orElseThrow().score(), sdk.selectedCost().orElseThrow().score());
        for (int i = 0; i < core.candidates().size(); i++) {
            var expected = core.candidates().get(i);
            var actual = sdk.candidates().get(i);
            assertEquals(expected.width(), actual.width());
            assertEquals(expected.multiplications(), actual.multiplications());
            assertEquals(expected.squares(), actual.squares());
            assertEquals(expected.liveSlots(), actual.liveSlots());
            assertEquals(expected.score(), actual.score());
        }
        assertTrue(new FixedPowerVerifier().verify(EXPONENT, sdk.plan().orElseThrow(), true,
                BUDGET, CancellationToken.NONE).verified());
    }

    @Test void candidateLimitDoesNotMasqueradeAsACompleteComparison() {
        var limited = new OptimizationBudget(BUDGET.maximumWork(), BUDGET.maximumStates(), 1, BUDGET.timeoutMillis());
        var result = new FixedPowerOptimizer().searchBest(EXPONENT, 6, COSTS, true, limited, CancellationToken.NONE);
        assertEquals("CANDIDATE_LIMIT", result.reason());
        assertFalse(result.complete());
        assertEquals(1, result.selectedWidth());
        assertEquals(1, result.candidates().size());
        assertEquals(new FixedPowerOptimizer().search(EXPONENT, BUDGET, CancellationToken.NONE).plan(), result.plan());
        assertThrows(UnsupportedOperationException.class, () -> result.candidates().clear());
        var stopped = new FixedPowerOptimizer().searchBest(EXPONENT, 6, COSTS, true, limited, () -> true);
        assertEquals("CANCELLED", stopped.reason());
        assertTrue(stopped.plan().isEmpty());
    }

    @Test void adapterExecutesASelectedPlanInAnUnrelatedMonoid() {
        var exponent = BigInteger.valueOf(31);
        var result = new FixedPowerOptimizer().searchBest(exponent, 6, COSTS, true, BUDGET, CancellationToken.NONE);
        var compiled = new FixedPowerVerifier().compile(exponent, result.plan().orElseThrow(), true,
                BUDGET, CancellationToken.NONE).schedule().orElseThrow();
        var execution = compiled.execute("", "ab", String::concat, a -> a + a,
                new IterationLimits(100_000, 1_000, 10_000), () -> false);
        assertEquals("ab".repeat(31), execution.value().orElseThrow());
        assertEquals(result.selectedCost().orElseThrow().liveSlots(), compiled.slotCount());
        assertThrows(IllegalArgumentException.class, () -> new FixedPowerCostModel(0, 0, 0, -1));
    }
}
