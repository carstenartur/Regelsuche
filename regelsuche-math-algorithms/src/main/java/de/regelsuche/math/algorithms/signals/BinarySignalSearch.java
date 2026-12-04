package de.regelsuche.math.algorithms.signals;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.math.algorithms.positivity.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.BooleanSupplier;

/** Finite binary-signal synthesis with exact energy and whole-circle spectral enclosures. */
public final class BinarySignalSearch {
    private BinarySignalSearch() {}

    /** A signed sum is optional; the sign-change count concerns adjacent, noncyclic entries. */
    public record Request(int length, OptionalInt requiredSum, int minimumSignChanges,
                          int maximumSignChanges, int spectralSubdivisionDepth) {
        public Request {
            Objects.requireNonNull(requiredSum);
            if (length < 1 || minimumSignChanges < 0 || maximumSignChanges < minimumSignChanges
                    || maximumSignChanges >= length || spectralSubdivisionDepth < 0
                    || spectralSubdivisionDepth > 30) throw new IllegalArgumentException("INVALID_SIGNAL_REQUEST");
            if (requiredSum.isPresent() && Math.abs((long) requiredSum.getAsInt()) > length)
                throw new IllegalArgumentException("INVALID_SIGNAL_SUM");
        }
    }

    public enum Status { COMPLETE_OPTIMUM, BEST_SO_FAR, NO_FEASIBLE_SEQUENCE, UNAVAILABLE }

    /**
     * The energy is sum(C_k^2, k=1..N-1). Power bounds cover every real frequency.
     * A complete claim is independently replayed over every one of the 2^N sequences.
     */
    public record Certificate(Request source, List<Integer> sequence, List<BigInteger> autocorrelations,
            BigInteger energy, SparsePolynomial spectrum, List<BernsteinPositivity.Bounds> patches,
            ExactRational lowerPower, ExactRational upperPower, boolean complete) {
        public Certificate {
            Objects.requireNonNull(source);
            sequence = List.copyOf(sequence);
            autocorrelations = List.copyOf(autocorrelations);
            Objects.requireNonNull(energy);
            Objects.requireNonNull(spectrum);
            patches = List.copyOf(patches);
            Objects.requireNonNull(lowerPower);
            Objects.requireNonNull(upperPower);
        }
    }

    public record Result(Status status, String reason, long work, long candidatesChecked,
                         long feasibleCandidates, Optional<Certificate> certificate) {}

    /**
     * Enumerates all signs, including symmetric copies. Every complete assignment is counted,
     * including infeasible ones. No catalogue or preselected construction is consulted.
     */
    public static Result search(Request source, long maximumCandidates, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        long checked = 0;
        long feasible = 0;
        Certificate best = null;
        try {
            int n = source.length();
            work.cells(12L * n + 16);
            work.charge(n);
            var signs = new byte[n];
            java.util.Arrays.fill(signs, (byte) -1);
            boolean more = true;
            while (more) {
                work.charge(1);
                if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                checked++;
                if (SignalArithmetic.feasible(source, signs, work)) {
                    feasible++;
                    long retained = best == null ? 0 : SignalArithmetic.cells(best, work);
                    work.cells(retained + 12L * n + 16);
                    var correlations = SignalArithmetic.correlations(signs, work);
                    BigInteger energy = SignalArithmetic.energy(correlations, work);
                    if (best == null || energy.compareTo(best.energy()) < 0) {
                        best = construct(source, signs, correlations, energy, retained, work, cancellation);
                    }
                }
                more = SignalArithmetic.increment(signs, work);
            }
            if (best == null) {
                work.charge(0);
                return new Result(Status.NO_FEASIBLE_SEQUENCE, "EXHAUSTED_ALL_SIGN_ASSIGNMENTS",
                    work.used(), checked, feasible, Optional.empty());
            }
            var complete = new Certificate(source, best.sequence(), best.autocorrelations(), best.energy(),
                best.spectrum(), best.patches(), best.lowerPower(), best.upperPower(), true);
            var verified = BinarySignalVerifier.verify(source, complete,
                work.remainingLimits(SignalArithmetic.cells(best, work) + 2L * n + 16), cancellation);
            work.chargeCompleted(verified.work());
            if (!verified.valid()) throw new CertificateWork.Stop("OUTPUT_" + verified.reason());
            work.charge(0);
            return new Result(Status.COMPLETE_OPTIMUM, "EXHAUSTED_AND_VERIFIED_ALL_SIGN_ASSIGNMENTS",
                work.used(), checked, feasible, Optional.of(complete));
        } catch (CertificateWork.Stop stop) {
            return new Result(best == null ? Status.UNAVAILABLE : Status.BEST_SO_FAR,
                stop.getMessage(), work.used(), checked, feasible, Optional.ofNullable(best));
        }
    }

    private static Certificate construct(Request source, byte[] signs, List<BigInteger> correlations,
            BigInteger energy, long retained, CertificateWork work, BooleanSupplier cancellation) {
        int n = source.length();
        long count = 1L << source.spectralSubdivisionDepth();
        // The entire output and transient polynomial/net buffers are reserved before allocation.
        work.cells(retained + count * (3L * n + 16) + 24L * n + 32);
        var sequence = new ArrayList<Integer>(n);
        for (byte sign : signs) { work.charge(1); sequence.add((int) sign); }
        var spectrum = SignalArithmetic.spectrum(n, correlations, work);
        var patches = new ArrayList<BernsteinPositivity.Bounds>();
        ExactRational lower = null;
        ExactRational upper = null;
        var width = work.div(ExactRational.integer(2), ExactRational.integer(count));
        var left = ExactRational.NEGATIVE_ONE;
        for (long i = 0; i < count; i++) {
            var right = work.add(left, width);
            var request = new BernsteinPositivity.Request(spectrum,
                List.of(new BernsteinPositivity.Interval(left, right)));
            long live = retained + 24L * n + 32 + patches.size() * (3L * n + 16);
            var bounded = BernsteinPositivity.bounds(request, work.remainingLimits(live), cancellation);
            work.chargeCompleted(bounded.work());
            work.charge(0);
            var patch = bounded.bounds().orElseThrow(() -> new CertificateWork.Stop(bounded.reason()));
            patches.add(patch);
            if (lower == null || patch.lower().compareTo(lower) < 0) lower = patch.lower();
            if (upper == null || patch.upper().compareTo(upper) > 0) upper = patch.upper();
            left = right;
        }
        if (Objects.requireNonNull(lower).signum() < 0) lower = ExactRational.ZERO;
        var certificate = new Certificate(source, sequence, correlations, energy, spectrum, patches,
            lower, Objects.requireNonNull(upper), false);
        var verified = BinarySignalVerifier.verify(source, certificate,
            work.remainingLimits(retained + SignalArithmetic.cells(certificate, work) + 12L * n + 16), cancellation);
        work.chargeCompleted(verified.work());
        if (!verified.valid()) throw new CertificateWork.Stop("OUTPUT_" + verified.reason());
        work.charge(0);
        return certificate;
    }
}
