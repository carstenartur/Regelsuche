package de.regelsuche.sdk.optimization.transport;

import static de.regelsuche.scalar.ExactRational.ONE;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.transport.FiniteTransport.Problem;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Tuple;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;

class FiniteTransportSdkTest {
    @Test void independentlyChecksBoundedSdkSearchAndMapComparison() {
        var p = new Problem(List.of(List.of(ONE), List.of(ONE)), List.of(new Tuple(List.of(0,0), ONE)));
        var budget = new OptimizationBudget(200_000, 1000, 1, 2000);
        var c = FiniteTransportSdk.search(p, budget, CancellationToken.NONE).certificate().orElseThrow();
        assertTrue(FiniteTransportSdk.verify(p, c, budget, CancellationToken.NONE).valid());
        assertEquals(ONE, FiniteTransportSdk.compareDeterministic(p, c, budget, CancellationToken.NONE)
            .minimumCost().orElseThrow());
        assertEquals("CANCELLED", FiniteTransportSdk.search(p, budget, () -> true).reason());
        assertEquals("WORK_LIMIT", FiniteTransportSdk.search(p,new OptimizationBudget(1,1000,1,2000),
            CancellationToken.NONE).reason());
    }
}
