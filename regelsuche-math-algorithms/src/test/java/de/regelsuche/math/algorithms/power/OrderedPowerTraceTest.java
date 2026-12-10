package de.regelsuche.math.algorithms.power;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderedPowerTraceTest {
    private static final IterationLimits LIMITS = new IterationLimits(1_000_000, 4096, 10_000);

    @Test void allSmallExponentsPreserveEveryCallIncludingTheLastSquare() {
        for (int value = 0; value < 4096; value++) {
            BigInteger exponent = BigInteger.valueOf(value);
            var result = OrderedPowerTrace.specialize(exponent, LIMITS, () -> false);
            var verified = result.verified().orElseThrow();
            var actual = new ArrayList<String>();
            for (var run : verified.plan().runs()) for (int i = 0; i < run.repetitions(); i++) {
                if (run.multiply()) actual.add("M");
                actual.add("S");
            }
            var expected = new ArrayList<String>();
            for (int i = 0; i < exponent.bitLength(); i++) {
                if (exponent.testBit(i)) expected.add("M");
                expected.add("S");
            }
            assertEquals(expected, actual);
            assertEquals(exponent.bitCount(), verified.multiplications());
            assertEquals(exponent.bitLength(), verified.squares());
            assertTrue(OrderedPowerTrace.verify(exponent, verified.plan(), LIMITS, () -> false).verified().isPresent());
        }
    }

    @Test void rejectsMissingExtraReorderedOrWrongSourceIterations() {
        BigInteger exponent = BigInteger.valueOf(13);
        for (var runs : List.of(List.of(new OrderedPowerTrace.Run(true, 4)),
                List.of(new OrderedPowerTrace.Run(true, 1), new OrderedPowerTrace.Run(false, 1), new OrderedPowerTrace.Run(true, 1)),
                List.of(new OrderedPowerTrace.Run(true, 1), new OrderedPowerTrace.Run(false, 1), new OrderedPowerTrace.Run(true, 3)))) {
            assertTrue(OrderedPowerTrace.verify(exponent, new OrderedPowerTrace.Plan(exponent, runs), LIMITS, () -> false).verified().isEmpty());
        }
        var plan = OrderedPowerTrace.specialize(exponent, LIMITS, () -> false).verified().orElseThrow().plan();
        assertEquals("ORDERED_POWER_SOURCE_MISMATCH", OrderedPowerTrace.verify(BigInteger.valueOf(12), plan, LIMITS, () -> false).reason());
        assertThrows(UnsupportedOperationException.class, () -> plan.runs().clear());
    }

    @Test void boundsCancellationAndExactWorkAreObservable() {
        BigInteger exponent = BigInteger.ONE.shiftLeft(379).subtract(BigInteger.valueOf(3));
        var result = OrderedPowerTrace.specialize(exponent, LIMITS, () -> false);
        assertTrue(result.verified().isPresent());
        assertEquals(result.work(), OrderedPowerTrace.specialize(exponent,
                LIMITS.withMaximumWork(result.work()), () -> false).work());
        assertTrue(OrderedPowerTrace.specialize(exponent, LIMITS.withMaximumWork(result.work() - 1), () -> false).verified().isEmpty());
        assertEquals("CANCELLED", OrderedPowerTrace.specialize(exponent, LIMITS, () -> true).reason());
        assertEquals("STATE_LIMIT", OrderedPowerTrace.specialize(BigInteger.valueOf(5),
                new IterationLimits(1000, 1, 1000), () -> false).reason());
        assertEquals("POWER_EXPONENT_LIMIT", OrderedPowerTrace.specialize(BigInteger.valueOf(-1), LIMITS, () -> false).reason());
    }
}
