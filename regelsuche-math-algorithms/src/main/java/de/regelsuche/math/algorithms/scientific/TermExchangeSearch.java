package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Column;
import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Weighted;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Bounded exchanges of one term in competing sparse linear supports, using fit-fold values only. */
final class TermExchangeSearch {
    private static final int MAX_COLUMNS = 128;
    private static final int MAX_TERMS = 8;
    private static final int WIDTH = 3;
    private static final int EXCHANGE_PASSES = 2;
    private static final double MIN_INDEPENDENT_NORM = 1e-10;

    private TermExchangeSearch() {}

    static List<EquationModel> fit(List<Column> columns, double[] y, double magnitude, double[] relativeWeights) {
        if (columns.size() + 1 > MAX_COLUMNS || columns.isEmpty()) return List.of();
        // An offset competes for a support slot like every other coefficient.
        var dictionary = new ArrayList<Column>();
        double[] ones = new double[y.length];
        Arrays.fill(ones, 1);
        dictionary.add(new Column("1", 1, -1, row -> 1, ones, 1));
        dictionary.addAll(columns);
        var models = new ArrayList<EquationModel>();
        new Pursuit(dictionary, y, magnitude, ones).search(models);
        new Pursuit(dictionary, y, magnitude, relativeWeights).search(models);
        return models;
    }

    private static final class Pursuit {
        final List<Column> columns;
        final double[][] design;
        final double[] response;
        final double[][] gram;
        final double[] rhs;
        final double[] weights;
        final double[] y;
        final Map<BigInteger, Fit> fits = new HashMap<>();
        final Map<BigInteger, List<BigInteger>> additions = new HashMap<>();

        Pursuit(List<Column> columns, double[] y, double magnitude, double[] weights) {
            this.columns = columns;
            this.y = y;
            this.weights = weights;
            response = new double[y.length];
            for (int i = 0; i < y.length; i++) response[i] = weights[i] * (y[i] / magnitude);
            normalize(response);
            design = new double[columns.size()][y.length];
            gram = new double[columns.size()][columns.size()];
            rhs = new double[columns.size()];
            for (int j = 0; j < columns.size(); j++) {
                double[] raw = columns.get(j).values();
                double scale = Arrays.stream(raw).map(Math::abs).max().orElseThrow();
                double[] v = design[j];
                for (int i = 0; i < y.length; i++) v[i] = (raw[i] / scale) * weights[i];
                normalize(v);
                rhs[j] = dot(response, v);
                for (int k = 0; k <= j; k++) gram[j][k] = gram[k][j] = dot(v, design[k]);
            }
        }

        void search(List<EquationModel> models) {
            List<BigInteger> beam = List.of(BigInteger.ZERO);
            for (int depth = 1; depth <= Math.min(MAX_TERMS, y.length - 2); depth++) {
                var children = new LinkedHashSet<BigInteger>();
                for (var parent : beam) children.addAll(extend(parent, WIDTH));
                beam = best(children);
                if (beam.isEmpty()) break;
                for (int pass = 0; pass < EXCHANGE_PASSES; pass++) {
                    var exchanged = new LinkedHashSet<>(beam);
                    for (var member : beam) {
                        for (int term : fit(member).indices) exchanged.addAll(extend(member.clearBit(term), 2));
                    }
                    var improved = best(exchanged);
                    if (improved.equals(beam)) break;
                    beam = improved;
                }
                for (var support : beam) addModel(fit(support).indices, models);
                if (fit(beam.getFirst()).loss < 1e-24) break;
            }
        }

        private List<BigInteger> best(LinkedHashSet<BigInteger> supports) {
            return supports.stream().filter(s -> Double.isFinite(fit(s).loss))
                    .sorted(Comparator.<BigInteger>comparingDouble(s -> fit(s).loss).thenComparing(s -> s))
                    .limit(WIDTH).toList();
        }

        private List<BigInteger> extend(BigInteger support, int limit) {
            var choices = additions.computeIfAbsent(support, this::bestAdditions);
            return choices.subList(0, Math.min(limit, choices.size()));
        }

