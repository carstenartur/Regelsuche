package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Learns an output origin before inverting a multivariable nonlinear response. */
final class TranslatedResponseSearch {
    private static final double[] GAPS = {1e-6, 1e-4, 0.001, 0.01, 0.05, 0.2, 0.5, 1, 2, 5, 20, 100};
    private static final double GOLDEN = (Math.sqrt(5) - 1) / 2;
    private static final int REFINEMENT_STEPS = 64;
    private static final double MAXIMUM_FIT_NMSE = 0.05;

    private TranslatedResponseSearch() {}

    private record Axis(ScientificFormula formula, double[] values) {}
    private record Linear(double intercept, double[] coefficients) {
        double predict(List<Axis> axes, int row) {
            double result = intercept;
            for (int j = 0; j < coefficients.length; j++) result += coefficients[j] * axes.get(j).values[row];
            return result;
        }

        ScientificFormula formula(List<Axis> axes) {
            var result = literal(intercept);
            for (int j = 0; j < coefficients.length; j++) {
                if (coefficients[j] != 0) result = result.add(literal(coefficients[j]).multiply(axes.get(j).formula));
            }
            return result;
        }
    }
    private record Trial(double coordinate, double offset, Linear inner, double loss) {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        if (Thread.currentThread().isInterrupted() || y.length < 20 || x.length != y.length
                || x[0].length < 1 || x[0].length > 8 || !Arrays.stream(y).allMatch(Double::isFinite)) return List.of();
        double magnitude = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        if (magnitude == 0) return List.of();
        double scale = Math.scalb(1.0, Math.getExponent(magnitude));
        double[] target = Arrays.stream(y).map(v -> v / scale).toArray();
        double low = Arrays.stream(target).min().orElseThrow();
        double high = Arrays.stream(target).max().orElseThrow();
        if (high - low <= 128 * Math.ulp(Math.max(Math.abs(low), Math.abs(high)))) return List.of();
        var axes = axes(x);
        if (axes.isEmpty() || y.length <= axes.size() + 3) return List.of();
        double variance = variance(target);
        var output = new ArrayList<EquationModel>();
        squareRoot(x, target, scale, axes, variance, output);
        for (int sign : new int[]{1, -1}) {
            if (Thread.currentThread().isInterrupted()) break;
            exponential(target, scale, axes, sign, low, high, variance, output);
        }
        return List.copyOf(output);
    }

    private static List<Axis> axes(double[][] x) {
        var axes = new ArrayList<Axis>();
        for (int j = 0; j < x[0].length; j++) {
            double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
            for (var row : x) {
                if (row.length != x[0].length || !Double.isFinite(row[j])) return List.of();
                low = Math.min(low, row[j]);
                high = Math.max(high, row[j]);
            }
            if (low == high) continue;
            double origin = low / 2 + high / 2;
            double radius = Math.max(Math.abs(low - origin), Math.abs(high - origin));
            if (!(radius > 0) || !Double.isFinite(radius)) continue;
            var formula = input(j).subtract(literal(origin)).divide(literal(radius));
            var values = new double[x.length];
            for (int i = 0; i < x.length; i++) values[i] = (x[i][j] - origin) / radius;
            axes.add(new Axis(formula, values));
        }
        return axes;
    }

    private static void squareRoot(double[][] x, double[] target, double scale, List<Axis> axes,
                                   double variance, List<EquationModel> output) {
        var augmented = new ArrayList<>(axes);
        augmented.add(new Axis(literal(0), target));
        var squares = Arrays.stream(target).map(v -> v * v).toArray();
        var fitted = linear(augmented, squares);
        if (fitted == null) return;
        double offset = fitted.coefficients[axes.size()] / 2;
        int sign = 0;
        for (double value : target) {
            double centered = value - offset;
            if (centered == 0) continue;
            int next = centered < 0 ? -1 : 1;
            if (sign != 0 && sign != next) return;
            sign = next;
        }
        if (sign == 0) return;
        var inner = new Linear(fitted.intercept + offset * offset,
                Arrays.copyOf(fitted.coefficients, axes.size()));
        var normalized = literal(offset).add(literal(sign).multiply(inner.formula(axes).sqrt()));
        double loss = loss(normalized, x, target);
        if (loss <= MAXIMUM_FIT_NMSE * variance) add(output, "translated_sqrt", normalized, scale, axes.size() + 2);
    }

