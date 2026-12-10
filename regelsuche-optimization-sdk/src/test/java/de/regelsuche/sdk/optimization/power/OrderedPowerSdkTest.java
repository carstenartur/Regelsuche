package de.regelsuche.sdk.optimization.power;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.power.OrderedPowerTrace;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class OrderedPowerSdkTest {
    @Test void delegatesPlanReplayAndChargedWorkWithoutAlgebraClaims() {
        var budget = new OptimizationBudget(100_000, 4096, 1, 10_000);
        var exponent = BigInteger.valueOf(1234567);
        var core = OrderedPowerTrace.specialize(exponent, new IterationLimits(100_000, 4096, 10_000), () -> false);
        var sdk = OrderedPowerSdk.specialize(exponent, budget, CancellationToken.NONE);
        assertEquals(core.reason(), sdk.reason());
        assertEquals(core.work(), sdk.work());
        assertEquals(core.verified().orElseThrow().plan(), sdk.verified().orElseThrow().plan());
        assertTrue(OrderedPowerSdk.verify(exponent, sdk.verified().orElseThrow().plan(), budget,
                CancellationToken.NONE).verified().isPresent());
        assertEquals("CANCELLED", OrderedPowerSdk.specialize(exponent, budget, () -> true).reason());
    }
}
