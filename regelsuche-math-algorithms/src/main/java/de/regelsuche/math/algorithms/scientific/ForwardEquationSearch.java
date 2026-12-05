package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.PowerProductSearch.Factor;
import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Column;
import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Weighted;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Forward least squares on fit rows. The returned models are in growth order, including the mean. */
final class ForwardEquationSearch {
    static final int MAX_TERMS = 10;
    static final double DEFAULT_TARGET_NMSE = 1e-12;
    private static final double RANK_TOLERANCE_SQUARED = 1e-20;
    private static final String FAMILY = "forward_additive";

    private ForwardEquationSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, DEFAULT_TARGET_NMSE, MAX_TERMS);
    }

    static List<EquationModel> fit(double[][] x, double[] y, double targetNmse, int maxTerms) {
        double magnitude = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        double mean = magnitude == 0 ? 0 : magnitude * Arrays.stream(y).map(v -> v / magnitude).average().orElseThrow();
        var models = new ArrayList<EquationModel>();
        models.add(new EquationModel(FAMILY, Double.toString(mean), 1, 1, row -> mean));
        if (magnitude == 0 || maxTerms == 0 || y.length < 12 || x[0].length > 6) return models;

        double[] residual = new double[y.length];
        for (int i = 0; i < y.length; i++) residual[i] = y[i] / magnitude - mean / magnitude;
        double loss = dot(residual, residual);
        double goal = targetNmse * loss;
        if (loss <= goal) return models;
        var pool = directions(x);
        if (pool.isEmpty()) return models;
        // Gaussian BIC penalty for an extra coefficient and a multiplicity penalty for choosing its column.
        double minFraction = -Math.expm1(-(Math.log(y.length) + 2 * Math.log(pool.size())) / y.length);
        var support = new ArrayList<Column>();
        while (support.size() < maxTerms && loss > goal) {
            int best = next(pool, residual, loss * minFraction);
            if (best < 0) break;
            var chosen = pool.remove(best);
            support.add(chosen.column);
            var fitted = refit(support, y, magnitude);
            double[] updated = new double[y.length];
            double nextLoss = Double.POSITIVE_INFINITY;
            if (fitted != null) {
                for (int i = 0; i < y.length; i++) {
                    updated[i] = y[i] / magnitude - fitted.predict(x[i]) / magnitude;
                }
                nextLoss = dot(updated, updated);
            }
            if (!(nextLoss < loss * (1 - minFraction))) {
                support.removeLast();
                continue;
            }
            models.add(fitted);
            residual = updated;
            loss = nextLoss;
            chosen.normalize();
            for (var remaining : pool) remaining.projectOut(chosen.values);
        }
        return models;
    }

    private static ArrayList<Direction> directions(double[][] x) {
        List<Column> columns = SparseAdditiveSearch.fixedDictionary(x);
        var elementary = new ArrayList<Factor>();
        for (int i = 0; i < x[0].length; i++) {
            ElementaryFactors.addAxis(elementary, i);
            if (x[0].length <= 4) {
                for (int j = i + 1; j < x[0].length; j++) ElementaryFactors.addPair(elementary, i, j, true);
            }
        }
        var names = new HashSet<String>();
        for (var column : columns) names.add(column.expression());
        for (var factor : elementary) {
            if (names.add(factor.text())) {
                SparseAdditiveSearch.add(columns, x, factor.text(), factor.complexity(), factor.value());
            }
        }
        var result = new ArrayList<Direction>();
        for (var column : columns) {
            var direction = new Direction(column);
            if (direction.squaredNorm > 0) {
                direction.normalize();
                result.add(direction);
            }
        }
        return result;
    }

    /** Exact partial reduction for adding one independent column to the current support. */
    private static int next(List<Direction> pool, double[] residual, double minimumGain) {
        int best = -1;
        double bestGain = 0;
        for (int i = 0; i < pool.size(); i++) {
            Direction candidate = pool.get(i);
            if (candidate.squaredNorm <= RANK_TOLERANCE_SQUARED) continue;
            double projection = dot(candidate.values, residual);
            double gain = projection * projection / candidate.squaredNorm;
            if (!(gain > minimumGain)) continue;
            double tolerance = 64 * Math.ulp(Math.max(gain, bestGain));
            if (best < 0 || gain > bestGain + tolerance || Math.abs(gain - bestGain) <= tolerance
                    && candidate.column.complexity() < pool.get(best).column.complexity()) {
                best = i;
                bestGain = gain;
            }
        }
        return best;
    }

    private static EquationModel refit(List<Column> support, double[] y, double magnitude) {
        double[][] design = new double[support.size()][];
        for (int i = 0; i < design.length; i++) design[i] = support.get(i).values().clone();
        double[] slopes = CenteredLeastSquares.solve(design, y.clone());
        var terms = new ArrayList<Weighted>();
        for (int i = 0; i < slopes.length; i++) {
            if (slopes[i] == 0 || !Double.isFinite(slopes[i])) return null;
            terms.add(new Weighted(support.get(i), slopes[i]));
        }
        double intercept = SparseAdditiveSearch.intercept(terms, y, magnitude);
        return Double.isFinite(intercept) ? SparseAdditiveSearch.render(terms, intercept, FAMILY) : null;
    }

    private static final class Direction {
        private final Column column;
        private final double[] values;
        private double squaredNorm;

        Direction(Column column) {
            this.column = column;
            values = column.values().clone();
            double magnitude = Arrays.stream(values).map(Math::abs).max().orElseThrow();
            double origin = values[0] / magnitude;
            for (int i = 0; i < values.length; i++) values[i] = values[i] / magnitude - origin;
            double mean = Arrays.stream(values).average().orElseThrow();
            for (int i = 0; i < values.length; i++) values[i] -= mean;
            squaredNorm = dot(values, values);
        }

        void normalize() {
            double length = Math.sqrt(squaredNorm);
            for (int i = 0; i < values.length; i++) values[i] /= length;
            squaredNorm = 1;
        }

        void projectOut(double[] unitVector) {
            if (squaredNorm <= RANK_TOLERANCE_SQUARED) return;
            // Reorthogonalize nearly dependent features, as in the common pivoted QR fit.
            for (int pass = 0; pass < 2; pass++) {
                double projection = dot(values, unitVector);
                for (int i = 0; i < values.length; i++) values[i] -= projection * unitVector[i];
            }
            squaredNorm = dot(values, values);
        }
    }

    private static double dot(double[] first, double[] second) {
        double sum = 0;
        for (int i = 0; i < first.length; i++) sum += first[i] * second[i];
        return sum;
    }
}
