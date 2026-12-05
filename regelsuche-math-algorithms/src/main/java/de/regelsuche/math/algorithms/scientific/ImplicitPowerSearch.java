package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Column;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;

/** Finds same-sign branches of y² = a₀ + Σ aᵢ mᵢ with small signed integer powers of the inputs. */
final class ImplicitPowerSearch {
    private static final int[] POWERS = {-2, -1, 1, 2};
    private static final double RANK_TOLERANCE_SQUARED = 1e-10;

    private ImplicitPowerSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        if (y.length < 12 || x[0].length > 6) return List.of();
        double maximum = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        if (maximum == 0) return List.of();
        // A power of two changes the units exactly before squaring huge or very small targets.
        double smallest = Arrays.stream(y).map(Math::abs).filter(v -> v > 0).min().orElseThrow();
        double targetScale = !Double.isFinite(square(maximum)) || square(smallest) < Double.MIN_NORMAL
                ? Math.scalb(1.0, Math.getExponent(maximum)) : 1;
        int sign = 0;
        double[] squares = new double[y.length];
        for (int i = 0; i < y.length; i++) {
            if (y[i] == 0) continue;
            int branch = y[i] < 0 ? -1 : 1;
            if (sign != 0 && sign != branch) return List.of();
            sign = branch;
            squares[i] = square(y[i] / targetScale);
            if (!Double.isFinite(squares[i]) || squares[i] == 0) return List.of();
        }
        double magnitude = Arrays.stream(squares).max().orElseThrow();
        var squareColumns = squareColumns(x);
        var dictionary = new ArrayList<>(squareColumns);
        addOtherPowers(dictionary, x);
        var fitted = new ArrayList<>(ForwardEquationSearch.fitDictionary(x, squares, dictionary, "laurent", 4));
        if (!squareColumns.isEmpty()) {
            for (int[] support : bestSquareSupports(squareColumns, squares)) {
                if (support == null) continue;
                var terms = Arrays.stream(support).mapToObj(squareColumns::get).toList();
                EquationModel inner = ForwardEquationSearch.refit(terms, squares, magnitude, "laurent");
                if (inner != null) fitted.add(inner);
            }
        }
        var models = new LinkedHashMap<String, EquationModel>();
        for (EquationModel inner : fitted) {
            if (inner.complexity() == 1) continue;
            var wrapped = OutputPowerSearch.wrap(inner, sign, true);
            String expression = targetScale == 1 ? wrapped.expression() : targetScale + "*(" + wrapped.expression() + ")";
            models.putIfAbsent(expression, new EquationModel("sqrt_laurent", expression,
                    wrapped.complexity() + (targetScale == 1 ? 0 : 2), wrapped.fittedParameterCount(),
                    row -> targetScale * wrapped.predict(row)));
        }
        return List.copyOf(models.values());
    }

    private static List<Column> squareColumns(double[][] x) {
        var columns = new ArrayList<Column>();
        for (int i = 0; i < x[0].length; i++) {
            int numerator = i;
            SparseAdditiveSearch.add(columns, x, "x" + i + "**2", 3, row -> power(row[numerator], 2));
            for (int j = 0; j < x[0].length; j++) {
                if (i == j) continue;
                int denominator = j;
                SparseAdditiveSearch.add(columns, x, "(x" + i + "/x" + j + ")**2", 5,
                        row -> {
                            double ratio = row[numerator] / row[denominator];
                            return ratio == 0 && row[numerator] != 0 ? Double.NaN : power(ratio, 2);
                        });
            }
        }
        return columns;
    }

    private static void addOtherPowers(List<Column> columns, double[][] x) {
        for (int i = 0; i < x[0].length; i++) {
            int a = i;
            for (int p : POWERS) {
                if (p != 2) SparseAdditiveSearch.add(columns, x, name(i, p), cost(p), row -> power(row[a], p));
                for (int j = 0; j < i; j++) {
                    int b = j;
                    for (int q : POWERS) {
                        if (Math.abs(p) == 2 && p == -q) continue; // Already included as a squared quotient.
                        SparseAdditiveSearch.add(columns, x, name(i, p) + "*" + name(j, q), cost(p) + cost(q) + 1,
                                row -> {
                                    double left = power(row[a], p);
                                    double right = power(row[b], q);
                                    double product = left * right;
                                    return product == 0 && left != 0 && right != 0 ? Double.NaN : product;
                                });
                    }
                }
            }
        }
    }

    private static int cost(int exponent) {
        return exponent == 1 ? 1 : 3;
    }

    private static String name(int index, int exponent) {
        return exponent == 1 ? "x" + index : "x" + index + "**(" + exponent + ")";
    }

    private static double power(double value, int exponent) {
        double base = exponent < 0 ? 1 / value : value;
        double valueOnScale = Math.abs(exponent) == 2 ? square(base) : base;
        return !Double.isFinite(valueOnScale) || valueOnScale == 0 && value != 0 ? Double.NaN : valueOnScale;
    }

    private static double square(double value) {
        return value * value;
    }

    /**
     * Score all one-, two- and three-column supports among at most 36 squares/quotients, using
     * their correlation matrix. Successive partial projections compute the exact SSE improvement
     * for a full-rank support. The chosen supports are refitted with pivoted QR on the actual rows.
     */
    private static int[][] bestSquareSupports(List<Column> columns, double[] target) {
        int count = columns.size();
        double[][] unit = columns.stream().map(c -> normalized(c.values())).toArray(double[][]::new);
        double[] response = normalized(target);
        double[] correlation = new double[count];
        double[][] gram = new double[count][count];
        for (int i = 0; i < count; i++) {
            correlation[i] = dot(unit[i], response);
            for (int j = 0; j < i; j++) gram[j][i] = dot(unit[j], unit[i]);
        }
        var supports = new int[3][];
        double[] best = new double[3];
        for (int i = 0; i < count; i++) {
            double first = correlation[i];
            double gain1 = square(first);
            if (gain1 > best[0]) {
                best[0] = gain1;
                supports[0] = new int[]{i};
            }
            for (int j = i + 1; j < count; j++) {
                double norm2 = 1 - square(gram[i][j]);
                if (norm2 <= RANK_TOLERANCE_SQUARED) continue;
                double norm = Math.sqrt(norm2);
                double second = (correlation[j] - gram[i][j] * first) / norm;
                double gain2 = gain1 + square(second);
                if (gain2 > best[1]) {
                    best[1] = gain2;
                    supports[1] = new int[]{i, j};
                }
                for (int k = j + 1; k < count; k++) {
                    double onSecond = (gram[j][k] - gram[i][k] * gram[i][j]) / norm;
                    double remaining = 1 - square(gram[i][k]) - square(onSecond);
                    if (remaining <= RANK_TOLERANCE_SQUARED) continue;
                    double projection = correlation[k] - gram[i][k] * first - onSecond * second;
                    double gain3 = gain2 + square(projection) / remaining;
                    if (gain3 > best[2]) {
                        best[2] = gain3;
                        supports[2] = new int[]{i, j, k};
                    }
                }
            }
        }
        return supports;
    }

    private static double[] normalized(double[] values) {
        double magnitude = Arrays.stream(values).map(Math::abs).max().orElseThrow();
        double[] normalized = new double[values.length];
        double mean = 0;
        for (int i = 0; i < normalized.length; i++) {
            normalized[i] = values[i] / magnitude - values[0] / magnitude;
            mean += normalized[i] / normalized.length;
        }
        for (int i = 0; i < normalized.length; i++) normalized[i] -= mean;
        double norm = Math.sqrt(dot(normalized, normalized));
        if (norm != 0) for (int i = 0; i < normalized.length; i++) normalized[i] /= norm;
        return normalized;
    }

    private static double dot(double[] first, double[] second) {
        double sum = 0;
        for (int i = 0; i < first.length; i++) sum += first[i] * second[i];
        return sum;
    }
}
