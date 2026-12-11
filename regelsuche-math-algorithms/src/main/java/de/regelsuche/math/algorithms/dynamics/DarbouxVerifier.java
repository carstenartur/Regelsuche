package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.scalar.ExactRational;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Independently expands the claimed polynomial identity; it never consults search or elimination output. */
public final class DarbouxVerifier {
    private DarbouxVerifier() {}
    public record Verification(boolean valid, boolean inconclusive, String reason, long work) {}

    public static Verification verify(DarbouxPolynomials.Field field, DarbouxPolynomials.Certificate certificate,
                                       IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(field);
        Objects.requireNonNull(certificate);
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(1);
            if (!field.equals(certificate.source())) return rejected("SOURCE_MISMATCH", work);
            var p = certificate.polynomial();
            var q = certificate.cofactor();
            if (!field.dx().ring().equals(p.ring()) || !field.dx().ring().equals(q.ring())) {
                return rejected("RING_MISMATCH", work);
            }
            if (p.isZero() || p.totalDegree() > DarbouxPolynomials.MAX_DEGREE
                    || q.totalDegree() > DarbouxPolynomials.MAX_DEGREE) return rejected("INVALID_POLYNOMIAL_DEGREE", work);
            long products = (long) p.termCount() * (field.dx().termCount() + field.dy().termCount() + q.termCount());
            work.cells(products + p.termCount() + q.termCount());
            var residual = new HashMap<Monomial, ExactRational>();
            for (var term : p.terms().entrySet()) {
                work.check(term.getValue());
                for (int axis = 0; axis < 2; axis++) {
                    int exponent = term.getKey().exponent(axis);
                    if (exponent == 0) continue;
                    var component = axis == 0 ? field.dx() : field.dy();
                    for (var flow : component.terms().entrySet()) {
                        int x = term.getKey().exponent(0) + flow.getKey().exponent(0) - (axis == 0 ? 1 : 0);
                        int y = term.getKey().exponent(1) + flow.getKey().exponent(1) - (axis == 1 ? 1 : 0);
                        var contribution = work.mul(work.mul(term.getValue(), flow.getValue()),
                            ExactRational.integer(exponent));
                        accumulate(residual, Monomial.of(x, y), contribution, work);
                    }
                }
                for (var factor : q.terms().entrySet()) {
                    int x = term.getKey().exponent(0) + factor.getKey().exponent(0);
                    int y = term.getKey().exponent(1) + factor.getKey().exponent(1);
                    var contribution = work.mul(term.getValue(), factor.getValue()).negate();
                    accumulate(residual, Monomial.of(x, y), contribution, work);
                }
            }
            return residual.isEmpty() ? new Verification(true, false, "EXACT_DARBOUX_IDENTITY", work.used())
                : rejected("NONZERO_POLYNOMIAL_RESIDUAL", work);
        } catch (CertificateWork.Stop stop) {
            return new Verification(false, true, stop.getMessage(), work.used());
        }
    }

    private static void accumulate(Map<Monomial, ExactRational> residual, Monomial monomial, ExactRational value,
                                    CertificateWork work) {
        var coefficient = work.add(residual.getOrDefault(monomial, ExactRational.ZERO), value);
        if (coefficient.isZero()) residual.remove(monomial);
        else residual.put(monomial, coefficient);
    }

    private static Verification rejected(String reason, CertificateWork work) {
        return new Verification(false, false, reason, work.used());
    }
}
