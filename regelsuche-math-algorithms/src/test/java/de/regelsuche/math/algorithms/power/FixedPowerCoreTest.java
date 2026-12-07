package de.regelsuche.math.algorithms.power;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.List;
import org.junit.jupiter.api.Test;

class FixedPowerCoreTest {
    private static final IterationLimits LIMITS = new IterationLimits(20000, 500, 5000);

    @Test void everyWindowExecutesInACompositeRingIncludingIdentity() {
        var modulus = BigInteger.valueOf(35);
        for (int exponent : new int[]{0, 1, 2, 15, 123, 65537}) {
            for (int width = 1; width <= 6; width++) {
                var n = BigInteger.valueOf(exponent);
                var plan = new FixedPowerOptimizer().searchWindowed(n, width, LIMITS, () -> false).plan().orElseThrow();
                var schedule = CompiledPower.compile(n, plan, true, LIMITS, () -> false).schedule().orElseThrow();
                var result = schedule.execute(BigInteger.ONE, BigInteger.TWO, (a,b) -> a.multiply(b).mod(modulus),
                        a -> a.multiply(a).mod(modulus), LIMITS, () -> false);
                assertEquals(BigInteger.TWO.modPow(n, modulus), result.value().orElseThrow());
            }
        }
    }

    @Test void compilationRejectsInvalidReferencesFalsePremisesAndResourceStops() {
        var bad = new FixedPowerPlan(BigInteger.TWO, List.of(new FixedPowerPlan.Multiplication(2, 1)), 2);
        assertEquals("POWER_FORWARD_OR_INVALID_REFERENCE", CompiledPower.compile(BigInteger.TWO,bad,true,LIMITS,()->false).reason());
        assertEquals("TOTAL_ASSOCIATIVE_MULTIPLICATION_WITH_IDENTITY_REQUIRED", CompiledPower.compile(BigInteger.TWO,bad,false,LIMITS,()->false).reason());
        assertEquals("CANCELLED", CompiledPower.compile(BigInteger.TWO,bad,true,LIMITS,()->true).reason());
        var optimizer = new FixedPowerOptimizer();
        assertEquals("STATE_LIMIT", optimizer.search(BigInteger.TEN,new IterationLimits(100,1,1000),()->false).reason());
        assertEquals("WORK_LIMIT", optimizer.search(BigInteger.TEN,new IterationLimits(1,100,1000),()->false).reason());
    }

    @Test void rejectsInsufficientCompilerCapacityBeforeChargingForReplay() {
        var identity = new FixedPowerPlan(BigInteger.ZERO, List.of(), 0);
        var limits = new IterationLimits(100, 1, 5000);
        var stopped = CompiledPower.compile(BigInteger.ZERO, identity, true, limits, () -> false);
        assertEquals("STATE_LIMIT", stopped.reason());
        assertEquals(4, stopped.work()); // Only the two exponent checks.
        assertEquals("POWER_SOURCE_MISMATCH", CompiledPower.compile(BigInteger.ONE, identity, true, limits, () -> false).reason());
        assertEquals("TOTAL_ASSOCIATIVE_MULTIPLICATION_WITH_IDENTITY_REQUIRED",
                CompiledPower.compile(BigInteger.ZERO, identity, false, limits, () -> false).reason());
        assertEquals("CANCELLED", CompiledPower.compile(BigInteger.ZERO, identity, true, limits, () -> true).reason());
    }

    @Test void executionChecksBudgetAndCancellationBetweenUserOperations() {
        var n = BigInteger.valueOf(255);
        var plan = new FixedPowerOptimizer().search(n, LIMITS, () -> false).plan().orElseThrow();
        var compiled = CompiledPower.compile(n, plan, true, LIMITS, () -> false).schedule().orElseThrow();
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var cancelled = compiled.execute(0, 1, (a, b) -> { calls.incrementAndGet(); return a + b; },
                a -> { calls.incrementAndGet(); return 2 * a; }, LIMITS, () -> calls.get() == 1);
        assertEquals("CANCELLED", cancelled.reason());
        assertEquals(1, calls.get());
        assertEquals("STATE_LIMIT", CompiledPower.compile(n, plan, true,
                new IterationLimits(20000, plan.multiplications().size(), 5000), () -> false).reason());
        assertEquals("WORK_LIMIT", compiled.execute(0, 1, Integer::sum, a -> a + a,
                LIMITS.withMaximumWork(1), () -> false).reason());
    }

    @Test void inverseReuseBindsOriginalSuccessfulInverse() {
        var source = new UnitInverseReusePlan.Premises(BigInteger.TEN,"ring","mod35","x","x10","i",true,true);
        var plan = new UnitInverseReuseOptimizer().search(source,LIMITS,()->false).plan().orElseThrow();
        assertTrue(new UnitInverseReuseVerifier().verify(source,plan,LIMITS,()->false).verified());
        var falsePremise = new UnitInverseReusePlan.Premises(BigInteger.TEN,"ring","mod35","x","x10","i",true,false);
        assertEquals("ORIGINAL_SUCCESSFUL_TWO_SIDED_INVERSE_REQUIRED",new UnitInverseReuseVerifier().verify(falsePremise,plan,LIMITS,()->false).reason());
    }
}
