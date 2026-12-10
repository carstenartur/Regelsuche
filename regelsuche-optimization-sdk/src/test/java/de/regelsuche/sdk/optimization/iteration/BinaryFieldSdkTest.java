package de.regelsuche.sdk.optimization.iteration;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import org.junit.jupiter.api.Test;

class BinaryFieldSdkTest {
    @Test void delegatesPreparationAndIndependentSourceBoundVerification() {
        var limits = new IterationLimits(100_000, 32, 5000);
        var prepared = BinaryFieldSdk.prepare(0x11d, limits, () -> false);
        var field = prepared.verified().orElseThrow();
        assertEquals(0, field.inverseOrZero(0));
        assertEquals(1, field.multiply(61, field.inverseOrZero(61)));
        assertTrue(BinaryFieldSdk.verify(0x11d, field.plan(), limits, () -> false).verified().isPresent());
        assertTrue(BinaryFieldSdk.verify(0x11b, field.plan(), limits, () -> false).verified().isEmpty());
        assertTrue(BinaryFieldSdk.prepare(0x11b, limits, () -> true).verified().isEmpty());
        var packed = BinaryFieldSdk.preparePacked(field, 8, limits, () -> false).verified().orElseThrow();
        assertEquals(0x0101010101010101L, packed.multiply(field.inverseOrZero(61), 0x3d3d3d3d3d3d3d3dL));
        assertTrue(BinaryFieldSdk.verifyPacked(field, packed.plan(), limits, () -> false).verified().isPresent());
    }
}
