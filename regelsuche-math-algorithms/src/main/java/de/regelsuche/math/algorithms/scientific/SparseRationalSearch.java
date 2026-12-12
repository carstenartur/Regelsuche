package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.function.BiConsumer;

/** Implicit polynomial regression for sparse quotients and their single-valued square roots. */
final class SparseRationalSearch {
    private static final int SCREEN_ROWS = 192;
    private static final int MAX_COLUMNS = 64;
    private static final int MAX_TERMS = 10;
    private static final int[][] DEGREES = {{1, 1}, {2, 1}, {1, 2}, {2, 2}, {3, 1}, {1, 3}, {3, 2}, {2, 3}, {3, 3}};
    private static final double[] CUTS = {1e-9, 3e-4, 0.015, 0.08};

    private SparseRationalSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, (free, linked) -> {});
    }

    static List<EquationModel> fit(double[][] x, double[] y, BiConsumer<EquationModel, EquationModel> link) {
        if (x.length < 12 || x[0].length > 12) return List.of();
        List<Term> terms = dictionary(x);
        if (terms.isEmpty()) return List.of();
        double scale = 0;
        boolean positive = true;
        boolean negative = true;
        for (double value : y) {
            scale = Math.max(scale, Math.abs(value));
            positive &= value >= 0;
            negative &= value <= 0;
        }
        if (scale == 0) return List.of();

        double[][] values = new double[terms.size()][x.length];
        for (int j = 0; j < terms.size(); j++) {
            for (int i = 0; i < x.length; i++) values[j][i] = terms.get(j).value(x[i]);
        }
        var result = new ArrayList<EquationModel>();
        double[] response = new double[y.length];
        for (int i = 0; i < y.length; i++) response[i] = y[i] / scale;
        var sink = new Candidates(x, result, link);
        search(terms, values, response, scale, 0, sink);
        if (positive || negative) {
            for (int i = 0; i < response.length; i++) response[i] *= response[i];
            search(terms, values, response, scale, positive ? 1 : -1, sink);
        }
        return result;
    }

    record Axis(int index, double origin, double scale) {
        double value(double[] x) {
            return (x[index] - origin) / scale;
        }

        ScientificNativeProgram program() {
            return ScientificNativeProgram.input(index).subtract(ScientificNativeProgram.literal(origin))
                    .divide(ScientificNativeProgram.literal(scale));
        }

        String expression() {
            String text = "x" + index;
            if (origin != 0) text = "(" + text + "-(" + origin + "))";
            return scale == 1 ? text : "(" + text + "/" + scale + ")";
        }
    }

    record Term(Axis a, Axis b, Axis c) {
        int degree() { return c != null ? 3 : b != null ? 2 : 1; }

        double value(double[] x) {
            double v = a.value(x);
            if (b != null) v *= b.value(x);
            if (c != null) v *= c.value(x);
            return v;
        }

        ScientificNativeProgram program() {
            var value = a.program();
            if (b != null) value = value.multiply(b.program());
            if (c != null) value = value.multiply(c.program());
            return value;
        }

        String expression() {
            String text = a.expression();
            if (b != null) text += "*" + b.expression();
            if (c != null) text += "*" + c.expression();
            return text;
        }
    }

    private static List<Term> dictionary(double[][] x) {
        var axes = axes(x);
        var terms = new ArrayList<Term>();
        for (Axis a : axes) terms.add(new Term(a, null, null));
        for (int i = 0; i < axes.size(); i++) {
            for (int j = i; j < axes.size(); j++) terms.add(new Term(axes.get(i), axes.get(j), null));
        }
        if (terms.size() < MAX_COLUMNS) appendCubics(axes, terms);
        return terms;
    }

    private static List<Axis> axes(double[][] x) {
        var axes = new ArrayList<Axis>();
        for (int j = 0; j < x[0].length; j++) {
            double low = x[0][j];
            double high = low;
            for (double[] row : x) {
                low = Math.min(low, row[j]);
                high = Math.max(high, row[j]);
            }
            if (low == high) continue;
            double magnitude = Math.max(Math.abs(low), Math.abs(high));
            // Center strongly translated units before forming powers. The half-sum avoids overflow.
            double origin = high - low < 0.03 * magnitude ? low * 0.5 + high * 0.5 : 0;
            magnitude = Math.max(Math.abs(low - origin), Math.abs(high - origin));
            double unit = Math.scalb(1.0, Math.getExponent(magnitude));
            axes.add(new Axis(j, origin, unit));
        }
        return axes;
    }

    private static void appendCubics(List<Axis> axes, List<Term> terms) {
        for (int i = 0; i < axes.size(); i++) {
            for (int j = i; j < axes.size(); j++) {
                for (int k = j; k < axes.size(); k++) terms.add(new Term(axes.get(i), axes.get(j), axes.get(k)));
            }
        }
    }

    private record Regression(double intercept, double[] slopes) {}

    private static void search(List<Term> terms, double[][] values, double[] y, double scale, int rootSign,
                               Candidates sink) {
        var screen = Screen.of(values, y);
        var considered = new HashSet<List<Integer>>();
        for (int[] degree : DEGREES) {
            List<Integer> columns = eligible(terms, degree);
            if (columns.size() > Math.min(MAX_COLUMNS, screen.sample.length / 3)) continue;
            Regression initial = regress(screen.columns, columns, screen.sample);
            for (List<Integer> support : supports(columns, initial.slopes, rootSign)) {
                if (considered.add(support)) {
                    Regression fit = refit(values, support, y);
                    Fitted fitted = model(terms, values, support, fit, scale, rootSign);
                    if (fitted != null) sink.add(fitted, y);
                }
            }
        }
    }

    private record Screen(double[][] columns, double[] sample) {
        static Screen of(double[][] values, double[] y) {
            int n = Math.min(y.length, SCREEN_ROWS);
            double[] sample = new double[n];
            double[][] columns = new double[values.length * 2][n];
            for (int i = 0; i < n; i++) {
                int row = (int) ((long) i * y.length / n);
                sample[i] = y[row];
                for (int j = 0; j < values.length; j++) {
                    columns[2 * j][i] = values[j][row];
                    columns[2 * j + 1][i] = denominatorColumn(values[j], row, y[row]);
                }
            }
            return new Screen(columns, sample);
        }
    }

    // Q at the first fitting point equals 1. This also permits Q(0) = 0.
    private static double denominatorColumn(double[] feature, int row, double y) {
        return -y * (feature[row] - feature[0]);
    }

    private static List<Integer> eligible(List<Term> terms, int[] degree) {
        var columns = new ArrayList<Integer>();
        for (int j = 0; j < terms.size(); j++) {
            if (terms.get(j).degree() <= degree[0]) columns.add(2 * j);
            if (terms.get(j).degree() <= degree[1]) columns.add(2 * j + 1);
        }
        return columns;
    }

    private static List<List<Integer>> supports(List<Integer> columns, double[] slopes, int rootSign) {
        double largest = Arrays.stream(slopes).map(Math::abs).max().orElse(0);
        if (!Double.isFinite(largest) || largest == 0) return List.of();
        var supports = new ArrayList<List<Integer>>();
        for (double cut : CUTS) {
            var selected = new ArrayList<Integer>();
            for (int k = 0; k < slopes.length; k++) {
                if (Math.abs(slopes[k]) > cut * largest) selected.add(columns.get(k));
            }
            if (!selected.isEmpty() && selected.size() <= MAX_TERMS
                    && (rootSign != 0 || selected.stream().anyMatch(c -> c % 2 != 0))) {
                supports.add(selected);
            }
        }
        return supports;
    }

    private static Regression refit(double[][] values, List<Integer> support, double[] y) {
        double[][] full = new double[support.size()][y.length];
        for (int k = 0; k < support.size(); k++) {
            int column = support.get(k);
            double[] feature = values[column / 2];
            for (int i = 0; i < y.length; i++) {
                full[k][i] = column % 2 == 0 ? feature[i] : denominatorColumn(feature, i, y[i]);
            }
        }
        return solve(full, y);
    }

    private static Regression regress(double[][] columns, List<Integer> selected, double[] y) {
        double[][] copy = new double[selected.size()][];
        for (int k = 0; k < selected.size(); k++) copy[k] = columns[selected.get(k)].clone();
        return solve(copy, y);
    }

    private static Regression solve(double[][] columns, double[] y) {
        double[] means = new double[columns.length];
        for (int k = 0; k < columns.length; k++) means[k] = Arrays.stream(columns[k]).average().orElseThrow();
        double intercept = Arrays.stream(y).average().orElseThrow();
        double[] slopes = CenteredLeastSquares.solve(columns, y.clone());
        double magnitude = Math.abs(intercept);
        for (int k = 0; k < columns.length; k++) {
            double contribution = means[k] * slopes[k];
            magnitude += Math.abs(contribution);
            intercept -= contribution;
        }
        if (Math.abs(intercept) <= 32 * Math.ulp(magnitude)) intercept = 0;
        return new Regression(intercept, slopes);
    }

    record Part(Term term, double coefficient) {}

    private static Fitted model(List<Term> terms, double[][] values, List<Integer> selected,
                                       Regression fit, double scale, int rootSign) {
        var numerator = new ArrayList<Part>();
        var denominator = new ArrayList<Part>();
        double q0 = 1;
        double norm = 1;
        int complexity = 2;
        for (int k = 0; k < selected.size(); k++) {
            int column = selected.get(k);
            double coefficient = fit.slopes[k];
            if (!Double.isFinite(coefficient)) return null;
            if (coefficient == 0) continue;
            var part = new Part(terms.get(column / 2), coefficient);
            if (column % 2 == 0) {
                numerator.add(part);
            } else {
                denominator.add(part);
                q0 -= coefficient * values[column / 2][0];
                norm += Math.abs(coefficient * values[column / 2][0]);
            }
            complexity += 1 + 2 * part.term.degree();
        }
        if (!Double.isFinite(fit.intercept) || !Double.isFinite(q0) || !Double.isFinite(norm)) return null;
        if (Math.abs(q0) <= 32 * Math.ulp(norm)) q0 = 0;
        if (denominator.isEmpty() && rootSign == 0) return null;
        return new Fitted(new Polynomial(fit.intercept, numerator), new Polynomial(q0, denominator),
                scale, rootSign, complexity);
    }

    record Fitted(Polynomial numerator, Polynomial denominator, double scale, int rootSign, int complexity) {}

    private record Candidates(double[][] x, List<EquationModel> models, BiConsumer<EquationModel, EquationModel> link) {
        void add(Fitted fit, double[] response) {
            EquationModel free = equation(fit.numerator, fit.denominator, fit.scale, fit.rootSign, fit.complexity);
            models.add(free);
            for (var constrained : LinkedRationalSearch.fit(fit, x, response, free)) {
                models.add(constrained);
                link.accept(free, constrained);
            }
        }
    }

    record Polynomial(double constant, List<Part> parts) {
        // Summing magnitudes bounds cancellation from rounding at predicted poles.
        double value(double[] x, boolean guardPole) {
            double sum = constant;
            double absoluteSum = Math.abs(sum);
            for (Part part : parts) {
                double value = part.coefficient * part.term.value(x);
                sum += value;
                absoluteSum += Math.abs(value);
            }
            if (guardPole && (!Double.isFinite(sum) || Math.abs(sum) <= 32 * Math.ulp(absoluteSum))) {
                return Double.NaN;
            }
            return sum;
        }

        ScientificNativeProgram program(boolean guardPole) {
            var sum = ScientificNativeProgram.literal(constant);
            var magnitude = ScientificNativeProgram.literal(Math.abs(constant));
            for (Part part : parts) {
                var term = ScientificNativeProgram.literal(part.coefficient).multiply(part.term.program());
                sum = sum.add(term);
                if (guardPole) magnitude = magnitude.add(term.abs());
            }
            return guardPole ? ScientificNativeProgram.guardedDenominator(sum, magnitude, true) : sum;
        }

        String expression() {
            var out = new StringBuilder("(").append(constant);
            for (Part p : parts) out.append("+(").append(p.coefficient).append(")*").append(p.term.expression());
            return out.append(')').toString();
        }
    }

    private static EquationModel equation(Polynomial numerator, Polynomial denominator, double scale,
                                          int rootSign, int complexity) {
        String quotient = "(" + numerator.expression() + "/" + denominator.expression() + ")";
        String expression = rootSign == 0 ? scale + "*" + quotient
                : (scale * rootSign) + "*sqrt(" + quotient + ")";
        int parameters = numerator.parts.size() + denominator.parts.size() + 1;
        var value = numerator.program(false).divide(denominator.program(true));
        var prediction = rootSign == 0 ? ScientificNativeProgram.literal(scale).multiply(value)
                : ScientificNativeProgram.literal(scale * rootSign).multiply(value.sqrt());
        return new EquationModel("sparse_rational", expression, complexity + (rootSign == 0 ? 0 : 1), parameters, prediction);
    }
}
