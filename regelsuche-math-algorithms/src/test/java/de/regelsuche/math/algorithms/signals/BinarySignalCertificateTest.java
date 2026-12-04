package de.regelsuche.math.algorithms.signals;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.math.algorithms.positivity.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BinarySignalCertificateTest {
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 100_000, 30_000);
    private static final BinarySignalSearch.Request SOURCE = new BinarySignalSearch.Request(5, OptionalInt.empty(), 0, 4, 1);

    @Test void rejectsSourceValueIdentityCoverageAndOptimalityMutants() {
        var c = BinarySignalSearch.search(SOURCE, 32, LIMITS, () -> false).certificate().orElseThrow();
        assertFalse(BinarySignalVerifier.verify(new BinarySignalSearch.Request(5, OptionalInt.of(1), 0, 4, 1), c, LIMITS, () -> false).valid());
        assertFalse(BinarySignalVerifier.verify(new BinarySignalSearch.Request(5, OptionalInt.empty(), 0, 4, 0), c, LIMITS, () -> false).valid());
        reject(copy(c, c.sequence(), c.autocorrelations(), c.energy().add(BigInteger.ONE), c.spectrum(), c.patches(), c.lowerPower(), c.upperPower(), c.complete()));
        var correlations = new ArrayList<>(c.autocorrelations());
        correlations.set(0, correlations.getFirst().add(BigInteger.ONE));
        reject(copy(c, c.sequence(), correlations, c.energy(), c.spectrum(), c.patches(), c.lowerPower(), c.upperPower(), c.complete()));
        var signs = new ArrayList<>(c.sequence());
        signs.set(0, 0);
        reject(copy(c, signs, c.autocorrelations(), c.energy(), c.spectrum(), c.patches(), c.lowerPower(), c.upperPower(), c.complete()));
        var terms = new TreeMap<>(c.spectrum().terms());
        terms.put(new SparsePolynomial.Exponent(0, 0), ExactRational.integer(100));
        reject(copy(c, c.sequence(), c.autocorrelations(), c.energy(), new SparsePolynomial(c.spectrum().degrees(), terms),
            c.patches(), c.lowerPower(), c.upperPower(), c.complete()));
        reject(copy(c, c.sequence(), c.autocorrelations(), c.energy(), c.spectrum(), c.patches().subList(1, c.patches().size()),
            c.lowerPower(), c.upperPower(), c.complete()));
        var first = c.patches().getFirst();
        var forged = new BernsteinPositivity.Bounds(first.source(), java.util.Collections.nCopies(first.coefficients().size(), ExactRational.ZERO),
            ExactRational.ZERO, ExactRational.ZERO);
        var patches = new ArrayList<>(c.patches());
        patches.set(0, forged);
        reject(copy(c, c.sequence(), c.autocorrelations(), c.energy(), c.spectrum(), patches, ExactRational.ZERO, ExactRational.ZERO, c.complete()));
        var initial = BinarySignalSearch.search(SOURCE, 1, LIMITS, () -> false).certificate().orElseThrow();
        var falseOptimum = copy(initial, initial.sequence(), initial.autocorrelations(), initial.energy(), initial.spectrum(), initial.patches(),
            initial.lowerPower(), initial.upperPower(), true);
        assertEquals("NOT_OPTIMAL", BinarySignalVerifier.verify(SOURCE, falseOptimum, LIMITS, () -> false).reason());
        assertThrows(UnsupportedOperationException.class, () -> c.sequence().set(0, -c.sequence().getFirst()));
    }

    @Test void workCellsBitsDeadlineAndCancellationRemainOpen() {
        var complete = BinarySignalSearch.search(SOURCE, 32, LIMITS, () -> false);
        var stopped = BinarySignalSearch.search(SOURCE, 32, new IterationLimits(complete.work() - 1, 100_000, 30_000), () -> false);
        assertNotEquals(BinarySignalSearch.Status.COMPLETE_OPTIMUM, stopped.status());
        assertTrue(stopped.work() <= complete.work() - 1);
        stopped.certificate().ifPresent(c -> assertFalse(c.complete()));
        assertEquals("TERM_LIMIT", BinarySignalSearch.search(SOURCE, 32, new IterationLimits(20_000_000, 20, 30_000), () -> false).reason());
        assertEquals("CANCELLED", BinarySignalSearch.search(SOURCE, 32, LIMITS, () -> true).reason());
        var calls = new AtomicInteger();
        var cancelled = BinarySignalSearch.search(SOURCE, 32, LIMITS, () -> calls.incrementAndGet() > 200);
        assertEquals("CANCELLED", cancelled.reason());
        assertNotEquals(BinarySignalSearch.Status.COMPLETE_OPTIMUM, cancelled.status());
        var timed = BinarySignalSearch.search(SOURCE, 32, new IterationLimits(20_000_000, 100_000, 1), () -> {
            java.util.concurrent.locks.LockSupport.parkNanos(2_000_000);
            return false;
        });
        assertEquals("TIME_LIMIT", timed.reason());
        var c = complete.certificate().orElseThrow();
        var oversized = copy(c, c.sequence(), c.autocorrelations(), BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS + 1),
            c.spectrum(), c.patches(), c.lowerPower(), c.upperPower(), c.complete());
        assertEquals("RUNTIME_BIT_LIMIT", BinarySignalVerifier.verify(SOURCE, oversized, LIMITS, () -> false).reason());
    }

    private static void reject(BinarySignalSearch.Certificate certificate) {
        assertFalse(BinarySignalVerifier.verify(SOURCE, certificate, LIMITS, () -> false).valid());
    }
    private static BinarySignalSearch.Certificate copy(BinarySignalSearch.Certificate c, List<Integer> signs,
            List<BigInteger> correlations, BigInteger energy, SparsePolynomial spectrum, List<BernsteinPositivity.Bounds> patches,
            ExactRational lower, ExactRational upper, boolean complete) {
        return new BinarySignalSearch.Certificate(c.source(), signs, correlations, energy, spectrum, patches, lower, upper, complete);
    }
}
