package de.regelsuche.math.algorithms.modular;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** A conditional exact remainder theorem; source bindings, effects and input bounds need separate evidence. */
public final class BarrettReduction {
    public static final int MAX_MODULUS_BITS = 4096;
    private BarrettReduction() { }

    /** q=(x*reciprocal)>>shiftBits, r=x-q*modulus, followed by two sequential r>=modulus subtractions. */
    public record Parameters(BigInteger modulus, int shiftBits, BigInteger reciprocal, int corrections) {
        public Parameters { exact(modulus); exact(reciprocal); }
    }

    /** Inclusive bounds, not a declaration that the caller has established them. */
    public record Interval(BigInteger minimum, BigInteger maximum) {
        public Interval { exact(minimum); exact(maximum); }
    }

    public record Request(Parameters parameters, Interval input) {
        public Request { Objects.requireNonNull(parameters); Objects.requireNonNull(input); }
    }

    /** Only the independent checker can construct this conditional theorem. */
    public static final class Verified {
        private final Request request;
        private Verified(Request request) { this.request = request; }
        public Request request() { return request; }
        public int maximumQuotientDeficit() { return 2; }
    }

    public record Result(Optional<Verified> verified, String reason, long work) { }

    /**
     * With R=2^(2K), K=bitLength(p), mu=floor(R/p), write delta=R-mu*p in [0,p).
     * For 0<=x<2p^2, 0<=x/p-x*mu/R=x*delta/(pR)<2p^2/R<2.
     * Thus floor(x/p)-2 <= q <= floor(x/p), and 0<=r<3p. Two exact >= corrections
     * leave the unique representative in [0,p). Neither primality nor oddness is required.
     */
    public static Result verify(Request request, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(1); work.cells(16);
            var parameters = Objects.requireNonNull(request).parameters();
            BigInteger p = work.check(parameters.modulus());
            BigInteger mu = work.check(parameters.reciprocal());
            BigInteger low = work.check(request.input().minimum()), high = work.check(request.input().maximum());
            int bits = p.bitLength();
            if (p.compareTo(BigInteger.ONE) <= 0 || bits > MAX_MODULUS_BITS
                    || parameters.shiftBits() != 2 * bits || parameters.corrections() != 2)
                return rejected(work, "BARRETT_PARAMETERS");
            if (mu.signum() < 0 || mu.bitLength() > 2 * bits + 1 || low.signum() < 0 || low.compareTo(high) > 0)
                return rejected(work, "BARRETT_INPUT_OR_RECIPROCAL");
            work.charge(1L + bits / Long.SIZE);
            BigInteger range = work.check(p.multiply(p).shiftLeft(1));
            if (high.compareTo(range) >= 0) return rejected(work, "BARRETT_INPUT_RANGE");
            work.charge(1L + 2L * bits / Long.SIZE);
            BigInteger radix = work.check(BigInteger.ONE.shiftLeft(parameters.shiftBits()));
            BigInteger expected = work.check(radix.divide(p));
            if (!mu.equals(expected)) return rejected(work, "BARRETT_RECIPROCAL");
            // Replay the inequality with exact integer endpoints as well as the parameter equality.
            work.charge(1L + 3L * bits / Long.SIZE);
            BigInteger delta = work.check(radix.subtract(mu.multiply(p)));
            BigInteger errorNumerator = work.check(high.multiply(delta));
            BigInteger twiceDenominator = work.check(p.multiply(radix).shiftLeft(1));
            if (delta.signum() < 0 || delta.compareTo(p) >= 0 || errorNumerator.compareTo(twiceDenominator) >= 0)
                return rejected(work, "BARRETT_QUOTIENT_BOUND");
            work.charge(1);
            return new Result(Optional.of(new Verified(request)), "CONDITIONAL_CANONICAL_REMAINDER", work.used());
        } catch (CertificateWork.Stop stop) {
            return rejected(work, stop.getMessage());
        }
    }

    private static Result rejected(CertificateWork work, String reason) {
        return new Result(Optional.empty(), reason, work.used());
    }

    private static void exact(BigInteger value) {
        if (value == null || value.getClass() != BigInteger.class)
            throw new IllegalArgumentException("EXACT_BIG_INTEGER_REQUIRED");
    }
}
