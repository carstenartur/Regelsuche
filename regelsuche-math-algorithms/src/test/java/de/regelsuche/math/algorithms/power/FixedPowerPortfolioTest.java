package de.regelsuche.math.algorithms.power;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class FixedPowerPortfolioTest {
    private static final IterationLimits LIMITS = new IterationLimits(1_000_000, 20_000, 10_000);
    private static final FixedPowerCostModel COSTS = new FixedPowerCostModel(10, 1, 1, 0);
    private static final BigInteger DENSE = BigInteger.ONE.shiftLeft(127).subtract(BigInteger.ONE);
    private final FixedPowerOptimizer optimizer = new FixedPowerOptimizer();

    @Test void densePowersImproveTheModelWhileStorageAndTiesCanKeepBinary() {
        var arithmetic = optimizer.searchBest(DENSE, 6, COSTS, true, LIMITS, () -> false);
        assertTrue(arithmetic.complete());
        assertEquals(6, arithmetic.candidates().size());
        assertTrue(arithmetic.selectedWidth() > 1);
        assertTrue(arithmetic.selectedCost().orElseThrow().score()
                .compareTo(arithmetic.candidates().getFirst().score()) < 0);
        var storage = optimizer.searchBest(DENSE, 6,
                new FixedPowerCostModel(1, 1, 0, 10_000), true, LIMITS, () -> false);
        assertTrue(storage.complete());
        assertEquals(1, storage.selectedWidth());
        for (var exponent : new BigInteger[]{BigInteger.ZERO, BigInteger.ONE, BigInteger.valueOf(65537), DENSE}) {
            var tied = optimizer.searchBest(exponent, 6, new FixedPowerCostModel(0, 0, 0, 0),
                    true, LIMITS, () -> false);
            assertTrue(tied.complete());
            assertEquals(1, tied.selectedWidth());
            assertEquals(optimizer.search(exponent, LIMITS, () -> false).plan(), tied.plan());
        }
    }

    @Test void reportedOperationsAndLiveSlotsMatchTheIndependentCompilerAndExecution() {
        for (var exponent : new BigInteger[]{BigInteger.ZERO, BigInteger.ONE, BigInteger.TWO,
                BigInteger.valueOf(31), BigInteger.valueOf(255), BigInteger.valueOf(65537), DENSE}) {
            var selection = optimizer.searchBest(exponent, 6, COSTS, true, LIMITS, () -> false);
            assertTrue(selection.complete());
            for (var cost : selection.candidates()) {
                var plan = optimizer.searchWindowed(exponent, cost.width(), LIMITS, () -> false).plan().orElseThrow();
                var compiled = CompiledPower.compile(exponent, plan, true, LIMITS, () -> false).schedule().orElseThrow();
                var multiplies = new AtomicInteger();
                var squares = new AtomicInteger();
                // The additive monoid gives an independent execution oracle with no large powers.
                var execution = compiled.execute(BigInteger.ZERO, BigInteger.ONE, (a, b) -> {
                    multiplies.incrementAndGet();
                    return a.add(b);
                }, a -> {
                    squares.incrementAndGet();
                    return a.shiftLeft(1);
                }, LIMITS, () -> false);
                assertEquals(exponent, execution.value().orElseThrow());
                assertEquals(multiplies.get(), cost.multiplications());
                assertEquals(squares.get(), cost.squares());
                assertEquals(compiled.slotCount(), cost.liveSlots());
                assertTrue(selection.selectedCost().orElseThrow().score().compareTo(cost.score()) <= 0);
            }
        }
    }

    @Test void selectedPlansExecuteInCompositeRingsAndNoncommutativeMatrixMonoids() {
        var modulus = BigInteger.valueOf(35);
        for (int n : new int[]{0, 1, 2, 31, 127}) {
            var exponent = BigInteger.valueOf(n);
            var selection = optimizer.searchBest(exponent, 6, COSTS, true, LIMITS, () -> false);
            var compiled = CompiledPower.compile(exponent, selection.plan().orElseThrow(), true,
                    LIMITS, () -> false).schedule().orElseThrow();
            for (int base : new int[]{0, 2, 7, 34}) {
                var value = BigInteger.valueOf(base);
                var result = compiled.execute(BigInteger.ONE, value, (a, b) -> a.multiply(b).mod(modulus),
                        a -> a.multiply(a).mod(modulus), LIMITS, () -> false);
                assertEquals(value.modPow(exponent, modulus), result.value().orElseThrow());
            }
            var base = new Matrix(1, 2, 3, 5);
            Matrix expected = Matrix.IDENTITY;
            for (int i = 0; i < n; i++) expected = expected.multiply(base);
            var matrix = compiled.execute(Matrix.IDENTITY, base, Matrix::multiply,
                    a -> a.multiply(a), LIMITS, () -> false);
            assertEquals(expected, matrix.value().orElseThrow());
        }
    }

    @Test void exactCostAccumulationCannotOverflowLongWeights() {
        long weight = Long.MAX_VALUE;
        var result = optimizer.searchBest(DENSE, 6, new FixedPowerCostModel(weight, weight, weight, weight),
                true, LIMITS, () -> false);
        assertTrue(result.complete());
        for (var cost : result.candidates()) {
            long units = 2L * (cost.multiplications() + cost.squares()) + cost.liveSlots();
            assertEquals(BigInteger.valueOf(weight).multiply(BigInteger.valueOf(units)), cost.score());
            assertTrue(cost.score().compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0);
        }
    }

    @Test void allCandidatesShareTheWorkBudgetAndKeepOnlyFullyCheckedPartialWinners() {
        var full = optimizer.searchBest(DENSE, 6, COSTS, true, LIMITS, () -> false);
        long available = full.work() / 2;
        var partial = optimizer.searchBest(DENSE, 6, COSTS, true, LIMITS.withMaximumWork(available), () -> false);
        assertFalse(partial.complete());
        assertEquals("WORK_LIMIT", partial.reason());
        assertTrue(partial.work() <= available);
        assertFalse(partial.candidates().isEmpty());
        assertTrue(partial.candidates().size() < full.candidates().size());
        assertTrue(new FixedPowerVerifier().verify(DENSE, partial.plan().orElseThrow(), true,
                LIMITS, () -> false).verified());
        assertTrue(partial.selectedCost().orElseThrow().score()
                .compareTo(partial.candidates().getFirst().score()) <= 0);
        assertThrows(UnsupportedOperationException.class, () -> partial.candidates().clear());
    }

    @Test void retainedAndCurrentPlansShareTheStateLimit() {
        var result = optimizer.searchBest(DENSE, 6, COSTS, true,
                new IterationLimits(LIMITS.maximumWork(), 2_000, LIMITS.timeoutMillis()), () -> false);
        assertFalse(result.complete());
        assertEquals("STATE_LIMIT", result.reason());
        assertEquals(1, result.candidates().size());
        assertEquals(1, result.selectedWidth());
        assertTrue(result.plan().isPresent());
        var empty = optimizer.searchBest(DENSE, 6, COSTS, true,
                new IterationLimits(LIMITS.maximumWork(), 1, LIMITS.timeoutMillis()), () -> false);
        assertEquals("STATE_LIMIT", empty.reason());
        assertTrue(empty.plan().isEmpty());
    }

    @Test void cancellationCanRetainAnEarlierCheckedPlanAndFalsePremisesNeverReturnOne() {
        var calls = new AtomicInteger();
        assertTrue(optimizer.searchBest(DENSE, 1, COSTS, true, LIMITS, () -> {
            calls.incrementAndGet();
            return false;
        }).complete());
        int firstCandidateCalls = calls.get();
        calls.set(0);
        var stopped = optimizer.searchBest(DENSE, 6, COSTS, true, LIMITS,
                () -> calls.incrementAndGet() > firstCandidateCalls);
        assertEquals("CANCELLED", stopped.reason());
        assertFalse(stopped.complete());
        assertTrue(stopped.plan().isPresent());
        assertEquals(1, stopped.candidates().size());
        var immediate = optimizer.searchBest(DENSE, 6, COSTS, true, LIMITS, () -> true);
        assertEquals("CANCELLED", immediate.reason());
        assertTrue(immediate.plan().isEmpty());
        var falsePremise = optimizer.searchBest(DENSE, 6, COSTS, false, LIMITS, () -> false);
        assertEquals("TOTAL_ASSOCIATIVE_MULTIPLICATION_WITH_IDENTITY_REQUIRED", falsePremise.reason());
        assertTrue(falsePremise.plan().isEmpty());
        assertEquals("POWER_EXPONENT_LIMIT", optimizer.searchBest(BigInteger.valueOf(-1), 6,
                COSTS, true, LIMITS, () -> false).reason());
        assertThrows(IllegalArgumentException.class,
                () -> optimizer.searchBest(DENSE, 7, COSTS, true, LIMITS, () -> false));
        assertThrows(IllegalArgumentException.class, () -> new FixedPowerCostModel(-1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new FixedPowerCostModel(0, -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new FixedPowerCostModel(0, 0, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new FixedPowerCostModel(0, 0, 0, -1));
    }

    private record Matrix(int a, int b, int c, int d) {
        static final Matrix IDENTITY = new Matrix(1, 0, 0, 1);
        Matrix multiply(Matrix other) {
            return new Matrix((a * other.a + b * other.c) % 101, (a * other.b + b * other.d) % 101,
                    (c * other.a + d * other.c) % 101, (c * other.b + d * other.d) % 101);
        }
    }
}
