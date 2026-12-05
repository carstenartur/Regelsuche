package de.regelsuche.math.algorithms.sampling;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter;
import java.math.BigInteger;
import java.util.List;

/** Shared input inspection and charged integer arithmetic, with no sampling decisions. */
final class SamplingSupport {
    private SamplingSupport() {}

    static long inspect(ConditionalCountSampler.Law law, CertificateWork work) {
        var source = law.problem();
        long cells = source.variableCount() + 2L * source.fixed().size() + source.factors().size() + 1;
        work.cells(cells);
        work.charge(1L + source.fixed().size());
        for (var factor : source.factors()) {
            cells += factor.variables().size() + factor.values().size();
            work.cells(cells);
            work.charge(1L + factor.variables().size());
            for (var value : factor.values()) {
                work.check(value);
                if (law.weighting() == ConditionalCountSampler.Weighting.UNIFORM_FEASIBLE
                        && value.compareTo(BigInteger.ONE) > 0) throw new Invalid("UNIFORM_REQUIRES_BOOLEAN_FACTORS");
            }
        }
        return cells;
    }

    static long certificateCells(FiniteConstraintCounter.Certificate certificate, CertificateWork work) {
        var source = certificate.source();
        long cells = source.variableCount() + 2L * source.fixed().size() + source.factors().size() + 2;
        work.cells(cells);
        for (var factor : source.factors()) {
            work.charge(1);
            cells += factor.variables().size() + factor.values().size();
            work.cells(cells);
        }
        cells += certificate.steps().size() + 2L * certificate.witness().map(java.util.Map::size).orElse(0);
        work.cells(cells);
        for (var step : certificate.steps()) {
            work.charge(1);
            cells += step.inputs().size() + step.output().variables().size() + step.output().values().size() + 2L;
            work.cells(cells);
        }
        return cells;
    }

    static long sampleCells(ConditionalCountSampler.Certificate certificate, CertificateWork work) {
        long cells = inspect(certificate.source(), work) + certificate.assignment().size() + 8L
            + certificateCells(certificate.total(), work);
        work.cells(cells);
        for (var branch : certificate.branches()) {
            cells += 3L + certificateCells(branch.whenFalse(), work) + certificateCells(branch.whenTrue(), work);
            work.cells(cells);
        }
        if (certificate.draw().isPresent()) cells += certificate.draw().orElseThrow().attempts().size() + 2L;
        work.cells(cells);
        return cells;
    }

    static boolean sameLaw(ConditionalCountSampler.Law a, ConditionalCountSampler.Law b, CertificateWork work) {
        long cells = inspect(a, work) + inspect(b, work);
        work.cells(cells);
        work.charge(cells);
        boolean equal = a.equals(b);
        work.charge(0);
        return equal;
    }

    static BigInteger weight(FiniteConstraintCounter.Problem source, List<Boolean> assignment, CertificateWork work) {
        if (assignment.size() != source.variableCount()) throw new Invalid("ASSIGNMENT_SHAPE");
        for (var fixed : source.fixed().entrySet()) {
            work.charge(1);
            if (!assignment.get(fixed.getKey()).equals(fixed.getValue())) return BigInteger.ZERO;
        }
        BigInteger product = BigInteger.ONE;
        for (var factor : source.factors()) {
            int row = 0;
            for (int bit = 0; bit < factor.variables().size(); bit++) {
                work.charge(1);
                if (assignment.get(factor.variables().get(bit))) row |= 1 << bit;
            }
            product = mul(product, factor.values().get(row), work);
        }
        return product;
    }

    static BigInteger add(BigInteger a, BigInteger b, CertificateWork work) {
        work.charge(1); work.check(a); work.check(b); return work.check(a.add(b));
    }

    static BigInteger sub(BigInteger a, BigInteger b, CertificateWork work) {
        work.charge(1); work.check(a); work.check(b); return work.check(a.subtract(b));
    }

    static BigInteger mul(BigInteger a, BigInteger b, CertificateWork work) {
        work.charge(1); work.check(a); work.check(b); return work.check(a.multiply(b));
    }

    static final class Invalid extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Invalid(String reason) { super(reason, null, false, false); }
    }
}
