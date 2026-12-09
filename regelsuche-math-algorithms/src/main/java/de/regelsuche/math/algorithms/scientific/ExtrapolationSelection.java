package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;

/** Bounded numerical screening of already validated predictors on finite input probes. */
final class ExtrapolationSelection {
    private static final int CANDIDATE_LIMIT = 32;
    private static final int PROBE_COUNT = 1024;

    private ExtrapolationSelection() {}

    static Optional<RankedEquation> onTrainingBox(List<RankedEquation> ranked, Optional<RankedEquation> first,
                                                   double[][] x, double[] y) {
        if (ranked.isEmpty()) return Optional.empty();
        return screen(ranked, first, x, y, false);
    }

    static Optional<RankedEquation> extended(int width, List<RankedEquation> ranked, Optional<RankedEquation> first,
                                             double[][] x, double[] y) {
        if (x.length == 0 || x.length != y.length || !Arrays.stream(y).allMatch(Double::isFinite)) {
            throw new IllegalArgumentException("each observation must have a finite response");
        }
        checkRows(width, x);
        return screen(ranked, first, x, y, true);
    }

    private static Optional<RankedEquation> screen(List<RankedEquation> ranked, Optional<RankedEquation> first,
                                                    double[][] x, double[] y, boolean extended) {
        var near = expandedBox(x, 1).probes();
        double[] sorted = y.clone();
        Arrays.sort(sorted);
        int middle = sorted.length / 2;
        double median = interpolate(sorted[(sorted.length - 1) / 2], sorted[middle], 0.5);
        double radius = 1e6 * Math.max(1e-12, Math.max(median - sorted[0], sorted[sorted.length - 1] - median));
        double min = Math.max(-Double.MAX_VALUE, median - radius);
        double max = Math.min(Double.MAX_VALUE, median + radius);
        var baseline = choose(ranked, first, model -> passes(model, near, min, max));
        if (!extended || baseline.isEmpty()) return baseline;
        var incumbent = baseline.get();
        // An inferred outer domain can cross a real physical boundary. Do not displace
        // a law at numerical precision, or pay an order of magnitude in either fold.
        if (Math.max(incumbent.interiorNmse(), incumbent.edgeNmse()) <= 1e-24) return baseline;
        var far = expandedBox(x, 2);
        var outer = far.probes();
        var alternative = choose(ranked, first, model -> passes(model, near, min, max)
                && (model.formula().filter(f -> FormulaDomain.finiteOn(f, far.lower, far.upper)).isPresent()
                    || passes(model, outer, -Double.MAX_VALUE, Double.MAX_VALUE)
                        && model.formula().flatMap(f -> FormulaDomainWitness.find(f, far.lower, far.upper)).isEmpty()));
        return alternative.filter(r -> r.interiorNmse() <= 10 * incumbent.interiorNmse()
                && r.edgeNmse() <= 10 * incumbent.edgeNmse()).or(() -> baseline);
    }

    private static Box expandedBox(double[][] x, int halfSpans) {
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
            double left = Math.max(-Double.MAX_VALUE, low - halfSpans * halfSpan);
            double right = Math.min(Double.MAX_VALUE, high + halfSpans * halfSpan);
            // Without a supplied physical domain, do not introduce a new sign for an observed input.
            if (low >= 0 && left <= 0) left = low == 0 ? 0 : Math.max(Double.MIN_VALUE, low * 0.5);
            if (high <= 0 && right >= 0) right = high == 0 ? 0 : Math.min(-Double.MIN_VALUE, high * 0.5);
            lower[j] = left;
            upper[j] = right;
        }
        return new Box(lower, upper);
    }

    private record Box(double[] lower, double[] upper) {
        double[][] probes() {
            var random = new Random(41871);
            var probes = new double[PROBE_COUNT][lower.length];
            for (int i = 0; i < probes.length; i++) {
                for (int j = 0; j < lower.length; j++) {
                    double u = i == 0 ? 0 : i == 1 ? 1 : random.nextDouble();
                    probes[i][j] = interpolate(lower[j], upper[j], u);
                }
            }
            return probes;
        }

        boolean covers(ScientificFormula formula, double min, double max, int depth) {
            if (FormulaDomain.finiteOn(formula, lower, upper, min, max)) return true;
            if (depth == 8 || formula.portableTree().isEmpty()) return false;
            for (int i = 0; i < lower.length; i++) {
                int axis = (i + depth) % lower.length;
                double mid = interpolate(lower[axis], upper[axis], .5);
                if (mid <= lower[axis] || mid >= upper[axis]) continue;
                double[] left = upper.clone();
                double[] right = lower.clone();
                left[axis] = mid;
                right[axis] = mid;
                return new Box(lower, left).covers(formula, min, max, depth + 1)
                        && new Box(right, upper).covers(formula, min, max, depth + 1);
            }
            return false;
        }
    }

    static Optional<RankedEquation> onBox(int width, List<RankedEquation> ranked, Optional<RankedEquation> first,
                                          double[] lower, double[] upper, double min, double max) {
        var box = new Box(lower.clone(), upper.clone());
        checkRows(width, new double[][] {box.lower, box.upper});
        if (!Double.isFinite(min) || !Double.isFinite(max) || min > max) {
            throw new IllegalArgumentException("finite ordered response bounds required");
        }
        for (int i = 0; i < width; i++) {
            if (box.lower[i] > box.upper[i]) throw new IllegalArgumentException("reversed input bounds");
        }
        return choose(ranked, first, model -> model.formula().filter(f -> box.covers(f, min, max, 0)).isPresent());
    }

    static Optional<RankedEquation> onDomain(int width, List<RankedEquation> ranked, Optional<RankedEquation> first,
                                             double[][] probes, double min, double max) {
        if (probes.length == 0 || !Double.isFinite(min) || !Double.isFinite(max) || min > max) {
            throw new IllegalArgumentException("finite ordered response bounds and at least one probe required");
        }
        checkRows(width, probes);
        return choose(ranked, first, model -> passes(model, probes, min, max));
    }

    private static void checkRows(int width, double[][] probes) {
        for (double[] row : probes) {
            if (row == null || row.length != width || !Arrays.stream(row).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("each probe must have one finite value for each input");
            }
        }
    }

    private static Optional<RankedEquation> choose(List<RankedEquation> ranked, Optional<RankedEquation> first,
                                                    Predicate<EquationModel> eligible) {
        var seen = new HashSet<String>();
        if (first.isPresent() && ranked.contains(first.get())) {
            var preferred = first.get();
            if (eligible.test(preferred.model())) return first;
            seen.add(preferred.model().expression());
        }
        for (var candidate : ranked) {
            if (seen.add(candidate.model().expression()) && eligible.test(candidate.model())) {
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
