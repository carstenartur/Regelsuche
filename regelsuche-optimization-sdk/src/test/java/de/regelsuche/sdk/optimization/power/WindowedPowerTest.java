package de.regelsuche.sdk.optimization.power;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.math.BigInteger;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class WindowedPowerTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(100_000, 2_000, 8, 5_000);
    private final FixedPowerOptimizer optimizer = new FixedPowerOptimizer();
    private final FixedPowerVerifier verifier = new FixedPowerVerifier();

    @Test void everyWidthReplaysForIdentitySparseAndDenseExponents() {
        Random random = new Random(752443L);
        for (int i = 0; i < 96; i++) {
            BigInteger exponent = i < 64 ? BigInteger.valueOf(i) : new BigInteger(381, random);
            for (int width = 1; width <= 6; width++) {
                var plan = optimizer.searchWindowed(exponent, width, BUDGET, CancellationToken.NONE).plan().orElseThrow();
                assertTrue(verifier.verify(exponent, plan, true, BUDGET, CancellationToken.NONE).verified());
            }
        }
        BigInteger dense = BigInteger.ONE.shiftLeft(381).subtract(BigInteger.ONE);
        var windowed = optimizer.searchWindowed(dense, 4, BUDGET, CancellationToken.NONE).plan().orElseThrow();
        var binary = optimizer.search(dense, BUDGET, CancellationToken.NONE).plan().orElseThrow();
        assertTrue(windowed.multiplications().size() < binary.multiplications().size());
    }

    @Test void profilesBindTheBackendAndTheOrderedPublicExponents() {
        String backend = "aa".repeat(32);
        var powers = List.of(BigInteger.ZERO, BigInteger.TEN);
        for (int width = 0; width <= 6; width++) {
            var profile = new FixedPowerProfile(backend, powers, width);
            String encoded = profile.encode();
            assertEquals(profile, FixedPowerProfile.restore(encoded, backend, powers).orElseThrow());
            assertTrue(FixedPowerProfile.restore(encoded, "bb".repeat(32), powers).isEmpty());
            assertTrue(FixedPowerProfile.restore(encoded, backend, powers.reversed()).isEmpty());
            assertTrue(FixedPowerProfile.restore(encoded.replace("v1/", "v2/"), backend, powers).isEmpty());
            assertTrue(FixedPowerProfile.restore(encoded + "7", backend, powers).isEmpty());
        }
        assertThrows(IllegalArgumentException.class, () -> new FixedPowerProfile("arbitrary name", powers, 1));
        assertThrows(IllegalArgumentException.class, () -> new FixedPowerProfile(backend, List.of(), 0));
        assertThrows(IllegalArgumentException.class, () -> new FixedPowerProfile(backend, powers, 8));
        assertThrows(IllegalArgumentException.class, () -> new FixedPowerProfile(backend,
                java.util.Collections.nCopies(33, BigInteger.TEN), 1));
        assertTrue(FixedPowerProfile.restore(null, backend, powers).isEmpty());
        assertTrue(FixedPowerProfile.restore("", backend, powers).isEmpty());
        assertTrue(FixedPowerProfile.restore("0".repeat(35_000), backend, powers).isEmpty());
    }

    @Test void sparseExponentsDoNotPayForUnusedOddPowersAndBoundsApply() {
        BigInteger sparse = BigInteger.ONE.shiftLeft(137);
        var windowed = optimizer.searchWindowed(sparse, 6, BUDGET, CancellationToken.NONE).plan().orElseThrow();
        assertEquals(137, windowed.multiplications().size());
        assertThrows(IllegalArgumentException.class, () -> optimizer.searchWindowed(sparse, 7, BUDGET, CancellationToken.NONE));
        assertEquals("CANCELLED", optimizer.searchWindowed(sparse, 3, BUDGET, () -> true).reason());
        assertEquals("STATE_LIMIT", optimizer.searchWindowed(sparse, 4,
                new OptimizationBudget(100_000, 5, 1, 5_000), CancellationToken.NONE).reason());
        assertEquals("WORK_LIMIT", optimizer.searchWindowed(sparse, 4,
                new OptimizationBudget(3, 200, 1, 5_000), CancellationToken.NONE).reason());
    }
}
