package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.PowerProductSearch.Factor;
import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Column;
import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Weighted;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.function.Supplier;

/** Forward least squares on fit rows. The returned models are in growth order, including the mean. */
final class ForwardEquationSearch {
    static final int MAX_TERMS = 10;
    static final double DEFAULT_TARGET_NMSE = 1e-12;
    private static final double RANK_TOLERANCE_SQUARED = 1e-20;
    private static final String FAMILY = "forward_additive";

    record Stage(int terms, EquationModel model) {}
    record Fit(List<EquationModel> path, List<Stage> alternatives) {}

    private ForwardEquationSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, DEFAULT_TARGET_NMSE, MAX_TERMS);
    }

    static List<EquationModel> fit(double[][] x, double[] y, double targetNmse, int maxTerms) {
        return fit(x, y, targetNmse, maxTerms, 1).path();
    }

    static Fit fit(double[][] x, double[] y, double targetNmse, int maxTerms, int beamWidth) {
        return fit(x, y, targetNmse, maxTerms, beamWidth, FAMILY, () -> dictionary(x));
    }

    /** Grows a sparse sum from the supplied columns using the same residual and rank tests. */
    static List<EquationModel> fitDictionary(double[][] x, double[] y, List<Column> columns, String family) {
        return fitDictionary(x, y, columns, family, MAX_TERMS);
    }

    static List<EquationModel> fitDictionary(double[][] x, double[] y, List<Column> columns, String family, int maxTerms) {
        var path = fit(x, y, DEFAULT_TARGET_NMSE, maxTerms, 1, family, () -> columns).path();
        return path.subList(1, path.size());
    }

    private static Fit fit(double[][] x, double[] y, double targetNmse, int maxTerms, int beamWidth,
                           String family, Supplier<List<Column>> dictionary) {
        double magnitude = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        double mean = magnitude == 0 ? 0 : magnitude * Arrays.stream(y).map(v -> v / magnitude).average().orElseThrow();
        var models = new ArrayList<EquationModel>();
        models.add(new EquationModel(family, Double.toString(mean), 1, 1, ScientificNativeProgram.literal(mean)));
        if (magnitude == 0 || maxTerms == 0 || y.length < 12 || x[0].length > 6) return new Fit(models, List.of());

        double[] residual = new double[y.length];
        for (int i = 0; i < y.length; i++) residual[i] = y[i] / magnitude - mean / magnitude;
        double loss = dot(residual, residual);
        double goal = targetNmse * loss;
        if (loss <= goal) return new Fit(models, List.of());
        var pool = directions(dictionary.get());
        if (pool.isEmpty()) return new Fit(models, List.of());
        // Gaussian BIC penalty for an extra coefficient and a multiplicity penalty for choosing its column.
        double minFraction = -Math.expm1(-(Math.log(y.length) + 2 * Math.log(pool.size())) / y.length);
        var initial = new Branch(new BitSet(), List.of(), beamWidth == 1 ? List.of() : copy(pool), residual, loss);
        var greedySets = new HashSet<BitSet>();
        var members = new BitSet();
        var support = new ArrayList<Column>();
        while (support.size() < maxTerms && loss > goal) {
            int best = next(pool, residual, loss * minFraction);
            if (best < 0) break;
            var chosen = pool.remove(best);
            support.add(chosen.column);
            var fitted = refit(support, y, magnitude, family);
            double[] updated = new double[y.length];
            double nextLoss = Double.POSITIVE_INFINITY;
            if (fitted != null) {
                nextLoss = residuals(updated, fitted, x, y, magnitude);
            }
            if (!(nextLoss < loss * (1 - minFraction))) {
                support.removeLast();
                continue;
            }
            models.add(fitted);
            if (beamWidth > 1) {
                members.set(chosen.index);
                greedySets.add((BitSet) members.clone());
            }
            residual = updated;
            loss = nextLoss;
            chosen.normalize();
            for (var remaining : pool) remaining.projectOut(chosen.values);
        }
        var alternatives = beamWidth == 1 ? List.<Stage>of()
                : alternatives(initial, greedySets, x, y, magnitude, goal, minFraction, maxTerms, beamWidth);
        return new Fit(models, alternatives);
    }

    private record Branch(BitSet members, List<Column> support, List<Direction> pool, double[] residual, double loss) {}
    private record Addition(Branch parent, Direction term, double predictedLoss, int complexity) {}

    private static List<Stage> alternatives(Branch initial, HashSet<BitSet> greedySets, double[][] x,
            double[] y, double magnitude, double goal, double minFraction, int maxTerms, int width) {
        var stages = new ArrayList<Stage>();
        List<Branch> active = List.of(initial);
        for (int depth = 1; depth <= maxTerms && !active.isEmpty(); depth++) {
            var children = new ArrayList<Branch>();
            var retained = new HashSet<BitSet>();
            for (var addition : rankedAdditions(active, minFraction)) {
                var parent = addition.parent;
                var members = (BitSet) parent.members.clone();
                members.set(addition.term.index);
                if (retained.contains(members)) continue;
                var support = new ArrayList<>(parent.support);
                support.add(addition.term.column);
                var model = refit(support, y, magnitude, "forward_beam");
                if (model == null) continue;
                double[] residual = new double[y.length];
                double loss = residuals(residual, model, x, y, magnitude);
                if (!(loss < parent.loss * (1 - minFraction))) continue;
                retained.add(members);
                if (!greedySets.contains(members)) stages.add(new Stage(depth, model));
                if (loss > goal && depth < maxTerms) {
                    children.add(new Branch(members, support, projectRemaining(addition), residual, loss));
                }
                if (retained.size() == width) break;
            }
            active = children;
        }
        return stages;
    }

    private static List<Addition> rankedAdditions(List<Branch> active, double minFraction) {
        var proposals = new ArrayList<Addition>();
        for (var parent : active) {
            int complexity = parent.support.stream().mapToInt(Column::complexity).sum();
            for (var term : parent.pool) {
                double gain = term.gain(parent.residual);
                if (gain > parent.loss * minFraction) {
                    proposals.add(new Addition(parent, term, Math.max(0, parent.loss - gain),
                            complexity + term.column.complexity()));
                }
            }
        }
        proposals.sort(Comparator.comparingDouble(Addition::predictedLoss).thenComparingInt(Addition::complexity));
        return proposals;
    }

    private static List<Direction> projectRemaining(Addition addition) {
        var pivot = new Direction(addition.term);
        pivot.normalize();
        var pool = new ArrayList<Direction>();
        for (var remaining : addition.parent.pool) {
            if (remaining == addition.term) continue;
            var projected = new Direction(remaining);
            projected.projectOut(pivot.values);
            pool.add(projected);
        }
        return pool;
    }

    private static List<Direction> copy(List<Direction> pool) {
        return pool.stream().map(Direction::new).toList();
    }

    private static double residuals(double[] residual, EquationModel model, double[][] x, double[] y, double magnitude) {
        for (int i = 0; i < y.length; i++) residual[i] = y[i] / magnitude - model.predict(x[i]) / magnitude;
        return dot(residual, residual);
    }

    private static List<Column> dictionary(double[][] x) {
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
        return columns;
    }

    private static ArrayList<Direction> directions(List<Column> columns) {
        var result = new ArrayList<Direction>();
        for (var column : columns) {
            var direction = new Direction(result.size(), column);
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
            double gain = candidate.gain(residual);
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

    static EquationModel refit(List<Column> support, double[] y, double magnitude, String family) {
        double[][] design = new double[support.size()][];
        for (int i = 0; i < design.length; i++) design[i] = support.get(i).values().clone();
        double[] slopes = CenteredLeastSquares.solve(design, y.clone());
        var terms = new ArrayList<Weighted>();
        for (int i = 0; i < slopes.length; i++) {
            if (slopes[i] == 0 || !Double.isFinite(slopes[i])) return null;
            terms.add(new Weighted(support.get(i), slopes[i]));
        }
        double intercept = SparseAdditiveSearch.intercept(terms, y, magnitude);
        return Double.isFinite(intercept) ? SparseAdditiveSearch.render(terms, intercept, family) : null;
    }

    private static final class Direction {
        private final int index;
        private final Column column;
        private final double[] values;
        private double squaredNorm;

        Direction(Direction original) {
            index = original.index;
            column = original.column;
            values = original.values.clone();
            squaredNorm = original.squaredNorm;
        }

        Direction(int index, Column column) {
            this.index = index;
            this.column = column;
            values = column.values().clone();
            double magnitude = Arrays.stream(values).map(Math::abs).max().orElseThrow();
            double origin = values[0] / magnitude;
            for (int i = 0; i < values.length; i++) values[i] = values[i] / magnitude - origin;
            double mean = Arrays.stream(values).average().orElseThrow();
            for (int i = 0; i < values.length; i++) values[i] -= mean;
            squaredNorm = dot(values, values);
        }

        double gain(double[] residual) {
            if (squaredNorm <= RANK_TOLERANCE_SQUARED) return 0;
            double projection = dot(values, residual);
            return projection * projection / squaredNorm;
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
