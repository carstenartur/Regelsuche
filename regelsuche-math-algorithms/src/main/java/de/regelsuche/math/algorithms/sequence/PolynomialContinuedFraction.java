package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntFunction;

/** Sufficient exact convergence test for a0 + b1/(a1 + b2/(a2 + ...)). */
public final class PolynomialContinuedFraction {
    private static final int MAX_DEGREE = 16;
    private static final int MAX_COEFFICIENT_BITS = 512;
    public static final int MAX_ENCLOSURE_DEPTH = 256;

    private PolynomialContinuedFraction() {
    }

    /**
     * Both integer polynomials are given in ascending powers of the index. For n >= 1
     * the partial denominators must have one sign and the partial numerators must be
     * positive. Nonnegative forward differences certify these inequalities on every
     * positive integer. An empty result means that this sufficient test did not apply.
     */
    public static Optional<Convergence> proveConvergence(List<BigInteger> partialDenominators,
                                                         List<BigInteger> partialNumerators) {
        var a = checkedPolynomial(partialDenominators);
        var b = checkedPolynomial(partialNumerators);
        var aDifferences = differences(a.size() - 1, n -> evaluate(a, n));
        int sign = aDifferences.getFirst().signum();
        if (!positiveOnPositiveIntegers(aDifferences, sign)
                || !positiveOnPositiveIntegers(differences(b.size() - 1, n -> evaluate(b, n)), 1)) {
            return Optional.empty();
        }
        int degree = Math.max(2 * (a.size() - 1), b.size() - 1);
        var products = differences(degree, n -> evaluate(a, n).multiply(evaluate(a, n + 1)));
        var numerators = differences(degree, n -> evaluate(b, n + 1));
        BigInteger k = contractionCoefficient(products, numerators);
        return k.signum() > 0 ? Optional.of(new Convergence(a, b, k)) : Optional.empty();
    }

    /* In the binomial basis at 1, nonnegative coefficients certify pointwise nonnegativity.
       The first numerator difference is positive, so an upper bound always exists. */
    private static BigInteger contractionCoefficient(List<BigInteger> products, List<BigInteger> numerators) {
        BigInteger k = products.getFirst().divide(numerators.getFirst());
        for (int i = 1; i < products.size(); i++) {
            if (products.get(i).signum() < 0 || numerators.get(i).signum() < 0) return BigInteger.ZERO;
            if (numerators.get(i).signum() > 0) k = k.min(products.get(i).divide(numerators.get(i)));
        }
        return k;
    }

    private static boolean positiveOnPositiveIntegers(List<BigInteger> coefficients, int sign) {
        return coefficients.getFirst().signum() * sign > 0
                && coefficients.stream().allMatch(value -> value.signum() * sign >= 0);
    }

    static List<BigInteger> checkedPolynomial(List<BigInteger> values) {
        if (values.isEmpty() || values.size() > MAX_DEGREE + 1) {
            throw new IllegalArgumentException("supply between 1 and 17 ascending integer coefficients");
        }
        var copy = List.copyOf(values);
        if (copy.stream().anyMatch(value -> value.abs().bitLength() > MAX_COEFFICIENT_BITS)) {
            throw new IllegalArgumentException("continued fraction coefficient exceeds 512 bits");
        }
        return copy;
    }

    private static BigInteger evaluate(List<BigInteger> polynomial, int n) {
        BigInteger x = BigInteger.valueOf(n);
        BigInteger result = BigInteger.ZERO;
        for (int i = polynomial.size() - 1; i >= 0; i--) {
            result = result.multiply(x).add(polynomial.get(i));
        }
        return result;
    }

    /* Δ^j f(1) for all j up to the known polynomial degree, exactly. */
    private static List<BigInteger> differences(int degree, IntFunction<BigInteger> function) {
        var row = new BigInteger[degree + 1];
        for (int i = 0; i < row.length; i++) row[i] = function.apply(i + 1);
        var result = new ArrayList<BigInteger>(row.length);
        for (int length = row.length; length > 0; length--) {
            result.add(row[0]);
            for (int j = 1; j < length; j++) row[j - 1] = row[j].subtract(row[j - 1]);
        }
        return result;
    }

    /** Closed rational interval containing the infinite continued fraction. */
    public record Enclosure(ExactRational lower, ExactRational upper) {
        public Enclosure {
            Objects.requireNonNull(lower, "lower");
            if (lower.compareTo(upper) > 0) throw new IllegalArgumentException("reversed interval");
        }

        public ExactRational width() {
            return upper.subtract(lower);
        }
    }

    /** Bound to the exact source polynomials. Instances are only created by the proof check. */
    public static final class Convergence {
        private final List<BigInteger> a;
        private final List<BigInteger> b;
        private final BigInteger k;

        private Convergence(List<BigInteger> a, List<BigInteger> b, BigInteger k) {
            this.a = a;
            this.b = b;
            this.k = k;
        }

        /** Every adjacent-convergent interval shrinks by at least this factor in the denominator. */
        public BigInteger widthDivisor() {
            return k.add(BigInteger.ONE);
        }

        /** The convergents at depth-1 and depth enclose the unique limit; depth starts at one. */
        public Enclosure enclose(int depth) {
            if (depth < 1 || depth > MAX_ENCLOSURE_DEPTH) {
                throw new IllegalArgumentException("continued fraction enclosure depth must be in [1, 256]");
            }
            BigInteger p0 = BigInteger.ONE;
            BigInteger q0 = BigInteger.ZERO;
            BigInteger p1 = a.getFirst();
            BigInteger q1 = BigInteger.ONE;
            for (int n = 1; n <= depth; n++) {
                BigInteger an = evaluate(a, n);
                BigInteger bn = evaluate(b, n);
                BigInteger p2 = an.multiply(p1).add(bn.multiply(p0));
                BigInteger q2 = an.multiply(q1).add(bn.multiply(q0));
                p0 = p1;
                q0 = q1;
                p1 = p2;
                q1 = q2;
            }
            var first = new ExactRational(p0, q0);
            var second = new ExactRational(p1, q1);
            return first.compareTo(second) <= 0 ? new Enclosure(first, second) : new Enclosure(second, first);
        }
    }
}
