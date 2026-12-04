package de.regelsuche.math.algorithms.signals;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Independent exact replay: original constraints, integer correlations, identities and continuum coverage. */
public final class BinarySignalVerifier {
    private BinarySignalVerifier() {}

    public record Verification(boolean valid, String reason, long work, boolean finiteOptimum) {}

    public static Verification verify(BinarySignalSearch.Request source, BinarySignalSearch.Certificate certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(1);
            if (!source.equals(certificate.source())) return rejected("SOURCE_MISMATCH", work);
            int n = source.length();
            work.cells(SignalArithmetic.cells(certificate, work) + 12L * n + 32);
            if (certificate.sequence().size() != n || certificate.autocorrelations().size() != n - 1)
                return rejected("SEQUENCE_SHAPE", work);
            if (!admissible(source, certificate.sequence(), work)) return rejected("CONSTRAINT_VIOLATION", work);
            var correlations = replayCorrelations(certificate.sequence(), work);
            var energy = BigInteger.ZERO;
            for (int k = 0; k < correlations.size(); k++) {
                if (!correlations.get(k).equals(work.check(certificate.autocorrelations().get(k))))
                    return rejected("CORRELATION_MISMATCH", work);
                work.charge(2);
                energy = work.check(energy.add(work.check(correlations.get(k).pow(2))));
            }
            if (!energy.equals(work.check(certificate.energy()))) return rejected("ENERGY_MISMATCH", work);
            if (!spectrumIdentity(n, certificate, correlations, work)) return rejected("SPECTRAL_IDENTITY", work);
            var continuumFailure = checkContinuum(source, certificate, work, cancellation);
            if (!continuumFailure.isEmpty()) return rejected(continuumFailure, work);
            if (certificate.complete() && !checkOptimum(source, energy, work)) return rejected("NOT_OPTIMAL", work);
            work.charge(0);
            return new Verification(true, certificate.complete() ? "VERIFIED_FINITE_OPTIMUM" : "VERIFIED_CANDIDATE",
                work.used(), certificate.complete());
        } catch (CertificateWork.Stop stop) {
            return rejected(stop.getMessage(), work);
        }
    }

    /** Empty string means every dyadic patch and the reported power interval were verified. */
    private static String checkContinuum(BinarySignalSearch.Request source, BinarySignalSearch.Certificate certificate,
            CertificateWork work, BooleanSupplier cancellation) {
        int n = source.length();
        long patchCount = 1L << source.spectralSubdivisionDepth();
        if (certificate.patches().size() != patchCount) return "INCOMPLETE_CIRCLE_COVER";
        var width = work.div(ExactRational.integer(2), ExactRational.integer(patchCount));
        var left = ExactRational.NEGATIVE_ONE;
        ExactRational lower = null;
        ExactRational upper = null;
        for (var patch : certificate.patches()) {
            var right = work.add(left, width);
            var request = new BernsteinPositivity.Request(certificate.spectrum(),
                List.of(new BernsteinPositivity.Interval(left, right)));
            var checked = BernsteinPositivity.verifyBounds(request, patch,
                work.remainingLimits(SignalArithmetic.cells(certificate, work) + 8L * n + 32), cancellation);
            work.chargeCompleted(checked.work());
            if (!checked.valid()) return "CONTINUUM_" + checked.reason();
            if (lower == null || patch.lower().compareTo(lower) < 0) lower = patch.lower();
            if (upper == null || patch.upper().compareTo(upper) > 0) upper = patch.upper();
            left = right;
        }
        if (lower == null || upper == null) return "EMPTY_CIRCLE_COVER";
        if (lower.signum() < 0) lower = ExactRational.ZERO;
        if (!lower.equals(work.check(certificate.lowerPower())) || !upper.equals(work.check(certificate.upperPower())))
            return "SPECTRAL_BOUNDS_MISMATCH";
        return "";
    }

    private static boolean admissible(BinarySignalSearch.Request source, List<Integer> sequence, CertificateWork work) {
        int sum = 0;
        int changes = 0;
        for (int i = sequence.size() - 1; i >= 0; i--) {
            work.charge(1);
            int value = sequence.get(i);
            if (value != -1 && value != 1) return false;
            sum += value;
            if (i + 1 < sequence.size() && value != sequence.get(i + 1)) changes++;
        }
        return (source.requiredSum().isEmpty() || source.requiredSum().getAsInt() == sum)
            && changes >= source.minimumSignChanges() && changes <= source.maximumSignChanges();
    }

    private static List<BigInteger> replayCorrelations(List<Integer> sequence, CertificateWork work) {
        var result = new ArrayList<BigInteger>();
        for (int distance = 1; distance < sequence.size(); distance++) {
            BigInteger total = BigInteger.ZERO;
            for (int right = sequence.size() - 1; right >= distance; right--) {
                work.charge(1);
                total = work.check(total.add(BigInteger.valueOf((long) sequence.get(right) * sequence.get(right - distance))));
            }
            result.add(total);
        }
        return result;
    }

    /** N exact scalar evaluations prove the degree-(N-1) identity, independently of coefficient construction. */
    private static boolean spectrumIdentity(int n, BinarySignalSearch.Certificate certificate,
            List<BigInteger> correlations, CertificateWork work) {
        if (!certificate.spectrum().degrees().equals(List.of(n - 1))) return false;
        for (int point = 0; point < n; point++) {
            var x = ExactRational.integer(point);
            var expected = ExactRational.integer(n);
            var previous = ExactRational.ONE;
            var current = x;
            for (int k = 1; k < n; k++) {
                expected = work.add(expected, work.mul(ExactRational.integer(correlations.get(k - 1).shiftLeft(1)), current));
                var next = work.sub(work.mul(work.mul(ExactRational.integer(2), x), current), previous);
                previous = current;
                current = next;
            }
            var actual = ExactRational.ZERO;
            var power = ExactRational.ONE;
            for (int exponent = 0; exponent < n; exponent++) {
                var coefficient = certificate.spectrum().terms().get(
                    new de.regelsuche.math.algorithms.positivity.SparsePolynomial.Exponent(exponent, 0));
                if (coefficient != null) actual = work.add(actual, work.mul(work.check(coefficient), power));
                power = work.mul(power, x);
            }
            if (!expected.equals(actual)) return false;
        }
        return true;
    }

    /** Uses integer masks, a separate traversal from the search's mutable sign counter. */
    private static boolean checkOptimum(BinarySignalSearch.Request source, BigInteger optimum, CertificateWork work) {
        if (source.length() > IterationLimits.MAX_RUNTIME_BITS - 1) throw new CertificateWork.Stop("RUNTIME_BIT_LIMIT");
        var end = work.check(BigInteger.ONE.shiftLeft(source.length()));
        for (var mask = BigInteger.ZERO; mask.compareTo(end) < 0; mask = work.check(mask.add(BigInteger.ONE))) {
            var sequence = new ArrayList<Integer>(source.length());
            for (int i = 0; i < source.length(); i++) { work.charge(1); sequence.add(mask.testBit(i) ? 1 : -1); }
            if (!admissible(source, sequence, work)) continue;
            var energy = BigInteger.ZERO;
            for (var correlation : replayCorrelations(sequence, work)) {
                work.charge(2);
                energy = work.check(energy.add(work.check(correlation.multiply(correlation))));
            }
            if (energy.compareTo(optimum) < 0) return false;
        }
        return true;
    }

    private static Verification rejected(String reason, CertificateWork work) {
        return new Verification(false, reason, work.used(), false);
    }
}