        private List<BigInteger> bestAdditions(BigInteger support) {
            Fit parent = fit(support);
            if (!Double.isFinite(parent.loss)) return List.of();
            // The residual is formed in observation space. Directly subtracting two fitted
            // sums of squares would discard the residual of a nearly exact law.
            double[] residual = residual(parent.indices, parent.coefficients);
            var best = new ArrayList<Addition>(WIDTH);
            double[] projection = new double[parent.indices.length];
            for (int j = 0; j < design.length; j++) {
                if (support.testBit(j)) continue;
                for (int i = 0; i < projection.length; i++) projection[i] = gram[j][parent.indices[i]];
                forwardSolve(parent.lower, projection);
                double remaining = gram[j][j] - dot(projection, projection);
                if (!(remaining > MIN_INDEPENDENT_NORM)) continue;
                double correlation = dot(residual, design[j]);
                double gain = correlation * correlation / remaining;
                if (gain <= 1e-27) continue;
                int pos = 0;
                while (pos < best.size() && best.get(pos).gain >= gain) pos++;
                if (pos < WIDTH) {
                    best.add(pos, new Addition(j, gain));
                    if (best.size() > WIDTH) best.removeLast();
                }
            }
            return best.stream().map(c -> support.setBit(c.term)).toList();
        }

        private Fit fit(BigInteger support) {
            return fits.computeIfAbsent(support, this::fitSupport);
        }

        private Fit fitSupport(BigInteger support) {
            int[] members = new int[support.bitCount()];
            for (int i = 0; i < members.length; i++) {
                members[i] = support.getLowestSetBit();
                support = support.clearBit(members[i]);
            }
            double[][] lower = new double[members.length][members.length];
            double[] coefficients = new double[members.length];
            for (int i = 0; i < members.length; i++) {
                coefficients[i] = rhs[members[i]];
                for (int j = 0; j <= i; j++) {
                    double v = gram[members[i]][members[j]];
                    for (int k = 0; k < j; k++) v -= lower[i][k] * lower[j][k];
                    if (i == j && !(v > MIN_INDEPENDENT_NORM)) {
                        return new Fit(members, lower, coefficients, Double.POSITIVE_INFINITY);
                    }
                    lower[i][j] = i == j ? Math.sqrt(v) : v / lower[j][j];
                }
            }
            forwardSolve(lower, coefficients);
            for (int i = members.length - 1; i >= 0; i--) {
                for (int j = i + 1; j < members.length; j++) coefficients[i] -= lower[j][i] * coefficients[j];
                coefficients[i] /= lower[i][i];
            }
            double[] residual = residual(members, coefficients);
            return new Fit(members, lower, coefficients, dot(residual, residual));
        }

        private double[] residual(int[] indices, double[] coefficients) {
            double[] residual = response.clone();
            for (int i = 0; i < indices.length; i++) {
                double[] term = design[indices[i]];
                for (int row = 0; row < residual.length; row++) residual[row] -= coefficients[i] * term[row];
            }
            return residual;
        }

        /** Refit the chosen support by pivoted QR on the original observations and weights. */
        private void addModel(int[] indices, List<EquationModel> models) {
            double[][] selected = new double[indices.length][y.length];
            for (int j = 0; j < indices.length; j++) {
                double[] term = columns.get(indices[j]).values();
                for (int i = 0; i < y.length; i++) selected[j][i] = weights[i] * term[i];
            }
            double[] weightedY = new double[y.length];
            for (int i = 0; i < y.length; i++) weightedY[i] = weights[i] * y[i];
            double[] slopes = CenteredLeastSquares.solve(selected, weightedY, false);
            var terms = new ArrayList<Weighted>();
            double offset = 0;
            for (int i = 0; i < slopes.length; i++) {
                if (!Double.isFinite(slopes[i]) || slopes[i] == 0) return;
                if (indices[i] == 0) offset = slopes[i];
                else terms.add(new Weighted(columns.get(indices[i]), slopes[i]));
            }
            models.add(SparseAdditiveSearch.render(terms, offset, "coupled_exchange"));
        }
    }

    private record Fit(int[] indices, double[][] lower, double[] coefficients, double loss) {}
    private record Addition(int term, double gain) {}

    private static void forwardSolve(double[][] lower, double[] rhs) {
        for (int i = 0; i < rhs.length; i++) {
            for (int j = 0; j < i; j++) rhs[i] -= lower[i][j] * rhs[j];
            rhs[i] /= lower[i][i];
        }
    }

    private static double dot(double[] left, double[] right) {
        double result = 0;
        for (int i = 0; i < left.length; i++) result += left[i] * right[i];
        return result;
    }

    private static void normalize(double[] values) {
        double norm = Math.sqrt(dot(values, values));
        if (norm > 0) for (int i = 0; i < values.length; i++) values[i] /= norm;
    }
}
