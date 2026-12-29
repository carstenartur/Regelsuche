package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.Optional;

/** Fast path for small integral observations. All products, sums and interpolated
 * values use checked integers. The caller retains the general exact solver on overflow. */
final class IntegralInterpolation {
    private IntegralInterpolation() {}

    static Optional<ScientificFormula> fit(double[][] x, double[] y, int column, int degree,
                                            EquationSearchDeadline deadline) {
        try {
            return interpolate(x, y, column, degree, deadline);
        } catch (ArithmeticException overflow) {
            return Optional.empty();
        }
    }

    private static Optional<ScientificFormula> interpolate(double[][] x, double[] y, int column, int degree,
                                                           EquationSearchDeadline deadline) {
        long[] nodes = new long[degree + 1];
        long[] values = new long[nodes.length];
        int used = 0;
        for (int i = 0; i < y.length; i++) {
            double axis = x[i][column];
            if (Math.abs(axis) > 0x1.0p30 || axis != Math.rint(axis)
                    || Math.abs(y[i]) > 0x1.0p53 || y[i] != Math.rint(y[i])) return Optional.empty();
            if (used == nodes.length || i % 5 == 4) continue;
            int k = 0;
            while (k < used && nodes[k] != (long) axis) k++;
            if (k == used) {
                nodes[used] = (long) axis;
                values[used++] = (long) y[i];
            }
        }
        if (used < nodes.length || deadline.stopRequested()) return Optional.empty();

        // Divided differences avoid the huge intermediate Lagrange products
        // for translated inputs. Reduce after each step, before basis expansion.
        long[] divisors = new long[used];
        java.util.Arrays.fill(divisors, 1);
        for (int order = 1; order < used; order++) {
            for (int j = degree; j >= order; j--) {
                long difference = Math.subtractExact(Math.multiplyExact(values[j], divisors[j - 1]),
                        Math.multiplyExact(values[j - 1], divisors[j]));
                long divisor = Math.multiplyExact(Math.multiplyExact(divisors[j], divisors[j - 1]),
                        nodes[j] - nodes[j - order]);
                long common = gcd(difference, divisor);
                if (divisor < 0) common = -common;
                values[j] = difference / common;
                divisors[j] = divisor / common;
            }
        }
        long scale = 1;
        for (long divisor : divisors)
            scale = Math.multiplyExact(scale / gcd(scale, divisor), divisor);
        long[] sum = new long[used];
        for (int j = degree; j >= 0; j--) {
            for (int k = degree - j; k > 0; k--)
                sum[k] = Math.subtractExact(sum[k - 1], Math.multiplyExact(sum[k], nodes[j]));
            long term = Math.multiplyExact(values[j], scale / divisors[j]);
            sum[0] = Math.subtractExact(term, Math.multiplyExact(sum[0], nodes[j]));
        }
        if (sum[degree] == 0) return Optional.empty();
        for (int i = 0; i < y.length; i++) {
            if (i % 8 == 0 && deadline.stopRequested()) return Optional.empty();
            long prediction = sum[degree];
            for (int j = degree - 1; j >= 0; j--)
                prediction = Math.addExact(Math.multiplyExact(prediction, (long) x[i][column]), sum[j]);
            if (prediction != Math.multiplyExact((long) y[i], scale)) return Optional.empty();
        }
        var result = new ExactRational[used];
        for (int k = 0; k < used; k++)
            result[k] = new ExactRational(BigInteger.valueOf(sum[k]), BigInteger.valueOf(scale));
        return ExactObservedPolynomial.representable(result) && !deadline.stopRequested()
                ? Optional.of(ExactObservedPolynomial.formula(result, column)) : Optional.empty();
    }

    private static long gcd(long a, long b) {
        a = Math.absExact(a);
        b = Math.absExact(b);
        while (b != 0) {
            long rest = a % b;
            a = b;
            b = rest;
        }
        return a;
    }
}
