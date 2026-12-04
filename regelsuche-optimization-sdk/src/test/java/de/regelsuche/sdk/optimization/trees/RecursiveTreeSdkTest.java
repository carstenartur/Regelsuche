package de.regelsuche.sdk.optimization.trees;

import static de.regelsuche.scalar.ExactRational.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.trees.RecursiveTreeCapacity;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecursiveTreeSdkTest {
    @Test void sdkDiscoversAndIndependentlyVerifiesARecursiveTree() {
        var request = new RecursiveTreeCapacity.Request(List.of(3,4),List.of(1,2),List.of(2,3),parse("1/2"),ONE,10);
        var budget = new OptimizationBudget(1_000_000,10_000,100,10_000);
        var result = RecursiveTreeSdk.search(request,budget,() -> false);
        assertTrue(result.complete());
        var certificate = result.certificate().orElseThrow();
        assertTrue(RecursiveTreeSdk.verify(certificate.source(),certificate,budget,() -> false).valid());
        assertEquals(parse("1/2"),certificate.potentialUpperBound());
        assertTrue(RecursiveTreeSdk.search(request,budget,() -> true).certificate().isEmpty());
    }
}