    private static void exponential(double[] target, double scale, List<Axis> axes, int sign,
                                    double low, double high, double variance, List<EquationModel> output) {
        Trial best = null;
        int bestIndex = -1;
        for (int i = 0; i < GAPS.length; i++) {
            if (Thread.currentThread().isInterrupted()) return;
            var trial = trial(target, axes, sign, low, high, Math.log(GAPS[i]));
            if (trial != null && (best == null || trial.loss < best.loss)) { best = trial; bestIndex = i; }
        }
        if (best == null) return;
        double left = Math.log(GAPS[Math.max(0, bestIndex - 1)]);
        double right = Math.log(GAPS[Math.min(GAPS.length - 1, bestIndex + 1)]);
        Trial a = trial(target, axes, sign, low, high, right - GOLDEN * (right - left));
        Trial b = trial(target, axes, sign, low, high, left + GOLDEN * (right - left));
        for (int step = 0; step < REFINEMENT_STEPS && right > left; step++) {
            if (Thread.currentThread().isInterrupted()) return;
            if (a != null && a.loss < best.loss) best = a;
            if (b != null && b.loss < best.loss) best = b;
            if (value(a) < value(b)) {
                right = b == null ? left + GOLDEN * (right - left) : b.coordinate;
                b = a;
                a = trial(target, axes, sign, low, high, right - GOLDEN * (right - left));
            } else {
                left = a == null ? right - GOLDEN * (right - left) : a.coordinate;
                a = b;
                b = trial(target, axes, sign, low, high, left + GOLDEN * (right - left));
            }
        }
        if (best.loss <= MAXIMUM_FIT_NMSE * variance) {
            var normalized = literal(best.offset).add(literal(sign).multiply(best.inner.formula(axes).exp()));
            add(output, "translated_exp", normalized, scale, axes.size() + 2);
        }
    }

    private static double value(Trial trial) { return trial == null ? Double.POSITIVE_INFINITY : trial.loss; }

    private static Trial trial(double[] target, List<Axis> axes, int sign, double low, double high, double coordinate) {
        double offset = (sign > 0 ? low : high) - sign * Math.exp(coordinate) * (high - low);
        double[] transformed = new double[target.length];
        for (int i = 0; i < target.length; i++) {
            transformed[i] = Math.log(sign * (target[i] - offset));
            if (!Double.isFinite(transformed[i])) return null;
        }
        var inner = linear(axes, transformed);
        if (inner == null) return null;
        double loss = 0;
        for (int i = 0; i < target.length; i++) {
            double predicted = offset + sign * Math.exp(inner.predict(axes, i));
            if (!Double.isFinite(predicted)) return null;
            double residual = predicted - target[i];
            loss += residual * residual;
        }
        return Double.isFinite(loss) ? new Trial(coordinate, offset, inner, loss) : null;
    }

    private static Linear linear(List<Axis> axes, double[] target) {
        double[][] columns = axes.stream().map(a -> a.values.clone()).toArray(double[][]::new);
        double[] coefficients = CenteredLeastSquares.solve(columns, target.clone());
        if (!Arrays.stream(coefficients).allMatch(Double::isFinite)) return null;
        double intercept = 0;
        for (int i = 0; i < target.length; i++) {
            double residual = target[i];
            for (int j = 0; j < coefficients.length; j++) residual -= coefficients[j] * axes.get(j).values[i];
            intercept += residual / target.length;
        }
        return Double.isFinite(intercept) ? new Linear(intercept, coefficients) : null;
    }

    private static double loss(ScientificFormula formula, double[][] x, double[] target) {
        double sum = 0;
        for (int i = 0; i < target.length; i++) {
            double residual = formula.applyAsDouble(x[i]) - target[i];
            if (!Double.isFinite(residual)) return Double.POSITIVE_INFINITY;
            sum += residual * residual;
        }
        return sum;
    }

    private static double variance(double[] values) {
        double mean = Arrays.stream(values).average().orElseThrow();
        double sum = 0;
        for (double value : values) { double delta = value - mean; sum += delta * delta; }
        return sum;
    }

    private static void add(List<EquationModel> output, String family, ScientificFormula normalized,
                            double scale, int parameters) {
        var formula = scale == 1 ? normalized : literal(scale).multiply(normalized);
        output.add(new EquationModel(family, formula.expression(), formula.boundedOperationCount() + 1, parameters, formula));
    }
}
