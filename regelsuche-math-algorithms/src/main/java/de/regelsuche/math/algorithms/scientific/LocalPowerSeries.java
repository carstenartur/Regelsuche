package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Optional;

/**
 * Polynomial approximation in t = (x - center) / radius. Fit in a Chebyshev
 * basis by pivoted QR before converting to ascending powers of t. These are
 * estimated Taylor coefficients of the approximation, not exact derivatives.
 */
public record LocalPowerSeries(double center, double radius, double[] coefficients) {
    public LocalPowerSeries {
        if (!Double.isFinite(center) || !(radius > 0) || !Double.isFinite(radius)
                || coefficients.length < 2 || coefficients.length > 21
                || !Arrays.stream(coefficients).allMatch(Double::isFinite)) {
            throw new IllegalArgumentException("Invalid finite expansion");
        }
        coefficients = coefficients.clone();
    }

    @Override public double[] coefficients() { return coefficients.clone(); }

    public static Optional<LocalPowerSeries> fit(double[] x, double[] y, int degree) {
        if (degree < 1 || degree > 20 || x.length != y.length || x.length <= degree
                || x.length > ScientificEquationSearch.MAX_SAMPLED_ROWS
                || !Arrays.stream(x).allMatch(Double::isFinite) || !Arrays.stream(y).allMatch(Double::isFinite)) {
            throw new IllegalArgumentException("Expected finite paired data and degree 1 to 20");
        }
        var range = Arrays.stream(x).summaryStatistics();
        double center = range.getMin() / 2 + range.getMax() / 2;
        double radius = range.getMax() / 2 - range.getMin() / 2;
        if (!(radius > 0)) return Optional.empty();
        double[][] basis = new double[degree + 1][x.length];
        for (int i = 0; i < x.length; i++) {
            double t = (x[i] - center) / radius;
            basis[0][i] = 1;
            basis[1][i] = t;
            for (int j = 2; j <= degree; j++) basis[j][i] = 2 * t * basis[j - 1][i] - basis[j - 2][i];
        }
        double[] weights = CenteredLeastSquares.solveUncenteredFullRank(basis, y.clone());
        if (weights == null) return Optional.empty();
        double[] series = new double[degree + 1];
        double[] last = new double[degree + 1];
        double[] current = new double[degree + 1];
        last[0] = 1;
        current[1] = 1;
        series[0] = weights[0];
        for (int j = 1; j <= degree; j++) {
            double[] next = new double[degree + 1];
            for (int i = 0; i <= degree; i++) {
                series[i] += weights[j] * current[i];
                next[i] = (i == 0 ? 0 : 2 * current[i - 1]) - last[i];
            }
            last = current;
            current = next;
        }
        return Arrays.stream(series).allMatch(Double::isFinite)
                ? Optional.of(new LocalPowerSeries(center, radius, series)) : Optional.empty();
    }

    /** Solve Q(t) F(t) = P(t) through order m+n, Q(0)=1. No pole cancellation is assumed. */
    public Optional<Pade> pade(int m, int n) {
        if (m < 0 || n < 1 || n > 2 || m >= coefficients.length - n) {
            throw new IllegalArgumentException("Insufficient order or unsupported denominator degree");
        }
        double[][] columns = new double[n][n];
        double[] rhs = new double[n];
        for (int i = 0; i < n; i++) {
            rhs[i] = -coefficients[m + i + 1];
            for (int j = 0; j < n; j++) {
                int k = m + i - j;
                if (k >= 0) columns[j][i] = coefficients[k];
            }
        }
        double[] solution = CenteredLeastSquares.solveUncenteredFullRank(columns, rhs);
        if (solution == null || !Arrays.stream(solution).allMatch(Double::isFinite)) return Optional.empty();
        double[] q = new double[n + 1];
        q[0] = 1;
        System.arraycopy(solution, 0, q, 1, n);
        double[] p = new double[m + 1];
        for (int i = 0; i <= m; i++) {
            for (int j = 0; j <= Math.min(i, n); j++) p[i] += coefficients[i - j] * q[j];
        }
        if (!Arrays.stream(p).allMatch(Double::isFinite)) return Optional.empty();
        return Optional.of(new Pade(p, q));
    }

    /** Numerator and denominator in normalized coordinates. Roots are possible poles only. */
    public record Pade(double[] numerator, double[] denominator) {
        public Pade {
            numerator = numerator.clone();
            denominator = denominator.clone();
            if (numerator.length == 0 || denominator.length < 2 || denominator.length > 3
                    || denominator[0] != 1 || !Arrays.stream(numerator).allMatch(Double::isFinite)
                    || !Arrays.stream(denominator).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("Invalid Padé coefficients");
            }
        }
        @Override public double[] numerator() { return numerator.clone(); }
        @Override public double[] denominator() { return denominator.clone(); }

        public boolean denominatorZeroInUnitInterval() {
            double a = denominator.length == 3 ? denominator[2] : 0;
            double b = denominator[1];
            if (1 + a <= Math.abs(b)) return true;
            return a > 0 && Math.abs(b) <= 2 * a && b * b >= 4 * a;
        }
    }

    /** Estimate y''' = a y'' + b y' by a recurrence on normalized derivatives. */
    public Optional<DerivativeLaw> derivativeLaw() {
        if (coefficients.length < 7) return Optional.empty();
        double[] d = Arrays.copyOf(coefficients, 7);
        for (int i = 2, factorial = 1; i < d.length; i++) {
            factorial *= i;
            d[i] *= factorial;
        }
        if (!Arrays.stream(d).allMatch(Double::isFinite)) return Optional.empty();
        double[][] columns = {Arrays.copyOfRange(d, 2, 6), Arrays.copyOfRange(d, 1, 5)};
        double[] law = CenteredLeastSquares.solveUncenteredFullRank(columns, Arrays.copyOfRange(d, 3, 7));
        if (law == null || !Arrays.stream(law).allMatch(Double::isFinite)) return Optional.empty();
        return Optional.of(new DerivativeLaw(law[0], law[1]));
    }

    /** Coefficients in t, not in the original x coordinate. */
    public record DerivativeLaw(double a, double b) {}
}
