package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Bounded regression of log magnitudes, followed by a signed fit on the original response scale. */
final class PowerProductSearch {
    private static final int MAX_CONFIGURATIONS = 128;
    private static final int MAX_ABS_EXPONENT = 20;
    private static final double SIMPLE_POWER_TOLERANCE = 1e-7;

    private PowerProductSearch() {
    }

    static List<EquationModel> fit(double[][] x, double[] y) {
        List<EquationModel> models = new ArrayList<>();
        List<Column> inputs = rawColumns(x, -1);
        if (inputs.isEmpty()) {
            return List.of();
        }
        fitConfiguration(inputs, y, false, models);
        int tried = 1;
        for (int i = 0; i < x[0].length && tried + 2 <= MAX_CONFIGURATIONS; i++) {
            int index = i;
            fitExtra(inputs, new Factor("(x" + i + "+1)", 3, row -> row[index] + 1), x, y, models);
            fitExtra(inputs, new Factor("(x" + i + "-1)", 3, row -> row[index] - 1), x, y, models);
            tried += 2;
        }
        for (int i = 0; i < x[0].length; i++) {
            for (int j = i + 1; j < x[0].length && tried + 3 <= MAX_CONFIGURATIONS; j++) {
                int left = i;
                int right = j;
                String a = "x" + i;
                String b = "x" + j;
                fitExtra(inputs, new Factor("(" + a + "+" + b + ")", 3, row -> row[left] + row[right]), x, y, models);
                fitExtra(inputs, new Factor("(" + a + "-" + b + ")", 3, row -> row[left] - row[right]), x, y, models);
                fitExtra(inputs, new Factor("(" + a + "**2+" + b + "**2)", 7,
                        row -> row[left] * row[left] + row[right] * row[right]), x, y, models);
                tried += 3;
            }
        }
        return List.copyOf(models);
    }

    /** Screens elementary compositions on fitting rows, then refits the shortlisted structures. */
    static List<EquationModel> fitElementary(double[][] x, double[] y) {
        if (x[0].length > 8) return List.of();
        int size = Math.min(x.length, 96);
        double[][] screenX = new double[size][];
        double[] screenY = new double[size];
        double scale = 0;
        for (int i = 0; i < size; i++) {
            int row = i * x.length / size;
            screenX[i] = x[row];
            screenY[i] = y[row];
            scale = Math.max(scale, Math.abs(screenY[i]));
        }
        if (scale == 0) return List.of();
        var raw = rawColumns(screenX, -1);
        var screened = new ArrayList<ScreenedFactor>();
        for (Factor factor : ElementaryFactors.forFeatures(x[0].length)) {
            var candidate = new ArrayList<EquationModel>(1);
            fitExtra(raw, factor, screenX, screenY, candidate);
            if (candidate.isEmpty()) continue;
            EquationModel model = candidate.getFirst();
            double loss = 0;
            for (int i = 0; i < size; i++) {
                double residual = model.predict(screenX[i]) / scale - screenY[i] / scale;
                loss += residual * residual;
            }
            if (Double.isFinite(loss)) screened.add(new ScreenedFactor(factor, loss, model.complexity()));
        }
        screened.sort(Comparator.comparingDouble(ScreenedFactor::loss).thenComparingInt(ScreenedFactor::complexity));
        var allRows = rawColumns(x, -1);
        var result = new ArrayList<EquationModel>();
        for (int i = 0; i < Math.min(12, screened.size()); i++) {
            var fitted = new ArrayList<EquationModel>(1);
            fitExtra(allRows, screened.get(i).factor(), x, y, fitted);
            for (EquationModel model : fitted) {
                result.add(new EquationModel("elementary_power_product", model.expression(),
                        model.complexity(), model.fittedParameterCount(), model.evaluator()));
            }
        }
        return List.copyOf(result);
    }

    private record ScreenedFactor(Factor factor, double loss, int complexity) {}

