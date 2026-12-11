package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.Map;
import java.util.TreeMap;

/** Budgeted arithmetic on the existing canonical polynomial representation. */
final class DarbouxArithmetic {
    private DarbouxArithmetic() {}

    static TreeMap<Monomial, ExactRational> terms(PolynomialRing<ExactRational> ring) {
        return new TreeMap<>(ring.monomialComparator());
    }

    static void merge(Map<Monomial, ExactRational> terms, Monomial monomial, ExactRational value,
                      CertificateWork work) {
        work.charge(1);
        var combined = work.add(terms.getOrDefault(monomial, ExactRational.ZERO), value);
        if (combined.isZero()) terms.remove(monomial);
        else {
            work.cells((long) terms.size() + 1);
            terms.put(monomial, combined);
        }
    }

    static SparsePolynomial<ExactRational> derivative(SparsePolynomial<ExactRational> source, int variable,
                                                     CertificateWork work) {
        var result = terms(source.ring());
        for (var term : source.terms().entrySet()) {
            work.charge(1);
            int power = term.getKey().exponent(variable);
            if (power == 0) continue;
            int x = term.getKey().exponent(0) - (variable == 0 ? 1 : 0);
            int y = term.getKey().exponent(1) - (variable == 1 ? 1 : 0);
            result.put(Monomial.of(x, y), work.mul(term.getValue(), ExactRational.integer(power)));
        }
        return new SparsePolynomial<>(source.ring(), result);
    }

    static SparsePolynomial<ExactRational> divergence(DarbouxPolynomials.Field field, CertificateWork work) {
        var result = terms(field.dx().ring());
        result.putAll(derivative(field.dx(), 0, work).terms());
        for (var term : derivative(field.dy(), 1, work).terms().entrySet()) {
            merge(result, term.getKey(), term.getValue(), work);
        }
        return new SparsePolynomial<>(field.dx().ring(), result);
    }

    static ExactRational evaluate(SparsePolynomial<ExactRational> source, DarbouxPolynomials.Point point,
                                  CertificateWork work) {
        var total = ExactRational.ZERO;
        for (var term : source.terms().entrySet()) {
            var value = term.getValue();
            for (int i = 0; i < term.getKey().exponent(0); i++) value = work.mul(value, point.x());
            for (int i = 0; i < term.getKey().exponent(1); i++) value = work.mul(value, point.y());
            total = work.add(total, value);
        }
        return total;
    }
}
