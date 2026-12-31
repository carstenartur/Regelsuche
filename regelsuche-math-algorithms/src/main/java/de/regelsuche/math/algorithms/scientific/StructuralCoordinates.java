package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;

import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Greedy reductions of the fitting matrix. Two columns are replaced by one
 * coordinate. The next level fits the derivatives again on that smaller space.
 * CODEC follows Kahlmeyer et al., Dimension Reduction for Symbolic Regression,
 * section 3 (arXiv:2506.19537). Local derivative tests are additional soft
 * preferences. Neither statistic proves a substitution valid on new data.
 */
final class StructuralCoordinates {
    private static final Op[] PAIRS = {ADD, MULTIPLY, SUBTRACT, DIVIDE};
    private static final int MAX_ROWS = 48;
    private static final int MAX_AXES = 6;
    private static final int LIMIT = 8;

    private StructuralCoordinates() {}

    private record Axis(ScientificFormula formula, double[] raw, double[] scaled, double scale) {
        static Axis of(ScientificFormula formula, double[] raw) {
            double mean = 0;
            boolean varies = false;
            for (double v : raw) {
                if (!Double.isFinite(v)) return null;
                varies |= v != raw[0];
                mean += v / raw.length;
            }
            if (!varies) return null;
            double norm = 0;
            for (double v : raw) norm = Math.hypot(norm, v - mean);
            double scale = norm / Math.sqrt(raw.length);
            if (!(scale > 0) || !Double.isFinite(scale)) return null;
            double[] scaled = new double[raw.length];
            for (int i = 0; i < raw.length; i++) scaled[i] = (raw[i] - mean) / scale;
            return new Axis(formula, raw, scaled, scale);
        }
    }

    private record Candidate(int a, int b, Axis axis, double score) {}

    /** Upper ranks count y <= y_i. Lower ranks count y >= y_i, including ties. */
    private record Ranks(int[] upper, double correction, double denominator) {
        static Ranks of(double[] y) {
            int[] upper = new int[y.length];
            double correction = 0, denominator = 0;
            for (int i = 0; i < y.length; i++) {
                int lower = 0;
                for (double value : y) {
                    if (value <= y[i]) upper[i]++;
                    if (value >= y[i]) lower++;
                }
                correction += lower * lower;
                denominator += lower * (y.length - lower);
            }
            return new Ranks(upper, correction, denominator);
        }

        double codec(double[][] remainder, double[] axis) {
            double numerator = -correction;
            for (int i = 0; i < axis.length; i++) {
                double best = Double.POSITIVE_INFINITY;
                int neighbour = -1;
                for (int j = 0; j < axis.length; j++) {
                    if (i == j) continue;
                    double diff = axis[i] - axis[j];
                    double squared = remainder[i][j] + diff * diff;
                    if (squared < best) {
                        best = squared;
                        neighbour = j;
                    }
                }
                numerator += axis.length * Math.min(upper[i], upper[neighbour]);
            }
            return numerator / denominator;
        }
    }

    static List<ScientificFormula> propose(double[][] x, double[] y, FormulaLanguage language,
                                            EquationSearchDeadline deadline) {
        int n = Math.min(MAX_ROWS, x.length);
        if (n < 5 || x[0].length < 2 || x[0].length > MAX_AXES || deadline.stopRequested()) return List.of();
        double[] target = new double[n];
        double magnitude = 0;
        for (int i = 0; i < n; i++) {
            target[i] = y[(int) ((long) i * (x.length - 1) / (n - 1))];
            magnitude = Math.max(magnitude, Math.abs(target[i]));
        }
        Ranks ranks = Ranks.of(target);
        if (ranks.denominator == 0 || !Double.isFinite(magnitude)) return List.of();
        // Preserve the zero for the multiplicative derivative identity.
        for (int i = 0; i < n; i++) target[i] /= magnitude;
        var axes = new ArrayList<Axis>();
        for (int k = 0; k < x[0].length; k++) {
            double[] values = new double[n];
            for (int i = 0; i < n; i++) values[i] = x[(int) ((long) i * (x.length - 1) / (n - 1))][k];
            Axis axis = Axis.of(ScientificFormula.input(k), values);
            if (axis != null) axes.add(axis);
        }
        var result = new ArrayList<ScientificFormula>();
        var alternatives = new ArrayList<Candidate>();
        while (axes.size() >= 2 && !deadline.stopRequested()) {
            List<Candidate> level = rank(axes, ranks, target, language, deadline);
            if (level.isEmpty() || deadline.stopRequested()) break;
            level.sort(Comparator.comparingDouble(Candidate::score).reversed());
            Candidate best = level.getFirst();
            result.add(best.axis.formula);
            alternatives.addAll(level.subList(1, Math.min(LIMIT, level.size())));
            axes.set(best.a, best.axis);
            axes.remove(best.b);
        }
        alternatives.sort(Comparator.comparingDouble(Candidate::score).reversed());
        for (Candidate alternative : alternatives) {
            if (result.size() == LIMIT) break;
            result.add(alternative.axis.formula);
        }
        return List.copyOf(result);
    }

