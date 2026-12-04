package de.regelsuche.sdk.optimization.quantum;

import static de.regelsuche.scalar.ExactRational.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.quantum.LocalProjectorChains;
import de.regelsuche.math.algorithms.quantum.MatrixProductStates;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuantumChainSdkTest {
    @Test void certifiesCompressedMillionSpinStateAndItsInfiniteFamily() {
        var budget = new OptimizationBudget(100_000_000, 500_000, 100, 30_000);
        var projector = List.of(List.of(ZERO,ZERO,ZERO,ZERO), List.of(ZERO,ONE,ZERO,ZERO),
            List.of(ZERO,ZERO,ONE,ZERO), List.of(ZERO,ZERO,ZERO,ZERO));
        var source = new LocalProjectorChains.Source(2, projector, ONE, ONE);
        var gap = QuantumChainSdk.searchGap(source, List.of(3), List.of(ONE), budget, () -> false).certificate().orElseThrow();
        assertTrue(QuantumChainSdk.verifyGap(source, gap, budget, () -> false).valid());
        var state = new MatrixProductStates.State(List.of(List.of(List.of(ONE,ZERO),List.of(ZERO,ZERO)),
            List.of(List.of(ZERO,ZERO),List.of(ZERO,ONE))));
        var problem = new MatrixProductStates.Problem(source,gap,state,1_000_000);
        var certificate = QuantumChainSdk.analyze(problem,budget,() -> false).certificate().orElseThrow();
        assertEquals(integer(2),certificate.normSquared());
        assertEquals(ZERO,certificate.unweightedEnergy());
        assertEquals(ONE,certificate.groundWeightLower());
        assertTrue(QuantumChainSdk.verifyState(problem,certificate,budget,() -> false).valid());
        var family = QuantumChainSdk.findGroundFamily(source,state,2,budget,() -> false).certificate().orElseThrow();
        assertTrue(QuantumChainSdk.verifyGroundFamily(source,state,family,budget,() -> false).valid());
        assertTrue(QuantumChainSdk.analyze(problem,budget,() -> true).certificate().isEmpty());
    }
}
