package de.regelsuche.math.algorithms.iteration;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.power.FixedPowerPlan;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BinaryFieldArithmeticTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000, 32, 5000);

    @Test void allByteValuesAndProductsMatchIndependentPolynomialOracle() {
        for (int modulus : new int[] {0x11b, 0x11d, 0x187}) {
            var prepared = BinaryFieldArithmetic.prepare(modulus, LIMITS, () -> false);
            var field = prepared.verified().orElseThrow(() -> new AssertionError(prepared.reason()));
            assertEquals(8, field.degree());
            assertEquals(255, field.mask());
            var plan = field.plan();
            assertTrue(BinaryFieldArithmetic.verify(modulus, plan, LIMITS, () -> false).verified().isPresent());
            assertEquals(11, plan.inverse().multiplications().size());
            assertEquals(7, plan.inverse().multiplications().stream().filter(step -> step.left() == step.right()).count());
            for (int x = 0; x < 256; x++) {
                assertEquals(product(x, x, modulus), field.square(x));
                assertEquals(power(x, 254, modulus), field.inverseOrZero(x));
                assertEquals(x == 0 ? 0 : 1, product(x, field.inverseOrZero(x), modulus));
                assertEquals(field.square(x), field.square(x - 256));
                assertEquals(field.inverseOrZero(x), field.inverseOrZero(x + 256));
                for (int y = 0; y < 256; y++) {
                    int expected = product(x, y, modulus);
                    assertEquals(expected, field.multiply(x, y));
                    assertEquals(expected, field.multiply(x - 256, y + 256));
                }
            }
        }
    }

    @Test void smallerFieldsAndAllDegreeEightPolynomialChoices() {
        for (int modulus : new int[] {7, 11, 19, 37, 67, 131}) {
            var result = BinaryFieldArithmetic.prepare(modulus, LIMITS, () -> false);
            var field = result.verified().orElseThrow(() -> new AssertionError(result.reason()));
            for (int value = 0; value <= field.mask(); value++) {
                assertEquals(product(value, value, modulus), field.square(value));
                assertEquals(power(value, field.mask() - 1, modulus), field.inverseOrZero(value));
            }
        }
        int fields = 0;
        for (int modulus = 256; modulus < 512; modulus++)
            if (BinaryFieldArithmetic.prepare(modulus, LIMITS, () -> false).verified().isPresent()) fields++;
        assertEquals(30, fields);
    }

    @Test void rejectsSourceChangesColumnMutationsAndFalsePowers() {
        var plan = BinaryFieldArithmetic.prepare(0x11b, LIMITS, () -> false).verified().orElseThrow().plan();
        assertTrue(BinaryFieldArithmetic.verify(0x11d, plan, LIMITS, () -> false).verified().isEmpty());
        for (int column = 0; column < 8; column++) {
            var altered = new ArrayList<>(plan.squareColumns());
            altered.set(column, altered.get(column) ^ 1);
            assertTrue(BinaryFieldArithmetic.verify(0x11b, new BinaryFieldArithmetic.Plan(0x11b, altered, plan.inverse()),
                LIMITS, () -> false).verified().isEmpty());
        }
        for (var inverse : List.of(new FixedPowerPlan(BigInteger.valueOf(254), plan.inverse().multiplications(), 1),
                new FixedPowerPlan(BigInteger.valueOf(253), plan.inverse().multiplications(), plan.inverse().resultIndex()))) {
            var altered = new BinaryFieldArithmetic.Plan(0x11b, plan.squareColumns(), inverse);
            assertTrue(BinaryFieldArithmetic.verify(0x11b, altered, LIMITS, () -> false).verified().isEmpty());
        }
        for (int modulus : new int[] {0, 1, 3, 0x100, 0x105, 0x200, -1, Integer.MAX_VALUE})
            assertTrue(BinaryFieldArithmetic.prepare(modulus, LIMITS, () -> false).verified().isEmpty());
    }

    @Test void budgetAndCancellationNeverReturnAnUncheckedPlan() {
        assertTrue(BinaryFieldArithmetic.prepare(0x11b, new IterationLimits(12, 32, 5000), () -> false).verified().isEmpty());
        assertTrue(BinaryFieldArithmetic.prepare(0x11b, new IterationLimits(100_000, 7, 5000), () -> false).verified().isEmpty());
        assertEquals("CANCELLED", BinaryFieldArithmetic.prepare(0x11b, LIMITS, () -> true).reason());
        var calls = new AtomicInteger();
        assertTrue(BinaryFieldArithmetic.prepare(0x11b, LIMITS, () -> calls.incrementAndGet() > 100).verified().isEmpty());
        assertTrue(calls.get() > 100);
        Thread.currentThread().interrupt();
        try { assertEquals("CANCELLED", BinaryFieldArithmetic.prepare(0x11b, LIMITS, () -> false).reason()); }
        finally { Thread.interrupted(); }
    }

    @Test void explicitDomainAndSquareProjectionRejectChangedIdentityAndColumns() {
        var domain = BinaryFieldArithmetic.verifyDomain(0x11b, 8, LIMITS, () -> false).verified().orElseThrow();
        assertTrue(BinaryFieldArithmetic.verifyDomain(0x11b, 7, LIMITS, () -> false).verified().isEmpty());
        assertTrue(BinaryFieldArithmetic.verifyDomain(0x101, 8, LIMITS, () -> false).verified().isEmpty());
        var columns = BinaryFieldArithmetic.prepare(0x11b, LIMITS, () -> false).verified().orElseThrow().plan().squareColumns();
        assertTrue(BinaryFieldArithmetic.verifySquareMap(domain, columns, LIMITS, () -> false).verified());
        var changed = new ArrayList<>(columns); changed.set(0, changed.getFirst() ^ 1);
        assertFalse(BinaryFieldArithmetic.verifySquareMap(domain, changed, LIMITS, () -> false).verified());
    }

    @Test void interruptedNestedSynthesisRetainsItsCompletedWork() {
        var atNestedEntry = interruptedAfter(10);
        var insideSynthesis = interruptedAfter(20);
        assertTrue(insideSynthesis.work() > atNestedEntry.work(), "Completed nested work cannot disappear at cancellation");
    }

    private static BinaryFieldArithmetic.Result interruptedAfter(int boundary) {
        var calls = new AtomicInteger();
        var result = BinaryFieldArithmetic.prepare(0x11b, LIMITS, () -> calls.incrementAndGet() > boundary);
        assertEquals("CANCELLED", result.reason()); assertTrue(result.verified().isEmpty());
        return result;
    }

    private static int power(int base, int exponent, int modulus) {
        int result = 1;
        for (int i = 0; i < exponent; i++) result = product(result, base, modulus);
        return result;
    }
    private static int product(int x, int y, int modulus) {
        int value = 0;
        for (int bit = 0; bit < 8; bit++) if ((x & (1 << bit)) != 0) value ^= y << bit;
        for (int bit = 15; bit >= 31 - Integer.numberOfLeadingZeros(modulus); bit--)
            if ((value & (1 << bit)) != 0) value ^= modulus << (bit - (31 - Integer.numberOfLeadingZeros(modulus)));
        return value;
    }
}
