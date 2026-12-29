package de.regelsuche.math.algorithms.scientific;

import java.util.Optional;

/** Fast path for small integral observations. All products, sums and interpolated
 * values use checked integers. The caller retains the general exact solver on overflow.
 * Reuse the divided-difference denominators for normalized coefficients so the
 * small-integer path needs no arbitrary-precision arithmetic. */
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
        if (!collectNodes(x, y, column, nodes, values) || deadline.stopRequested()) return Optional.empty();

        long[] divisors = dividedDifferences(nodes, values);
        long scale = 1;
        for (long divisor : divisors)
            scale = Math.multiplyExact(scale / gcd(scale, divisor), divisor);
        long[] sum = expandBasis(nodes, values, divisors, scale);
        if (sum[degree] == 0 || !matches(x, y, column, sum, scale, deadline)) return Optional.empty();

        for (int k = 0; k < sum.length; k++) {
            long common = gcd(sum[k], scale);
            sum[k] /= common;
            divisors[k] = scale / common;
            // Keep the 53-bit numerator and denominator limit of the general solver.
            if (Math.abs(sum[k]) >= (1L << 53) || divisors[k] >= (1L << 53)) return Optional.empty();
        }
        return deadline.stopRequested() ? Optional.empty()
                : Optional.of(ExactObservedPolynomial.formula(sum, divisors, column));
    }

    private static boolean collectNodes(double[][] x, double[] y, int column, long[] nodes, long[] values) {
        int used = 0;
        for (int i = 0; i < y.length; i++) {
            double axis = x[i][column];
            if (Math.abs(axis) > 0x1.0p30 || axis != Math.rint(axis)
                    || Math.abs(y[i]) > 0x1.0p53 || y[i] != Math.rint(y[i])) return false;
            if (used == nodes.length || i % 5 == 4) continue;
            int k = 0;
            while (k < used && nodes[k] != (long) axis) k++;
            if (k == used) {
                nodes[used] = (long) axis;
                values[used++] = (long) y[i];
            }
        }
        return used == nodes.length;
    }

    /** Replaces values with the reduced numerators and returns the corresponding denominators. */
    private static long[] dividedDifferences(long[] nodes, long[] values) {
        // Divided differences avoid the huge intermediate Lagrange products
        // for translated inputs. Reduce after each step, before basis expansion.
        long[] divisors = new long[nodes.length];
        java.util.Arrays.fill(divisors, 1);
        for (int order = 1; order < nodes.length; order++) {
            for (int j = nodes.length - 1; j >= order; j--) {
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
        return divisors;
    }

    private static long[] expandBasis(long[] nodes, long[] values, long[] divisors, long scale) {
        int degree = nodes.length - 1;
        long[] sum = new long[nodes.length];
        for (int j = degree; j >= 0; j--) {
            for (int k = degree - j; k > 0; k--)
                sum[k] = Math.subtractExact(sum[k - 1], Math.multiplyExact(sum[k], nodes[j]));
            long term = Math.multiplyExact(values[j], scale / divisors[j]);
            sum[0] = Math.subtractExact(term, Math.multiplyExact(sum[0], nodes[j]));
        }
        return sum;
    }

    private static boolean matches(double[][] x, double[] y, int column, long[] sum, long scale,
                                   EquationSearchDeadline deadline) {
        int degree = sum.length - 1;
        for (int i = 0; i < y.length; i++) {
            if (i % 8 == 0 && deadline.stopRequested()) return false;
            long prediction = sum[degree];
            for (int j = degree - 1; j >= 0; j--)
                prediction = Math.addExact(Math.multiplyExact(prediction, (long) x[i][column]), sum[j]);
            if (prediction != Math.multiplyExact((long) y[i], scale)) return false;
        }
        return true;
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
