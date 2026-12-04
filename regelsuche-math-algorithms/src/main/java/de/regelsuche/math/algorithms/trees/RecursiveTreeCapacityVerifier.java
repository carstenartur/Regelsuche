package de.regelsuche.math.algorithms.trees;

import static de.regelsuche.scalar.ExactRational.ONE;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Checks a geometric-series inequality; never infers an infinite claim from sampled depths. */
public final class RecursiveTreeCapacityVerifier {
    private RecursiveTreeCapacityVerifier() {}
    public record Verification(boolean valid, String reason, long work) {}

    public static Verification verify(RecursiveTreeCapacity.Family source,
            RecursiveTreeCapacity.Certificate certificate, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancellation);
        try {
            work.cells(32);
            work.check(source.lambda()); work.check(source.rootMass());
            if (certificate == null) return result(false, "MISSING_CERTIFICATE", work);
            work.check(certificate.source().lambda()); work.check(certificate.source().rootMass());
            if (!source.equals(certificate.source())) return result(false, "SOURCE_MISMATCH", work);
            var upper = work.check(certificate.potentialUpperBound());
            if (upper.signum() <= 0 || upper.compareTo(ONE) > 0) return result(false, "POTENTIAL_LIMIT", work);
            // N_n/N_(n-1) is exactly b*c at promotion depths, and b otherwise: equal splitting conserves flow.
            var b = ExactRational.integer(source.baseBranching());
            var c = ExactRational.integer(source.promotion());
            var lambda2 = work.mul(source.lambda(), source.lambda());
            var levelRatioDenominator = work.mul(work.mul(b, b), work.mul(lambda2, lambda2));
            var c2 = work.mul(c, c);
            var mass2 = work.mul(source.rootMass(), source.rootMass());
            boolean valid;
            if (certificate.kind() == RecursiveTreeCapacity.Kind.CRITICAL_GEOMETRIC_BLOCKS) {
                var excess = work.sub(c2, ExactRational.integer(source.spacing()));
                valid = levelRatioDenominator.equals(ONE) && excess.signum() > 0
                    && work.mul(upper, excess).compareTo(work.mul(mass2, ExactRational.integer(source.spacing() - 1L))) >= 0;
            } else {
                // Ignoring all promotions after the first only increases each nonnegative ray term.
                var excess = work.sub(levelRatioDenominator, ONE);
                valid = excess.signum() > 0 && work.mul(work.mul(upper, c2), excess).compareTo(mass2) >= 0;
            }
            return result(valid, valid ? "VERIFIED_ALL_DEPTHS" : "INVALID_SERIES_BOUND", work);
        } catch (CertificateWork.Stop stop) { return new Verification(false, stop.getMessage(), work.used()); }
    }
    private static Verification result(boolean valid, String reason, CertificateWork work) {
        work.charge(0); return new Verification(valid, reason, work.used());
    }
}
