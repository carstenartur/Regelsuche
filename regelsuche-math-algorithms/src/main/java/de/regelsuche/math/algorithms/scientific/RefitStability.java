package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.List;

/** Checks the final refit against the same rule fitted in the training folds. */
final class RefitStability {
    private RefitStability() { }

    static boolean accepts(double[][] x, double[] y, EquationModel refit, List<EquationModel> folds) {
        var range = Arrays.stream(y).summaryStatistics();
        double scale = Math.max(Math.abs(range.getMin()), Math.abs(range.getMax()));
        double tolerance = Math.max(range.getMax() - range.getMin(), 32 * Math.ulp(scale));
        if (!Double.isFinite(tolerance)) return false;
        for (double[] row : x) {
            if (!supported(row, refit, folds, tolerance)) return false;
        }
        // Move only an observed extremum along its own axis. Retain all tied boundary
        // rows so the result does not depend on which of them happens to come first.
        for (int j = 0; j < x[0].length; j++) {
            double low = x[0][j];
            double high = low;
            for (double[] row : x) {
                low = Math.min(low, row[j]);
                high = Math.max(high, row[j]);
            }
            if (low == high) continue;
            double margin = high * 0.5 - low * 0.5;
            for (double[] row : x) {
                if (row[j] != low && row[j] != high) continue;
                double[] probe = row.clone();
                // On one-sided data, approach zero by at most half the distance.
                // A synthetic sign change can invalidate a legitimate logarithm or root.
                if (row[j] == low) {
                    probe[j] = low >= 0 ? Math.max(low * 0.5, low - margin) : low - margin;
                } else {
                    probe[j] = high <= 0 ? Math.min(high * 0.5, high + margin) : high + margin;
                }
                if (!Double.isFinite(probe[j]) || !supported(probe, refit, folds, tolerance)) return false;
            }
        }
        return true;
    }

    private static boolean supported(double[] point, EquationModel refit, List<EquationModel> folds,
                                     double tolerance) {
        double prediction = refit.predict(point);
        if (!Double.isFinite(prediction)) return false;
        int support = 0;
        for (EquationModel fold : folds) {
            double other = fold.predict(point);
            if (Double.isFinite(other) && Math.abs(other - prediction) <= tolerance) support++;
        }
        return support > folds.size() / 2;
    }
}
