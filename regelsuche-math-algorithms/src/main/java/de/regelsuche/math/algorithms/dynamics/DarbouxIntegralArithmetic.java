package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;

/** Bounded polynomial operations shared by construction and the independent derivative checker. */
final class DarbouxIntegralArithmetic {
    private DarbouxIntegralArithmetic() { }

    static SparsePolynomial<ExactRational> add(SparsePolynomial<ExactRational> first,
            SparsePolynomial<ExactRational> second, CertificateWork work) {
        return add(first, second, work, 0);
    }
    static SparsePolynomial<ExactRational> add(SparsePolynomial<ExactRational> first,
            SparsePolynomial<ExactRational> second, CertificateWork work, long retained) {
        work.cells(retained + 4L * (first.termCount() + second.termCount()));
        var terms = DarbouxArithmetic.terms(first.ring());
        terms.putAll(first.terms());
        for (var term : second.terms().entrySet()) DarbouxArithmetic.merge(terms, term.getKey(), term.getValue(), work);
        return new SparsePolynomial<>(first.ring(), terms);
    }

    static SparsePolynomial<ExactRational> multiply(SparsePolynomial<ExactRational> first,
            SparsePolynomial<ExactRational> second, CertificateWork work) {
        return multiply(first, second, work, 0);
    }
    static SparsePolynomial<ExactRational> multiply(SparsePolynomial<ExactRational> first,
            SparsePolynomial<ExactRational> second, CertificateWork work, long retained) {
        work.cells(retained + 4L * ((long) first.termCount() * second.termCount() + first.termCount() + second.termCount()));
        var terms = DarbouxArithmetic.terms(first.ring());
        for (var a : first.terms().entrySet()) for (var b : second.terms().entrySet())
            DarbouxArithmetic.merge(terms, a.getKey().multiply(b.getKey()), work.mul(a.getValue(), b.getValue()), work);
        return new SparsePolynomial<>(first.ring(), terms);
    }

    static SparsePolynomial<ExactRational> scale(SparsePolynomial<ExactRational> polynomial,
            ExactRational scalar, CertificateWork work) {
        return scale(polynomial, scalar, work, 0);
    }
    static SparsePolynomial<ExactRational> scale(SparsePolynomial<ExactRational> polynomial,
            ExactRational scalar, CertificateWork work, long retained) {
        work.cells(retained + 4L * polynomial.termCount());
        var terms = DarbouxArithmetic.terms(polynomial.ring());
        for (var term : polynomial.terms().entrySet()) {
            var value = work.mul(term.getValue(), scalar);
            if (!value.isZero()) terms.put(term.getKey(), value);
        }
        return new SparsePolynomial<>(polynomial.ring(), terms);
    }

    static SparsePolynomial<ExactRational> along(DarbouxPolynomials.Field field,
            SparsePolynomial<ExactRational> polynomial, CertificateWork work) {
        return add(multiply(DarbouxArithmetic.derivative(polynomial, 0, work), field.dx(), work),
            multiply(DarbouxArithmetic.derivative(polynomial, 1, work), field.dy(), work), work);
    }
}
