package de.regelsuche.math.algorithms.materials;

import static de.regelsuche.scalar.ExactRational.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Recomputes by square shells, checks the analytic remainder and binds every comparison to its source. */
public final class LatticeEnergyVerifier {
    private LatticeEnergyVerifier() {}
    public record Verification(boolean valid, String reason, long work) {}

    /** Checks class membership and the explicit dependency; does not establish the external theorem. */
    public static Verification verifyObstruction(LatticeEnergySearch.Potential source, LatticeEnergySearch.ConditionalObstruction certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancellation);
        try {
            work.cells(6L * source.terms().size() + 16);
            if (certificate == null || !source.equals(certificate.source())) return result(false, "SOURCE_MISMATCH", work);
            if (!certificate.requiresExternalTheorem() || !LatticeEnergySearch.TRIANGULAR_THEOREM.equals(certificate.theorem()))
                return result(false, "MISSING_EXTERNAL_THEOREM_DEPENDENCY", work);
            for (var term : source.terms()) {
                // Every derivative is the original nonnegative coefficient times a positive rising factorial.
                if (work.check(term.coefficient()).signum() < 0) return result(false, "NOT_A_POSITIVE_MIXTURE", work);
            }
            return result(true, "VERIFIED_CONDITIONAL_CLASS_IMPLICATION", work);
        } catch (CertificateWork.Stop stop) { return new Verification(false, stop.getMessage(), work.used()); }
    }

    public static Verification verify(LatticeEnergySearch.Problem source, LatticeEnergySearch.Certificate certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancellation);
        try {
            work.cells(8L * source.potential().terms().size() + 64);
            if (certificate == null) return result(false, "MISSING_CERTIFICATE", work);
            LatticeEnergySearch.validate(source.lattice(), work);
            for (var term : source.potential().terms()) work.check(term.coefficient());
            if (!source.equals(certificate.source())) return result(false, "SOURCE_MISMATCH", work);
            work.check(certificate.lower()); work.check(certificate.upper());
            if (source.radius() > 1_000_000) throw new CertificateWork.Stop("PATCH_LIMIT");
            var lower = ZERO;
            var upper = ZERO;
            for (var term : source.potential().terms()) {
                var sum = ZERO;
                for (int k = 1; k <= source.radius(); k++) {
                    for (int x = -k; x <= k; x++) for (int y = -k; y <= k; y++) {
                        work.charge(1);
                        if (Math.max(Math.abs(x), Math.abs(y)) != k) continue;
                        var rx = integer(x); var ry = integer(y);
                        var q = work.add(work.mul(rx, work.add(work.mul(source.lattice().a(), rx), work.mul(source.lattice().b(), ry))),
                            work.mul(ry, work.add(work.mul(source.lattice().b(), rx), work.mul(source.lattice().c(), ry))));
                        sum = work.add(sum, work.div(ONE, LatticeEnergySearch.power(q, term.exponent(), work)));
                    }
                }
                var tail = work.mul(work.div(integer(4), integer(term.exponent() - 1L)),
                    work.mul(LatticeEnergySearch.power(work.div(ONE, source.lattice().lowerEigenvalue()), term.exponent(), work),
                        LatticeEnergySearch.power(work.div(ONE, integer(source.radius())), 2L * term.exponent() - 2, work)));
                var a = work.mul(term.coefficient(), sum);
                var b = work.mul(term.coefficient(), work.add(sum, tail));
                lower = work.add(lower, a.compareTo(b) < 0 ? a : b);
                upper = work.add(upper, a.compareTo(b) > 0 ? a : b);
            }
            boolean valid = certificate.lower().compareTo(lower) <= 0 && certificate.upper().compareTo(upper) >= 0;
            return result(valid, valid ? "VERIFIED_INFINITE_SUM" : "INVALID_ENCLOSURE", work);
        } catch (CertificateWork.Stop stop) { return new Verification(false, stop.getMessage(), work.used()); }
    }

    public static Verification verifyDesign(LatticeEnergySearch.Request source, LatticeEnergySearch.Design design,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancellation);
        try {
            long retained = 2L * LatticeEnergySearch.requestCells(source)
                + 16L * (source.competitors().size() + 1) + 8L * source.exponents().size();
            work.cells(retained);
            LatticeEnergySearch.validateRequest(source, work);
            if (design == null || !source.equals(design.source())) return result(false, "SOURCE_MISMATCH", work);
            if (design.potential().terms().size() != source.exponents().size()
                    || design.competitors().size() != source.competitors().size()) return result(false, "DESIGN_SHAPE", work);
            for (int i = 0; i < source.exponents().size(); i++) {
                var term = design.potential().terms().get(i);
                work.check(term.coefficient());
                boolean member = false;
                for (var allowed : source.coefficientAlphabet()) { work.charge(1); if (allowed.equals(term.coefficient())) member = true; }
                if (term.exponent() != source.exponents().get(i) || !member) return result(false, "OUTSIDE_COEFFICIENT_GRAMMAR", work);
            }
            var target = verify(new LatticeEnergySearch.Problem(source.target(), design.potential(), source.radius()),
                design.target(), work.remainingLimits(retained), cancellation);
            work.chargeCompleted(target.work());
            if (!target.valid()) return result(false, "TARGET_" + target.reason(), work);
            for (int i = 0; i < source.competitors().size(); i++) {
                var certificate = design.competitors().get(i);
                var checked = verify(new LatticeEnergySearch.Problem(source.competitors().get(i), design.potential(), source.radius()),
                    certificate, work.remainingLimits(retained), cancellation);
                work.chargeCompleted(checked.work());
                if (!checked.valid()) return result(false, "COMPETITOR_" + checked.reason(), work);
                if (work.sub(certificate.lower(), design.target().upper()).compareTo(source.requiredMargin()) < 0)
                    return result(false, "INSUFFICIENT_MARGIN", work);
            }
            return result(true, "VERIFIED_DECLARED_COMPETITORS", work);
        } catch (CertificateWork.Stop stop) { return new Verification(false, stop.getMessage(), work.used()); }
    }
    private static Verification result(boolean valid, String reason, CertificateWork work) {
        work.charge(0); return new Verification(valid, reason, work.used());
    }
}