    private static List<Candidate> rank(List<Axis> axes, Ranks ranks, double[] target,
                                         FormulaLanguage language, EquationSearchDeadline deadline) {
        int n = target.length;
        var derivatives = new ArrayList<LocalFit>();
        int anchors = Math.min(7, n);
        for (int i = 0; i < anchors; i++) {
            if (deadline.stopRequested()) return List.of();
            derivatives.add(localFit(axes, target, i * (n - 1) / (anchors - 1)));
        }
        var choices = new ArrayList<Candidate>();
        double[][] rest = new double[n][n];
        for (int a = 0; a < axes.size(); a++) {
            for (int b = a + 1; b < axes.size(); b++) {
                if (deadline.stopRequested()) return List.of();
                remainingDistances(axes, a, b, rest);
                rankPair(axes, a, b, language, ranks, rest, derivatives, choices);
            }
        }
        return choices;
    }

    private static void rankPair(List<Axis> axes, int a, int b, FormulaLanguage language, Ranks ranks,
                                 double[][] rest, List<LocalFit> derivatives, List<Candidate> choices) {
        for (Op op : PAIRS) {
            if (!language.allows(FormulaOperator.valueOf(op.name()))) continue;
            for (int order = 0; order < (op == SUBTRACT || op == DIVIDE ? 2 : 1); order++) {
                int l = order == 0 ? a : b, r = order == 0 ? b : a;
                Axis left = axes.get(l), right = axes.get(r);
                double[] values = new double[rest.length];
                for (int i = 0; i < rest.length; i++) values[i] = op.evaluate(left.raw[i], right.raw[i]);
                Axis combined = Axis.of(left.formula.binary(op, right.formula), values);
                if (combined == null) continue;
                double prior = 0;
                for (LocalFit fit : derivatives) prior += fit.support(op, l, r, left, right);
                double score = ranks.codec(rest, combined.scaled) + 0.6 * prior / derivatives.size();
                choices.add(new Candidate(a, b, combined, score));
            }
        }
    }

    // Distances on untouched axes are common to all substitutions of this pair.
    private static void remainingDistances(List<Axis> axes, int a, int b, double[][] rest) {
        for (int i = 0; i < rest.length; i++) {
            for (int j = 0; j < i; j++) {
                double squared = 0;
                for (int k = 0; k < axes.size(); k++) {
                    if (k == a || k == b) continue;
                    double[] x = axes.get(k).scaled;
                    double diff = x[i] - x[j];
                    squared += diff * diff;
                }
                rest[i][j] = rest[j][i] = squared;
            }
        }
    }

    private record LocalFit(int anchor, double[] gradient, double[][] mixed, double value) {
        double support(Op op, int a, int b, Axis left, Axis right) {
            // If F = h(g(a,b), rest), its partial gradient is parallel to that of g.
            // For a/b use (b,-a), avoiding 1/b^2 near a pole.
            boolean additive = op == ADD || op == SUBTRACT;
            double u = left.scale * (additive ? 1 : right.raw[anchor]);
            double v = right.scale * (additive ? 1 : left.raw[anchor]);
            if (op == SUBTRACT || op == DIVIDE) v = -v;
            double scale = Math.hypot(u, v);
            double x = gradient[a], y = gradient[b], energy = x * x + y * y;
            if (!(scale > 0) || !Double.isFinite(scale) || energy < 1e-14) return 0;
            double dot = (u / scale * x + v / scale * y) / Math.sqrt(energy);
            // Additive separability implies F_ab = 0. Multiplicative
            // separability implies F F_ab - F_a F_b = 0, even across sign changes.
            double defect = additive ? mixed[a][b] : value * mixed[a][b] - x * y;
            double typical = additive ? Math.sqrt(energy) : energy;
            return dot * dot * (0.8 + 0.2 * typical / (typical + Math.abs(defect)));
        }
    }

    /** Gaussian-weighted quadratic in standardized coordinates around a fitting point.
     * A ridge keeps the normal system positive definite on short or collinear samples. */
    private static LocalFit localFit(List<Axis> axes, double[] y, int anchor) {
        int d = axes.size(), terms = 1 + d + d * (d + 1) / 2;
        double[][] matrix = new double[terms][terms + 1];
        double[] row = new double[terms];
        row[0] = 1;
        for (int t = 0; t < y.length; t++) {
            double distance = 0;
            for (int i = 0; i < d; i++) {
                double[] axis = axes.get(i).scaled;
                double diff = axis[t] - axis[anchor];
                row[i + 1] = diff;
                distance += diff * diff;
            }
            int next = d + 1;
            for (int i = 1; i <= d; i++)
                for (int j = i; j <= d; j++) row[next++] = row[i] * row[j];
            double weight = Math.exp(-distance / d);
            for (int i = 0; i < terms; i++) {
                double factor = weight * row[i];
                for (int j = 0; j < terms; j++) matrix[i][j] += factor * row[j];
                matrix[i][terms] += factor * y[t];
            }
        }
        for (int i = 0; i < terms; i++) {
            matrix[i][i] += 1e-5;
            for (int j = i + 1; j < terms; j++) {
                double factor = matrix[j][i] / matrix[i][i];
                for (int k = i + 1; k <= terms; k++) matrix[j][k] -= factor * matrix[i][k];
            }
        }
        for (int i = terms - 1; i >= 0; i--) {
            double sum = matrix[i][terms];
            for (int j = i + 1; j < terms; j++) sum -= matrix[i][j] * row[j];
            row[i] = sum / matrix[i][i];
        }
        double[] gradient = new double[d];
        System.arraycopy(row, 1, gradient, 0, d);
        double[][] mixed = new double[d][d];
        int next = d + 1;
        for (int i = 0; i < d; i++)
            for (int j = i; j < d; j++) mixed[i][j] = mixed[j][i] = row[next++];
        return new LocalFit(anchor, gradient, mixed, row[0]);
    }
}
