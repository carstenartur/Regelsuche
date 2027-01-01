package de.regelsuche.math.algorithms.scientific;

import java.util.function.LongPredicate;

/** Conservative fit-only veto. Probes one axis at a time near its two observed extrema.
 * Extrapolation can legitimately grow quickly. This is neither a domain proof nor a bound. */
final class FormulaRangeProbe {
    private FormulaRangeProbe() {}

    // A unit-sized intercept cannot resolve a direct exp(x) contribution
    // of this size. A real large multiplier is possible, hence the opt-in rule.
    static boolean tinyExponential(double[][] x, int axis) {
        double cutoff = Math.log(Math.ulp(1.0));
        for (var row : x) if (row[axis] >= cutoff) return false;
        return true;
    }

    static boolean accepts(ScientificFormula f, double[][] x, double[] y, LongPredicate spend) {
        double scale = 0;
        for (double v : y) scale = Math.max(scale, Math.abs(v));
        for (int j = 0; j < x[0].length; j++) {
            int lo = 0, hi = 0;
            for (int i = 1; i < x.length; i++) {
                if (x[i][j] < x[lo][j]) lo = i;
                if (x[i][j] > x[hi][j]) hi = i;
            }
            if (x[lo][j] == x[hi][j]) continue;
            double step = .2*x[hi][j] - .2*x[lo][j];
            for (int end : new int[]{lo,hi}) {
                if (!spend.test(2L*f.boundedOperationCount()+3)) return false;
                var row = x[end].clone();
                row[j] += end == lo ? -step : step;
                if (!Double.isFinite(row[j])) return false;
                double value = f.applyAsDouble(row);
                if (!Double.isFinite(value) || Math.abs(value)*1e-6 > scale) return false;
            }
        }
        return true;
    }
}
