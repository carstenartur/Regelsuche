package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;

/** Nested affine regressions for one or two block columns, in the proposal's response coordinates. */
final class NestedSeparableFits {
    private NestedSeparableFits() {}

    record Fit(double[] slopes, double offset, int parameters) {}

    /**
     * Consider each subset of signed unit slopes, with a fitted or a zero intercept. Refitting
     * after imposing the restrictions lets the remaining coefficients adjust. Compare the Gaussian
     * BIC on the fit rows only; model ranking still uses both untouched validation folds.
     */
    static List<Fit> fit(double[][] columns, double[] y, double magnitude, double offset, double[] free) {
        var result = new ArrayList<Fit>();
        if (magnitude == 0) return result;
        int n = y.length;
        double roundoff = 32 * Math.ulp(1.0);
        double loss = Math.max(loss(columns, y, magnitude, free, offset), n * roundoff * roundoff);
        if (!Double.isFinite(loss)) return result;
        int freeParameters = free.length + (offset == 0 ? 0 : 1);
        for (int units = 0; units < (1 << free.length); units++) {
            double[] residual = y.clone();
            double[] preset = new double[free.length];
            int[] remaining = new int[free.length - Integer.bitCount(units)];
            int next = 0;
            for (int j = 0; j < free.length; j++) {
                if ((units & (1 << j)) == 0) {
                    remaining[next++] = j;
                } else {
                    preset[j] = Math.copySign(1.0, free[j]);
                    for (int i = 0; i < n; i++) residual[i] -= preset[j] * columns[j][i];
                }
            }
            for (boolean withOffset : new boolean[]{false, true}) {
                int parameters = remaining.length + (withOffset ? 1 : 0);
                if (parameters >= freeParameters || withOffset && offset == 0) continue;
                Fit candidate = refit(columns, residual, preset, remaining, withOffset, parameters);
                if (candidate == null) continue;
                double limit = loss * Math.exp((freeParameters - parameters) * Math.log(n) / n);
                if (loss(columns, y, magnitude, candidate.slopes, candidate.offset) <= limit) {
                    result.add(candidate);
                }
            }
        }
        return result;
    }

    private static Fit refit(double[][] columns, double[] residual, double[] preset, int[] remaining,
                             boolean withOffset, int parameters) {
        double[] slopes = preset.clone();
        if (remaining.length > 0) {
            double[][] work = new double[remaining.length][];
            for (int j = 0; j < remaining.length; j++) {
                work[j] = withOffset ? columns[remaining[j]].clone() : mirror(columns[remaining[j]]);
            }
            double[] response = withOffset ? residual.clone() : mirror(residual);
            double[] estimates = CenteredLeastSquares.solve(work, response);
            for (int j = 0; j < remaining.length; j++) {
                if (!Double.isFinite(estimates[j]) || estimates[j] == 0) return null;
                slopes[remaining[j]] = estimates[j];
            }
        }
        double offset = 0;
        if (withOffset) {
            for (int i = 0; i < residual.length; i++) {
                double value = residual[i];
                for (int j : remaining) value -= slopes[j] * columns[j][i];
                offset += value / residual.length;
            }
        }
        return Double.isFinite(offset) ? new Fit(slopes, offset, parameters) : null;
    }

    // Opposite observations give the centered QR solver an exactly zero intercept in real arithmetic.
    private static double[] mirror(double[] values) {
        int n = values.length;
        double[] paired = new double[2 * n];
        for (int i = 0; i < n; i++) {
            paired[i] = values[i];
            paired[n + i] = -values[i];
        }
        return paired;
    }

    private static double loss(double[][] columns, double[] y, double magnitude, double[] slopes, double offset) {
        double sum = 0;
        for (int i = 0; i < y.length; i++) {
            double estimate = offset;
            for (int j = 0; j < columns.length; j++) estimate += slopes[j] * columns[j][i];
            double residual = estimate / magnitude - y[i] / magnitude;
            sum += residual * residual;
        }
        return sum;
    }
}
