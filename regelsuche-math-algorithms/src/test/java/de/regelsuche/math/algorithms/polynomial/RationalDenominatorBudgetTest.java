package de.regelsuche.math.algorithms.polynomial;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Invert;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Square;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Step;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearch.Request;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearchTest.c;
import static de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearchTest.real;
import static de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearchTest.request;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RationalDenominatorBudgetTest {
    private static final IterationLimits LIMITS = new IterationLimits(1_000_000, 10_000, 10_000);
    private static final Request SOURCE = request(real(2, 1), BigInteger.valueOf(11));

    @Test
    void inferenceSharesItsBudgetWithTheFinalSourceBoundReplay() {
        var square = real(4, 7, 5, 9, 1);
        var cube = real(8, 10, 7, 9, 9, 8, 1);
        var result = RationalDenominatorSearch.inferAndSearch(square, cube, LIMITS, () -> false);
        var verified = result.verified().orElseThrow();
        assertEquals(BigInteger.valueOf(11), verified.certificate().source().modulus());
        assertEquals(real(2, 10, 1), verified.certificate().commonBase().denominator());
        var exact = RationalDenominatorSearch.inferAndSearch(square, cube,
            LIMITS.withMaximumWork(result.work()), () -> false);
        assertTrue(exact.verified().isPresent());
        var shortResult = RationalDenominatorSearch.inferAndSearch(square, cube,
            LIMITS.withMaximumWork(result.work() - 1), () -> false);
        assertEquals("WORK_LIMIT", shortResult.reason());
        assertTrue(shortResult.verified().isEmpty());
        assertEquals("CANCELLED", RationalDenominatorSearch.inferAndSearch(square, cube, LIMITS, () -> true).reason());
        assertEquals("NO_MODULUS_PROPOSAL", RationalDenominatorSearch.inferAndSearch(
            real(4, 4, 1), real(8, 12, 6, 1), LIMITS, () -> false).reason());
    }

    @Test
    void searchReplayAndExecutionHonorTheirExactWorkBoundary() {
        var full = RationalDenominatorSearch.search(SOURCE, LIMITS, () -> false);
        var verified = full.verified().orElseThrow();
        var exact = RationalDenominatorSearch.search(SOURCE, LIMITS.withMaximumWork(full.work()), () -> false);
        assertEquals(full.work(), exact.work());
        assertTrue(exact.verified().isPresent());
        var shortSearch = RationalDenominatorSearch.search(SOURCE, LIMITS.withMaximumWork(full.work() - 1), () -> false);
        assertTrue(shortSearch.verified().isEmpty());
        assertEquals("WORK_LIMIT", shortSearch.reason());

        var replay = RationalDenominatorSearch.verify(SOURCE, verified.certificate(), LIMITS, () -> false);
        assertTrue(replay.verified().isPresent());
        assertTrue(full.work() > replay.work());
        assertTrue(RationalDenominatorSearch.verify(SOURCE, verified.certificate(),
            LIMITS.withMaximumWork(replay.work()), () -> false).verified().isPresent());
        assertEquals("WORK_LIMIT", RationalDenominatorSearch.verify(SOURCE, verified.certificate(),
            LIMITS.withMaximumWork(replay.work() - 1), () -> false).reason());

        var execution = RationalDenominatorSearch.evaluate(verified, c(1, 2), LIMITS, () -> false);
        assertTrue(execution.values().isPresent());
        assertTrue(RationalDenominatorSearch.evaluate(verified, c(1, 2),
            LIMITS.withMaximumWork(execution.work()), () -> false).values().isPresent());
        var shortExecution = RationalDenominatorSearch.evaluate(verified, c(1, 2),
            LIMITS.withMaximumWork(execution.work() - 1), () -> false);
        assertEquals("WORK_LIMIT", shortExecution.reason());
        assertTrue(shortExecution.values().isEmpty());
    }

    @Test
    void cancellationStopsBeforeAndDuringArithmetic() {
        var cancelled = RationalDenominatorSearch.search(SOURCE, LIMITS, () -> true);
        assertEquals("CANCELLED", cancelled.reason());
        assertEquals(0, cancelled.work());
        assertTrue(cancelled.verified().isEmpty());
        var checks = new AtomicInteger();
        var interrupted = RationalDenominatorSearch.search(SOURCE, LIMITS, () -> checks.incrementAndGet() > 25);
        assertEquals("CANCELLED", interrupted.reason());
        assertTrue(interrupted.work() > 0);
        assertTrue(interrupted.verified().isEmpty());
        var verified = RationalDenominatorSearch.search(SOURCE, LIMITS, () -> false).verified().orElseThrow();
        assertEquals("CANCELLED", RationalDenominatorSearch.verify(SOURCE, verified.certificate(),
            LIMITS, () -> true).reason());
        assertEquals("CANCELLED", RationalDenominatorSearch.evaluate(verified, c(2, 0), LIMITS, () -> true).reason());
    }

    @Test
    void insufficientStorageAndOversizedScalarsRemainResourceStops() {
        var storage = RationalDenominatorSearch.search(SOURCE, new IterationLimits(1_000_000, 1, 10_000), () -> false);
        assertEquals("TERM_LIMIT", storage.reason());
        BigInteger huge = BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS);
        Request tooLarge = new Request(List.of(new Coefficient(huge, BigInteger.ZERO), c(4, 0), c(1, 0)),
            SOURCE.cubeDenominator(), SOURCE.modulus());
        assertEquals("RUNTIME_BIT_LIMIT", RationalDenominatorSearch.search(tooLarge, LIMITS, () -> false).reason());
        Request largeModulus = new Request(SOURCE.squareDenominator(), SOURCE.cubeDenominator(), huge);
        assertEquals("RUNTIME_BIT_LIMIT", RationalDenominatorSearch.search(largeModulus, LIMITS, () -> false).reason());
        for (BigInteger modulus : List.of(BigInteger.ZERO, BigInteger.ONE, BigInteger.valueOf(-3))) {
            Request invalid = new Request(SOURCE.squareDenominator(), SOURCE.cubeDenominator(), modulus);
            assertEquals("INVALID_MODULUS", RationalDenominatorSearch.search(invalid, LIMITS, () -> false).reason());
        }
    }

    @Test
    void unboundedReplayExponentsStopWithoutMathematicalRejection() {
        var original = RationalDenominatorSearch.search(SOURCE, LIMITS, () -> false)
            .verified().orElseThrow().certificate();
        var steps = new ArrayList<Step>();
        for (int i = 0; i < 63; i++) steps.add(new Square(i));
        steps.add(new Invert(63));
        var oversized = new RationalDenominatorPlan(SOURCE, original.commonBase(), steps, List.of(63, 64));
        var result = RationalDenominatorSearch.verify(SOURCE, oversized, LIMITS, () -> false);
        assertEquals("SCHEDULE_EXPONENT_LIMIT", result.reason());
        assertTrue(result.verified().isEmpty());
    }
}