    private static List<Column> rawColumns(double[][] x, int excluded) {
        List<Column> inputs = new ArrayList<>();
        for (int i = 0; i < x[0].length; i++) {
            if (i == excluded) continue;
            int index = i;
            Column col = new Column(new Factor("x" + i, 1, row -> row[index]), x);
            if (col.variesInMagnitude()) {
                inputs.add(col);
            }
        }
        return inputs;
    }

    /** Fit a product with one shifted input using all fit rows at a proposed origin. */
    static List<EquationModel> fitShifted(double[][] x, double[] y, int feature, double shift) {
        List<Column> inputs = rawColumns(x, feature);
        boolean reflected = Arrays.stream(x).allMatch(row -> row[feature] + shift <= 0);
        String value = "(x" + feature + (shift < 0 ? "-" : "+") + Math.abs(shift) + ")";
        Factor shifted = reflected
                ? new Factor("(-" + value + ")", 4, row -> -(row[feature] + shift))
                : new Factor(value, 3, row -> row[feature] + shift);
        List<EquationModel> result = new ArrayList<>(1);
        fitExtra(inputs, shifted, x, y, result);
        if (result.isEmpty()) return List.of();
        EquationModel fitted = result.getFirst();
        return List.of(new EquationModel("learned_shift_power_product", fitted.expression(),
                fitted.complexity(), fitted.fittedParameterCount() + 1, fitted.evaluator()));
    }

    record Factor(String text, int complexity, ToDoubleFunction<double[]> value) { }

    private record Column(Factor factor, double[] values, double[] logs) {
        Column(Factor factor, double[][] x) {
            this(factor, new double[x.length], new double[x.length]);
            for (int i = 0; i < x.length; i++) {
                values[i] = factor.value.applyAsDouble(x[i]);
                logs[i] = Math.log(Math.abs(values[i]));
            }
        }

        boolean variesInMagnitude() {
            double first = Double.NaN;
            for (double value : logs) {
                if (Double.isFinite(value)) {
                    if (Double.isFinite(first) && first != value) {
                        return true;
                    }
                    first = value;
                }
            }
            return false;
        }
    }

    private static void fitExtra(List<Column> inputs, Factor factor, double[][] x, double[] y,
                                 List<EquationModel> models) {
        Column extra = new Column(factor, x);
        if (extra.variesInMagnitude()) {
            inputs.add(extra);
            fitConfiguration(inputs, y, true, models);
            inputs.removeLast();
        }
    }

    private static void fitConfiguration(List<Column> columns, double[] y, boolean composed,
                                         List<EquationModel> models) {
        double[] powers = fitPowers(columns, y);
        if (powers == null || composed && powers[powers.length - 1] == 0
                || Arrays.stream(powers).allMatch(p -> p == 0)) {
            return;
        }
        double coefficient = signedCoefficient(columns, powers, y);
        if (Double.isFinite(coefficient) && coefficient != 0) {
            models.add(model(columns, powers, coefficient, composed));
        }
    }

    private static double[] fitPowers(List<Column> columns, double[] y) {
        int[] rows = new int[y.length];
        int count = 0;
        for (int i = 0; i < y.length; i++) {
            if (usableRow(columns, y, i)) {
                rows[count++] = i;
            }
        }
        if (count < Math.max(4, columns.size() + 2)) {
            return null;
        }
        double[][] design = new double[columns.size()][count];
        double[] target = new double[count];
        for (int r = 0; r < count; r++) {
            target[r] = Math.log(Math.abs(y[rows[r]]));
            for (int c = 0; c < columns.size(); c++) {
                design[c][r] = columns.get(c).logs[rows[r]];
            }
        }
        double[] powers = CenteredLeastSquares.solve(design, target);
        for (int i = 0; i < powers.length; i++) {
            powers[i] = simplePower(powers[i]);
            if (!Double.isFinite(powers[i]) || Math.abs(powers[i]) > MAX_ABS_EXPONENT) {
                return null;
            }
        }
        return powers;
    }

    private static boolean usableRow(List<Column> columns, double[] y, int row) {
        if (y[row] == 0) {
            return false;
        }
        for (Column col : columns) {
            if (!Double.isFinite(col.logs[row])) {
                return false;
            }
        }
        return true;
    }

