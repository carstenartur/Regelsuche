package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Checks the complete cleared derivative directly, without consulting the search cofactors or RREF output. */
public final class DarbouxIntegralVerifier {
    private DarbouxIntegralVerifier() { }
    public record Verification(boolean valid, boolean inconclusive, String reason, long work) { }

    public static Verification verify(DarbouxPolynomials.Field field, DarbouxIntegrals.Certificate certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(field); Objects.requireNonNull(certificate);
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(1);
            if (!field.equals(certificate.source())) return rejected("SOURCE_MISMATCH", work);
            if (!admitted(field, certificate, work)) return rejected("INVALID_INTEGRAL_FORM_OR_DOMAIN", work);
            long retained = DarbouxIntegrals.cells(List.of(certificate)) + field.dx().termCount() + field.dy().termCount();
            var dx = clearedGradient(certificate, 0, work, retained);
            var dy = clearedGradient(certificate, 1, work, retained + dx.termCount());
            retained += dx.termCount() + dy.termCount();
            work.cells(retained);
            if (dx.isZero() && dy.isZero()) return rejected("LOCALLY_CONSTANT_INTEGRAL", work);
            var first = DarbouxIntegralArithmetic.multiply(dx, field.dx(), work, retained);
            var second = DarbouxIntegralArithmetic.multiply(dy, field.dy(), work, retained + first.termCount());
            var residual = DarbouxIntegralArithmetic.add(first, second, work, retained);
            return residual.isZero() ? new Verification(true, false, "EXACT_NONCONSTANT_FIRST_INTEGRAL", work.used())
                : rejected("NONZERO_INTEGRAL_DERIVATIVE", work);
        } catch (CertificateWork.Stop stop) {
            return new Verification(false, true, stop.getMessage(), work.used());
        }
    }

    private static boolean admitted(DarbouxPolynomials.Field field, DarbouxIntegrals.Certificate certificate,
            CertificateWork work) {
        if (certificate.factors().size() > DarbouxIntegrals.MAX_FACTORS
                || !polynomial(field, certificate.polynomialPart(), work)
                || certificate.form() == DarbouxIntegrals.Form.RATIONAL_PRODUCT && !certificate.polynomialPart().isZero()) return false;
        for (var factor : certificate.factors()) {
            work.check(factor.coefficient());
            if (!polynomial(field, factor.factor(), work) || factor.factor().isConstant() || factor.coefficient().isZero()
                    || certificate.form() == DarbouxIntegrals.Form.RATIONAL_PRODUCT
                        && !factor.coefficient().denominator().equals(BigInteger.ONE)) return false;
        }
        work.cells(DarbouxIntegrals.cells(List.of(certificate)));
        return true;
    }

    private static boolean polynomial(DarbouxPolynomials.Field field, SparsePolynomial<ExactRational> polynomial,
            CertificateWork work) {
        if (!field.dx().ring().equals(polynomial.ring()) || polynomial.totalDegree() > DarbouxPolynomials.MAX_DEGREE) return false;
        polynomial.terms().values().forEach(work::check);
        return true;
    }

    private static SparsePolynomial<ExactRational> clearedGradient(DarbouxIntegrals.Certificate certificate,
            int axis, CertificateWork work, long retained) {
        var all = SparsePolynomial.one(certificate.polynomialPart().ring());
        for (var factor : certificate.factors()) all = DarbouxIntegralArithmetic.multiply(all, factor.factor(), work, retained);
        work.cells(retained + all.termCount() + 4L * certificate.polynomialPart().termCount());
        var result = DarbouxIntegralArithmetic.multiply(
            DarbouxArithmetic.derivative(certificate.polynomialPart(), axis, work), all, work, retained);
        for (int i = 0; i < certificate.factors().size(); i++) {
            var term = certificate.factors().get(i);
            long live = retained + all.termCount() + result.termCount();
            work.cells(live + 4L * term.factor().termCount());
            var contribution = DarbouxIntegralArithmetic.scale(DarbouxArithmetic.derivative(term.factor(), axis, work),
                term.coefficient(), work, live);
            for (int j = 0; j < certificate.factors().size(); j++) if (i != j)
                contribution = DarbouxIntegralArithmetic.multiply(contribution, certificate.factors().get(j).factor(), work, live);
            result = DarbouxIntegralArithmetic.add(result, contribution, work, retained + all.termCount());
        }
        return result;
    }

    private static Verification rejected(String reason, CertificateWork work) {
        return new Verification(false, false, reason, work.used());
    }
}
