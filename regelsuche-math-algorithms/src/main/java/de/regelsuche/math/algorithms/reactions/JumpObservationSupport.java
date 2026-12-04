package de.regelsuche.math.algorithms.reactions;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Request;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Input accounting, exact powers and bounded finite enumeration shared by the public entry points. */
final class JumpObservationSupport {
    private JumpObservationSupport() {}

    static long validate(Request request, CertificateWork work) {
        long cells = storageCells(request.left(), work)
            + (request.left() == request.right() ? 0 : storageCells(request.right(), work)) + 4;
        work.cells(cells);
        validate(request.left(), work);
        if (request.left() != request.right()) validate(request.right(), work);
        return cells;
    }

    /** Account for the source shape before inspecting each species identifier. */
    private static long storageCells(ChemicalJumpProcess process, CertificateWork work) {
        work.cells(4L + process.species().size() + process.reactions().size());
        long cells = 4L + process.species().size() + process.reactions().size() * (2L * process.species().size() + 4);
        work.cells(cells);
        for (int index = 0; index < process.species().size(); index++) {
            work.charge(1);
            cells += process.species().get(index).length();
            work.cells(cells);
        }
        return cells;
    }

    private static void validate(ChemicalJumpProcess process, CertificateWork work) {
        for (var species : process.species()) work.charge(1L + species.length());
        for (var reaction : process.reactions()) {
            work.check(reaction.rate());
            work.charge(1L + 2L * reaction.reactants().arity());
        }
    }

    static ExactRational power(BigInteger base, int exponent, CertificateWork work) {
        var result = ExactRational.ONE;
        var factor = ExactRational.integer(work.check(base));
        for (int remaining = exponent; remaining > 0; remaining >>>= 1) {
            work.charge(1);
            if ((remaining & 1) != 0) result = work.mul(result, factor);
            if (remaining > 1) factor = work.mul(factor, factor);
        }
        return result;
    }

    static List<BigInteger> population(int[] digits, CertificateWork work) {
        work.charge(digits.length);
        var result = new ArrayList<BigInteger>(digits.length);
        for (int digit : digits) result.add(BigInteger.valueOf(digit));
        return List.copyOf(result);
    }

    static boolean advanceGrid(int[] point, int[] degrees, CertificateWork work) {
        for (int index = point.length - 1; index >= 0; index--) {
            work.charge(1);
            if (point[index] < degrees[index]) {
                point[index]++;
                return true;
            }
            point[index] = 0;
        }
        return false;
    }

    /** Weak compositions, degree first, with the first species' power descending within a degree. */
    static final class GradedMonomials {
        private final int[] exponents;
        private final int maximumDegree;
        private int degree;

        GradedMonomials(int dimension, int maximumDegree) {
            exponents = new int[dimension];
            this.maximumDegree = maximumDegree;
        }

        Monomial current() { return Monomial.of(exponents); }

        boolean advance(CertificateWork work) {
            int tail = exponents[exponents.length - 1];
            for (int index = exponents.length - 2; index >= 0; index--) {
                work.charge(1);
                if (exponents[index] > 0) {
                    exponents[index]--;
                    exponents[index + 1] = tail + 1;
                    for (int next = index + 2; next < exponents.length; next++) {
                        work.charge(1);
                        exponents[next] = 0;
                    }
                    return true;
                }
                tail += exponents[index];
            }
            if (degree == maximumDegree) return false;
            work.charge(exponents.length);
            java.util.Arrays.fill(exponents, 0);
            exponents[0] = ++degree;
            return true;
        }
    }
}