    private static boolean writeSignedLog(List<Column> columns, double[] powers, int row,
                                          int[] signs, double[] magnitudes) {
        int sign = 1;
        double log = 0;
        for (int c = 0; c < powers.length; c++) {
            if (powers[c] == 0) {
                continue;
            }
            Column col = columns.get(c);
            double base = col.values[row];
            if (!Double.isFinite(base) || base < 0 && powers[c] != Math.rint(powers[c])
                    || base == 0 && powers[c] < 0) {
                return false;
            }
            if (base < 0 && ((int) powers[c] & 1) != 0) {
                sign = -sign;
            }
            log += powers[c] * col.logs[row];
        }
        signs[row] = sign;
        magnitudes[row] = log;
        return true;
    }

    private static double signedCoefficient(List<Column> columns, double[] powers, double[] y) {
        // Zeros excluded from the logarithmic fit still participate in the signed coefficient fit.
        double[] magnitudes = new double[y.length];
        int[] signs = new int[y.length];
        double maxLog = Double.NEGATIVE_INFINITY;
        double maxY = 0;
        for (int r = 0; r < y.length; r++) {
            if (!writeSignedLog(columns, powers, r, signs, magnitudes)) {
                return Double.NaN;
            }
            maxLog = Math.max(maxLog, magnitudes[r]);
            maxY = Math.max(maxY, Math.abs(y[r]));
        }
        if (!Double.isFinite(maxLog) || maxY == 0) {
            return Double.NaN;
        }
        double numerator = 0;
        double denominator = 0;
        for (int i = 0; i < y.length; i++) {
            double basis = signs[i] * Math.exp(magnitudes[i] - maxLog);
            numerator += basis * (y[i] / maxY);
            denominator += basis * basis;
        }
        double slope = numerator / denominator;
        return Math.copySign(Math.exp(Math.log(Math.abs(slope)) + Math.log(maxY) - maxLog), slope);
    }

    private static double simplePower(double p) {
        for (int denominator = 1; denominator <= 6; denominator++) {
            double fraction = Math.rint(p * denominator) / denominator;
            if (Math.abs(p - fraction) <= SIMPLE_POWER_TOLERANCE) {
                return fraction;
            }
        }
        return p;
    }

    private static boolean isDiscretePower(double power) {
        for (int denominator = 1; denominator <= 6; denominator++) {
            if (power == Math.rint(power * denominator) / denominator) return true;
        }
        return false;
    }

    private record PoweredFactor(Factor base, double exponent) { }

    private static EquationModel model(List<Column> columns, double[] powers, double coefficient, boolean composed) {
        List<PoweredFactor> factors = new ArrayList<>();
        StringBuilder text = new StringBuilder(Double.toString(coefficient));
        int complexity = 1;
        int parameters = 1; // Multiplicative scale.
        for (int c = 0; c < columns.size(); c++) {
            if (powers[c] == 0) {
                continue;
            }
            if (!isDiscretePower(powers[c])) parameters++;
            Factor factor = columns.get(c).factor;
            factors.add(new PoweredFactor(factor, powers[c]));
            text.append('*').append(factor.text);
            complexity += 1 + factor.complexity;
            if (powers[c] != 1) {
                text.append("**(").append(powers[c]).append(')');
                complexity += 2;
            }
        }
        String family = composed ? "composed_power_product" : "power_product";
        return new EquationModel(family, text.toString(), complexity, parameters, row -> predict(factors, coefficient, row));
    }

    private static double predict(List<PoweredFactor> factors, double coefficient, double[] row) {
        int sign = coefficient < 0 ? -1 : 1;
        double log = Math.log(Math.abs(coefficient));
        for (PoweredFactor factor : factors) {
            double base = factor.base.value.applyAsDouble(row);
            double p = factor.exponent;
            if (!Double.isFinite(base) || base == 0 && p < 0 || base < 0 && p != Math.rint(p)) {
                return Double.NaN;
            }
            if (base < 0 && ((int) p & 1) != 0) {
                sign = -sign;
            }
            log += p * Math.log(Math.abs(base));
        }
        return sign * Math.exp(log);
    }
}
