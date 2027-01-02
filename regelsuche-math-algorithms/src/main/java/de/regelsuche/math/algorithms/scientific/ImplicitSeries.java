package de.regelsuche.math.algorithms.scientific;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;
import static java.math.BigInteger.valueOf;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Exact integer series B = F(x, B(x), B(x²), ...) determined one coefficient at a time. */
public final class ImplicitSeries {
    public static final int MAX_DEGREE = 256;

    @FunctionalInterface
    public interface Equation {
        BigInteger at(ImplicitSeries b, int n);
    }

    private final List<BigInteger> values = new ArrayList<>();
    private final BigInteger[][] powers;
    private final int[] phi = new int[MAX_DEGREE + 1];

    private ImplicitSeries(int degree) {
        if (degree < 0 || degree > MAX_DEGREE) throw new IllegalArgumentException("Invalid degree");
        powers = new BigInteger[MAX_DEGREE + 1][degree + 1];
        // The divisor sum of Euler’s totient at d equals d.
        for (int d = 1; d < phi.length; d++) {
            phi[d] += d;
            for (int k = 2*d; k < phi.length; k += d) phi[k] -= phi[d];
        }
    }

    /** At degree n, rhs may access B through n−1. Output may also access the newly solved term. */
    public static List<BigInteger> solve(int degree, Equation rhs, Equation output, Runnable guard) {
        var series = new ImplicitSeries(degree);
        var result = new ArrayList<BigInteger>();
        for (int n = 0; n <= degree; n++) {
            guard.run();
            series.values.add(java.util.Objects.requireNonNull(rhs.at(series, n)));
            result.add(output.at(series, n));
        }
        guard.run();
        return List.copyOf(result);
    }

    public BigInteger coefficient(int n) {
        if (n >= values.size()) throw new IllegalArgumentException("Unresolved coefficient " + n);
        return n < 0 ? ZERO : values.get(n);
    }

    /** [x^n] B(x^k). */
    public BigInteger substitute(int k, int n) {
        if (k < 1) throw new IllegalArgumentException("Expected positive substitution");
        return n % k == 0 ? coefficient(n/k) : ZERO;
    }

    /** [x^n] B(x)^p, caching only fully determined coefficients. */
    public BigInteger power(int p, int n) {
        if (p < 0 || p > MAX_DEGREE) throw new IllegalArgumentException("Invalid exponent");
        if (p == 0) return n == 0 ? ONE : ZERO;
        if (n < 0 || p == 1 || n >= values.size()) return coefficient(n);
        if (powers[p][n] == null) {
            BigInteger sum = ZERO;
            for (int j = 0; j <= n; j++) sum = sum.add(coefficient(j).multiply(power(p-1, n-j)));
            powers[p][n] = sum;
        }
        return powers[p][n];
    }

    private BigInteger mixed(int p, int q, int n) {
        if (p == 0) return n % 2 == 0 ? power(q, n/2) : ZERO;
        BigInteger sum = ZERO;
        for (int j = 0; 2*j <= n; j++) sum = sum.add(power(p, n-2*j).multiply(power(q, j)));
        return sum;
    }

    /** Cycle index of the dihedral action on m vertices, evaluated at B(x), B(x²), ... */
    public BigInteger dihedral(int m, int n) {
        if (m < 3 || m > MAX_DEGREE) throw new IllegalArgumentException("Invalid polygon size");
        BigInteger rotations = ZERO;
        for (int d = 1; d <= m; d++)
            if (m % d == 0 && n % d == 0)
                rotations = rotations.add(power(m/d, n/d).multiply(valueOf(phi[d])));
        BigInteger reflections = m % 2 == 1 ? mixed(1, m/2, n).multiply(valueOf(m))
                : mixed(2, m/2-1, n).add(mixed(0, m/2, n)).multiply(valueOf(m/2));
        return exact(rotations.add(reflections), 2*m);
    }

    private static BigInteger exact(BigInteger value, int divisor) {
        var parts = value.divideAndRemainder(valueOf(divisor));
        if (parts[1].signum() != 0) throw new ArithmeticException("Non-integral series coefficient");
        return parts[0];
    }

    // OEIS A381961, V. Jovovic (2026-12-07). Differentiate in B1 before substitution.
    public static List<BigInteger> planarSquares(int degree, Runnable guard) {
        return solve(degree, ImplicitSeries::branch, ImplicitSeries::graphs, guard);
    }

    private BigInteger pair(int n) {
        return exact(power(2, n).add(substitute(2, n)), 2);
    }

    private BigInteger branch(int n) {
        if (n == 0) return ONE;
        var sum = coefficient(n-3).add(coefficient(n-4)).add(pair(n-1));
        for (int m = 4; m <= n; m += 2)
            sum = sum.add(exact(power(m-1, n-m).add(mixed(1, m/2-1, n-m)), 2));
        return sum;
    }

    private BigInteger graphs(int n) {
        var triple = exact(power(3, n-1).add(mixed(1, 1, n-1).multiply(valueOf(3)))
                .add(substitute(3, n-1).shiftLeft(1)), 6);
        var sum = coefficient(n).add(substitute(2, n)).add(n == 4 ? ONE : ZERO)
                .add(pair(n-3)).add(pair(n-4)).subtract(pair(n)).add(triple);
        for (int m = 4; m <= n; m += 2) sum = sum.add(dihedral(m, n-m));
        return sum;
    }

    /** OEIS A000081 from the logarithmic derivative of B = x exp(sum B(x^k)/k). */
    public static List<BigInteger> rootedTrees(int degree, Runnable guard) {
        return solve(degree, (b, n) -> {
            if (n < 2) return valueOf(n);
            BigInteger total = ZERO;
            for (int d = 1; d < n; d++) {
                var count = b.coefficient(d).multiply(valueOf(d));
                for (int k = d; k < n; k += d) total = total.add(count.multiply(b.coefficient(n-k)));
            }
            return exact(total, n-1);
        }, ImplicitSeries::coefficient, guard);
    }
}
