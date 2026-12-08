package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/** Bounded numerical screening of already validated predictors on finite input probes. */
final class ExtrapolationSelection {
    private static final int CANDIDATE_LIMIT = 32;
    private static final int PROBE_COUNT = 1024;

    private ExtrapolationSelection() {}

    static Optional<RankedEquation> onTrainingBox(List<RankedEquation> ranked, Optional<RankedEquation> first,
                                                   double[][] x, double[] y) {
        if (ranked.isEmpty()) return Optional.empty();
        double[] lower = x[0].clone();
        double[] upper = lower.clone();
        for (double[] point : x) {
            for (int j = 0; j < point.length; j++) {
                lower[j] = Math.min(lower[j], point[j]);
                upper[j] = Math.max(upper[j], point[j]);
            }
        }
        for (int j = 0; j < lower.length; j++) {
            double halfSpan = upper[j] * 0.5 - lower[j] * 0.5;
            double low = lower[j];
            double high = upper[j];
            double left = Math.max(-Double.MAX_VALUE, low - halfSpan);
            double right = Math.min(Double.MAX_VALUE, high + halfSpan);
            // Without a supplied physical domain, do not introduce a new sign for an observed input.
            if (low >= 0 && left <= 0) left = low == 0 ? 0 : Math.max(Double.MIN_VALUE, low * 0.5);
            if (high <= 0 && right >= 0) right = high == 0 ? 0 : Math.min(-Double.MIN_VALUE, high * 0.5);
            lower[j] = left;
            upper[j] = right;
        }
        var random = new Random(41871);
        var probes = new double[PROBE_COUNT][lower.length];
        for (int i = 0; i < probes.length; i++) {
            for (int j = 0; j < lower.length; j++) {
                double u = i == 0 ? 0 : i == 1 ? 1 : random.nextDouble();
                probes[i][j] = interpolate(lower[j], upper[j], u);
            }
        }
        double[] sorted = y.clone();
        Arrays.sort(sorted);
        int middle = sorted.length / 2;
        double median = interpolate(sorted[(sorted.length - 1) / 2], sorted[middle], 0.5);
        double radius = 1e6 * Math.max(1e-12, Math.max(median - sorted[0], sorted[sorted.length - 1] - median));
        return choose(ranked, first, probes, Math.max(-Double.MAX_VALUE, median - radius),
                Math.min(Double.MAX_VALUE, median + radius));
    }

    static Optional<RankedEquation> onDomain(int width, List<RankedEquation> ranked, Optional<RankedEquation> first,
                                             double[][] probes, double min, double max) {
        if (probes.length == 0 || !Double.isFinite(min) || !Double.isFinite(max) || min > max) {
            throw new IllegalArgumentException("finite ordered response bounds and at least one probe required");
        }
        for (double[] row : probes) {
            if (row == null || row.length != width || !Arrays.stream(row).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("each probe must have one finite value for each input");
            }
        }
        return choose(ranked, first, probes, min, max);
    }

    private static Optional<RankedEquation> choose(List<RankedEquation> ranked, Optional<RankedEquation> first,
                                                    double[][] probes, double min, double max) {
        var seen = new HashSet<String>();
        if (first.isPresent() && ranked.contains(first.get())) {
            var preferred = first.get();
            if (passes(preferred.model(), probes, min, max)) return first;
            seen.add(preferred.model().expression());
        }
        for (var candidate : ranked) {
            if (seen.add(candidate.model().expression()) && passes(candidate.model(), probes, min, max)) {
                return Optional.of(candidate);
            }
            if (seen.size() >= CANDIDATE_LIMIT) break;
        }
        return Optional.empty();
    }

    private static boolean passes(EquationModel model, double[][] probes, double min, double max) {
        for (double[] probe : probes) {
            double prediction = model.predict(probe);
            if (!(prediction >= min && prediction <= max)) return false;
        }
        return true;
    }

    private static double interpolate(double lo, double hi, double fraction) {
        if (fraction == 0) return lo;
        if (fraction == 1) return hi;
        // Distances between opposite finite extrema can overflow.
        if (lo < 0 && hi > 0) return lo * (1 - fraction) + hi * fraction;
        return Math.fma(fraction, hi - lo, lo);
    }
}
