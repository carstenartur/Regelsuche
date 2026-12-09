package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/** Fitting-only stopping heuristic; agreement inside the observed box is not an extrapolation proof. */
final class AdaptiveSearchDecision {
    private static final int MAX_COMPARISONS = 12;

    private AdaptiveSearchDecision() {}

    static boolean needsMore(List<EquationModel> candidates, double[][] x, double[] y) {
        var accurate = new ArrayList<EquationModel>();
        var seen = new HashSet<String>();
        var ordered = new ArrayList<>(candidates);
        ordered.sort(Comparator.comparingInt(EquationModel::complexity).thenComparing(EquationModel::expression));
        for (var candidate : ordered) {
            if (seen.add(candidate.expression()) && matches(candidate, x, y)) {
                accurate.add(candidate);
                if (accurate.size() == MAX_COMPARISONS) break;
            }
        }
        if (accurate.isEmpty()) return true;
        int width = x[0].length;
        var low = x[0].clone();
        var high = x[0].clone();
        double scale = 0;
        for (int i = 0; i < x.length; i++) {
            scale = Math.max(scale, Math.abs(y[i]));
            for (int j = 0; j < width; j++) {
                low[j] = Math.min(low[j], x[i][j]);
                high[j] = Math.max(high[j], x[i][j]);
            }
        }
        var probe = new double[width];
        // Include boundaries and midpoint; other points vary independently across columns.
        // No target or input from either held-out validation fold is inspected.
        for (int i = 0; i < 19; i++) {
            for (int j = 0; j < width; j++) {
                double fraction = i < 3 ? i * 0.5 : ((i * (2 * j + 1)) % 17) / 16.0;
                probe[j] = (1 - fraction) * low[j] + fraction * high[j];
            }
            double reference = accurate.getFirst().predict(probe);
            if (!Double.isFinite(reference)) return true;
            for (int j = 1; j < accurate.size(); j++) {
                double prediction = accurate.get(j).predict(probe);
                if (!Double.isFinite(prediction)) return true;
                double magnitude = Math.max(scale, Math.max(Math.abs(reference), Math.abs(prediction)));
                if (magnitude > 0 && Math.abs(reference / magnitude - prediction / magnitude) > 1e-7) return true;
            }
        }
        return false;
    }

    private static boolean matches(EquationModel model, double[][] x, double[] y) {
        double spread = 0;
        for (double value : y) spread = Math.max(spread, Math.abs(value - y[0]));
        for (int i = 0; i < x.length; i++) {
            double prediction = model.predict(x[i]);
            // Near underflow, an ULP allowance must not erase the entire measured signal.
            double rounding = Math.min(64 * Math.ulp(y[i]), 1e-8 * Math.abs(y[i]));
            double tolerance = 1e-9 * Math.min(spread, Math.abs(y[i])) + rounding;
            if (!Double.isFinite(prediction) || Math.abs(prediction - y[i]) > tolerance) return false;
        }
        return true;
    }
}
