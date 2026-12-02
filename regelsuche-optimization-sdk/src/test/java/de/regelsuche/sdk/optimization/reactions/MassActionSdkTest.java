package de.regelsuche.sdk.optimization.reactions;

import static de.regelsuche.scalar.ExactRational.ONE;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.reactions.MassActionNetwork;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.*;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;

class MassActionSdkTest {
    @Test void delegatesSearchVerificationAndCandidateBound() {
        var nodes = List.of(new Complex(List.of(0)), new Complex(List.of(1)));
        var rate = new AffineRate(ONE, List.of());
        var forward = new Edge(0, 1);
        var back = new Edge(1, 0);
        var source = new MassActionNetwork(nodes, new Box(List.of(), List.of()),
            List.of(new Reaction(forward, rate), new Reaction(back, rate)));
        var budget = new OptimizationBudget(200_000, 10_000, 1, 5_000);
        var support = List.of(forward, back);
        var result = MassActionSdk.search(source, List.of(support), budget, () -> false);
        assertTrue(MassActionSdk.verify(source, result.evidence().orElseThrow(), budget, () -> false).valid());
        assertEquals("SUPPORT_LIMIT", MassActionSdk.discover(source, 2, budget, () -> false).reason());
        assertEquals("SUPPORT_LIMIT", MassActionSdk.search(source, List.of(List.of(), support), budget, () -> false).reason());
        assertEquals("CANCELLED", MassActionSdk.verify(source, result.evidence().orElseThrow(), budget, () -> true).reason());
    }
}
