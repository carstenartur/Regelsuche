package de.regelsuche.sdk.optimization;

import de.regelsuche.math.algorithms.planning.EffectPreservingReuse.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EffectPreservingReuseSdkTest {
    @Test void delegatesTheSameSourceAndBudgetContract() {
        var source = new Program(List.of(new Snapshot("input", "stable"),
                new Effect("first-check", List.of()), new Compute("a", "pure", List.of("input")),
                new Effect("second-check", List.of()), new Compute("b", "pure", List.of("input"))));
        var budget = new OptimizationBudget(10_000, 1_000, 2, 5_000);
        var proof = EffectPreservingReuseSdk.search(source, budget, () -> false).value().orElseThrow();
        assertEquals(1, proof.reusedComputations());
        assertEquals(source, proof.source());
        assertTrue(EffectPreservingReuseSdk.verify(source, proof.target(), budget, () -> false).value().isPresent());
        assertTrue(EffectPreservingReuseSdk.search(source, budget, () -> true).value().isEmpty());
    }
}
