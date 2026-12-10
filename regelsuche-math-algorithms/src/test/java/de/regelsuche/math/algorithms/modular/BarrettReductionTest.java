package de.regelsuche.math.algorithms.modular;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.modular.BarrettReduction.Interval;
import de.regelsuche.math.algorithms.modular.BarrettReduction.Parameters;
import de.regelsuche.math.algorithms.modular.BarrettReduction.Request;
import java.math.BigInteger;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BarrettReductionTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000, 128, 10_000);

    @Test void allSmallPrimeCompositeAndEvenModuliMatchIndependentDivisionIncludingExactMultiples() {
        boolean needsBothCorrections = false;
        for (int p = 2; p < 98; p++) {
            var request = request(BigInteger.valueOf(p));
            var proof = BarrettReduction.verify(request, LIMITS, () -> false).verified().orElseThrow();
            assertEquals(request, proof.request()); assertEquals(2, proof.maximumQuotientDeficit());
            for (int x = 0; x < 2 * p * p; x++) {
                BigInteger value = BigInteger.valueOf(x);
                BigInteger initial = value.subtract(value.multiply(request.parameters().reciprocal())
                    .shiftRight(request.parameters().shiftBits()).multiply(request.parameters().modulus()));
                needsBothCorrections |= initial.compareTo(BigInteger.valueOf(2L * p)) >= 0;
                assertEquals(BigInteger.valueOf(x % p), execute(request.parameters(), value));
            }
        }
        assertTrue(needsBothCorrections, "The panel must distinguish one correction from two");
        var exact = request(BigInteger.valueOf(43));
        assertEquals(BigInteger.ZERO, execute(exact.parameters(), BigInteger.valueOf(43)));
        assertNotEquals(BigInteger.ZERO, executeWithStrictComparison(exact.parameters(), BigInteger.valueOf(43)));
    }

    @Test void boundedLargeModuliIncludeEndpointsWithoutPrimeOrOddnessAssumptions() {
        var random = new Random(0xba77e77L);
        for (int bits : new int[] {127, 381, 4096}) for (BigInteger p : List.of(
                BigInteger.ONE.shiftLeft(bits - 1), BigInteger.ONE.shiftLeft(bits).subtract(BigInteger.valueOf(17)))) {
            var request = request(p); assertTrue(BarrettReduction.verify(request, LIMITS, () -> false).verified().isPresent());
            for (BigInteger x : List.of(BigInteger.ZERO, p, p.multiply(p), request.input().maximum(),
                    new BigInteger(2 * bits - 2, random))) assertEquals(x.mod(p), execute(request.parameters(), x));
        }
    }

    @Test void alteredReciprocalWidthCorrectionsAndInputIntervalsNeverAcquireACertificate() {
        var original = request(BigInteger.valueOf(59)); var p = original.parameters();
        for (Parameters changed : List.of(new Parameters(p.modulus(), p.shiftBits() + 1, p.reciprocal(), 2),
                new Parameters(p.modulus(), p.shiftBits() - 2, p.reciprocal(), 2),
                new Parameters(p.modulus(), p.shiftBits(), p.reciprocal().add(BigInteger.ONE), 2),
                new Parameters(p.modulus(), p.shiftBits(), p.reciprocal().subtract(BigInteger.ONE), 2),
                new Parameters(p.modulus(), p.shiftBits(), p.reciprocal(), 1),
                new Parameters(BigInteger.ONE, 2, BigInteger.valueOf(4), 2),
                new Parameters(BigInteger.ONE.shiftLeft(4096), 8194, BigInteger.ONE, 2)))
            assertTrue(BarrettReduction.verify(new Request(changed, original.input()), LIMITS, () -> false).verified().isEmpty());
        for (Interval changed : List.of(new Interval(BigInteger.ONE.negate(), BigInteger.ZERO),
                new Interval(BigInteger.ZERO, original.input().maximum().add(BigInteger.ONE)),
                new Interval(BigInteger.ONE, BigInteger.ZERO)))
            assertTrue(BarrettReduction.verify(new Request(p, changed), LIMITS, () -> false).verified().isEmpty());
    }

    @Test void everyWorkAndCancellationBoundaryRetainsAnUnprovedResult() {
        var request = request(BigInteger.valueOf(57));
        long work = BarrettReduction.verify(request, LIMITS, () -> false).work();
        for (long limit = 1; limit < work; limit++) {
            var result = BarrettReduction.verify(request, LIMITS.withMaximumWork(limit), () -> false);
            assertTrue(result.verified().isEmpty()); assertEquals("WORK_LIMIT", result.reason()); assertTrue(result.work() <= limit);
        }
        var polls = new AtomicInteger();
        assertTrue(BarrettReduction.verify(request, LIMITS, () -> { polls.incrementAndGet(); return false; }).verified().isPresent());
        for (int i = 1; i <= polls.get(); i++) {
            final int stop = i; var current = new AtomicInteger();
            var result = BarrettReduction.verify(request, LIMITS, () -> current.incrementAndGet() >= stop);
            assertTrue(result.verified().isEmpty()); assertEquals("CANCELLED", result.reason());
        }
        assertEquals("TERM_LIMIT", BarrettReduction.verify(request, new IterationLimits(1000, 15, 1000), () -> false).reason());
    }

    @Test void mutableNumericSubclassesCannotSupplyMetadataOrRunArithmetic() {
        var hostile = new BigInteger("43") {
            private static final long serialVersionUID = 1L;
            @Override public int bitLength() { fail("virtual metadata access"); return 0; }
        };
        assertThrows(IllegalArgumentException.class, () -> new Parameters(hostile, 12, BigInteger.valueOf(95), 2));
        assertThrows(IllegalArgumentException.class, () -> new Parameters(BigInteger.valueOf(43), 12, hostile, 2));
        assertThrows(IllegalArgumentException.class, () -> new Interval(BigInteger.ZERO, hostile));
    }

    private static Request request(BigInteger p) {
        int shift = 2 * p.bitLength();
        return new Request(new Parameters(p, shift, BigInteger.ONE.shiftLeft(shift).divide(p), 2),
            new Interval(BigInteger.ZERO, p.multiply(p).shiftLeft(1).subtract(BigInteger.ONE)));
    }
    private static BigInteger execute(Parameters parameters, BigInteger x) {
        BigInteger p = parameters.modulus();
        BigInteger r = x.subtract(x.multiply(parameters.reciprocal()).shiftRight(parameters.shiftBits()).multiply(p));
        if (r.compareTo(p) >= 0) r = r.subtract(p);
        if (r.compareTo(p) >= 0) r = r.subtract(p);
        return r;
    }
    private static BigInteger executeWithStrictComparison(Parameters parameters, BigInteger x) {
        BigInteger p = parameters.modulus();
        BigInteger r = x.subtract(x.multiply(parameters.reciprocal()).shiftRight(parameters.shiftBits()).multiply(p));
        if (r.compareTo(p) > 0) r = r.subtract(p);
        if (r.compareTo(p) > 0) r = r.subtract(p);
        return r;
    }
}
