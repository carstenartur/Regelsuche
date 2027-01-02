package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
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
        return fit(x, y, false);
    }

    /** Competes simple rational exponents against continuous fits when observations are rounded. */
    static List<EquationModel> fitSimplePowers(double[][] x, double[] y) {
        if (x[0].length > 8) return List.of();
        var distinct = new LinkedHashMap<String, EquationModel>();
        for (var model : fit(x, y, true)) distinct.putIfAbsent(model.expression(), model);
        for (var model : fitElementary(x, y, true)) distinct.putIfAbsent(model.expression(), model);
        return List.copyOf(distinct.values());
    }

    private static List<EquationModel> fit(double[][] x, double[] y, boolean rational) {
        List<EquationModel> models = new ArrayList<>();
        List<Column> inputs = rawColumns(x, -1);
        if (inputs.isEmpty()) {
            return List.of();
        }
        fitConfiguration(inputs, y, false, models, rational);
        int tried = 1;
        for (int i = 0; i < x[0].length && tried + 2 <= MAX_CONFIGURATIONS; i++) {
            var input = ScientificNativeProgram.input(i);
            fitExtra(inputs, new Factor("(x" + i + "+1)", 3, input.add(ScientificNativeProgram.literal(1))), x, y, models, rational);
            fitExtra(inputs, new Factor("(x" + i + "-1)", 3, input.subtract(ScientificNativeProgram.literal(1))), x, y, models, rational);
            tried += 2;
        }
        for (int i = 0; i < x[0].length; i++) {
            for (int j = i + 1; j < x[0].length && tried + 3 <= MAX_CONFIGURATIONS; j++) {
                var left = ScientificNativeProgram.input(i);
                var right = ScientificNativeProgram.input(j);
                String a = "x" + i;
                String b = "x" + j;
                fitExtra(inputs, new Factor("(" + a + "+" + b + ")", 3, left.add(right)), x, y, models, rational);
                fitExtra(inputs, new Factor("(" + a + "-" + b + ")", 3, left.subtract(right)), x, y, models, rational);
                fitExtra(inputs, new Factor("(" + a + "**2+" + b + "**2)", 7,
                        left.multiply(left).add(right.multiply(right))), x, y, models, rational);
                tried += 3;
            }
        }
        return List.copyOf(models);
    }

    /** Screens elementary compositions on fitting rows, then refits the shortlisted structures. */
    static List<EquationModel> fitElementary(double[][] x, double[] y) {
        return fitElementary(x, y, false);
    }

    private static List<EquationModel> fitElementary(double[][] x, double[] y, boolean rational) {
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
            fitExtra(raw, factor, screenX, screenY, candidate, rational);
            ScreenedFactor best = null;
            for (var model : candidate) {
                double loss = 0;
                for (int i = 0; i < size; i++) {
                    double residual = model.predict(screenX[i]) / scale - screenY[i] / scale;
                    loss += residual * residual;
                }
                if (Double.isFinite(loss) && (best == null || loss < best.loss())) {
                    best = new ScreenedFactor(factor, loss, model.complexity());
                }
            }
            if (best != null) screened.add(best);
        }
        screened.sort(Comparator.comparingDouble(ScreenedFactor::loss).thenComparingInt(ScreenedFactor::complexity));
        var allRows = rawColumns(x, -1);
        var result = new ArrayList<EquationModel>();
        for (int i = 0; i < Math.min(12, screened.size()); i++) {
            var fitted = new ArrayList<EquationModel>(1);
            fitExtra(allRows, screened.get(i).factor(), x, y, fitted, rational);
            for (EquationModel model : fitted) {
                result.add(new EquationModel(rational ? "simple_elementary_power_product" : "elementary_power_product", model.expression(),
                        model.complexity(), model.fittedParameterCount(), model.evaluator()));
            }
        }
        return List.copyOf(result);
    }

    private record ScreenedFactor(Factor factor, double loss, int complexity) {}

    /** Fits exponents on input coordinates, an inner arithmetic coordinate and the proposed nonlinear
     * factor. The direct product is an executable formula, so it also participates in plan search. */
    static void fitNestedFactor(double[][] x, double[] y, ScientificFormula base, ScientificFormula factor,
                                List<EquationModel> models) {
        var columns = new ArrayList<Column>();
        var formulas = new ArrayList<ScientificFormula>();
        for (int i = 0; i < x[0].length; i++) addFormula(columns, formulas, ScientificFormula.input(i), x);
        addFormula(columns, formulas, base, x);
        if (!addFormula(columns, formulas, factor, x)) return;
        var powers = fitPowers(columns, y);
        if (powers == null || powers[powers.length - 1] == 0) return;
        double coefficient = nestedScale(columns, powers, y);
        if (!Double.isFinite(coefficient)) {
            // Measurement rounding can put an integer exponent just outside its real domain on
            // a sign-changing base. Try the existing simple-power restriction as a new hypothesis.
            powers = Arrays.stream(powers).map(p -> simplePower(p, 0.002)).toArray();
            if (powers[powers.length - 1] == 0) return;
            coefficient = nestedScale(columns, powers, y);
        }
        if (!Double.isFinite(coefficient) || coefficient == 0) return;
        var result = ScientificFormula.literal(coefficient);
        int parameters = 1;
        for (int i = 0; i < powers.length; i++) {
            if (powers[i] == 0) continue;
            var term = formulas.get(i);
            if (powers[i] != 1) term = term.pow(ScientificFormula.literal(powers[i]));
            if (!isDiscretePower(powers[i])) parameters++;
            result = result.multiply(term);
        }
        NestedArgumentSearch.add(models, result, parameters);
    }

    private static double nestedScale(List<Column> columns, double[] powers, double[] y) {
        int[] parity = new int[powers.length];
        for (int i = 0; i < parity.length; i++) {
            parity[i] = powers[i] == Math.rint(powers[i]) ? (int) Math.abs(powers[i]) & 1 : -1;
        }
        return signedCoefficient(columns, powers, parity, y);
    }

    private static boolean addFormula(List<Column> columns, List<ScientificFormula> formulas,
                                      ScientificFormula formula, double[][] x) {
        var column = new Column(new Factor(formula.expression(), 1 + formula.boundedOperationCount(), formula), x);
        if (!column.variesInMagnitude()) return false;
        columns.add(column);
        formulas.add(formula);
        return true;
    }

    private static List<Column> rawColumns(double[][] x, int excluded) {
        List<Column> inputs = new ArrayList<>();
        for (int i = 0; i < x[0].length; i++) {
            if (i == excluded) continue;
            int index = i;
            var prediction = ScientificNativeProgram.describe(row -> row[index], () -> ScientificNativeProgram.input(index));
            Column col = new Column(new Factor("x" + i, 1, prediction), x);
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
        Factor shifted = shiftFactor(feature, shift, reflected);
        double unit = SimpleConstantSearch.unit(shift);
        if (unit != shift) {
            shifted = new Factor(shifted.text(), shifted.complexity(), shifted.value(), shiftFactor(feature, unit, reflected));
        }
        List<EquationModel> result = new ArrayList<>(1);
        fitExtra(inputs, shifted, x, y, result, false);
        if (result.isEmpty()) return List.of();
        EquationModel fitted = result.getFirst();
        var free = new EquationModel("learned_shift_power_product", fitted.expression(),
                fitted.complexity(), fitted.fittedParameterCount() + 1, fitted.evaluator());
        return List.of(SimpleConstantSearch.withVariant(free, () -> {
            var fixed = SimpleConstantSearch.variant(fitted);
            if (fixed == null) return null;
            int parameters = fixed.fittedParameterCount() + (unit == shift ? 1 : 0);
            return new EquationModel(free.family(), fixed.expression(), fixed.complexity(), parameters, fixed.evaluator());
        }));
    }

    private static Factor shiftFactor(int feature, double shift, boolean reflected) {
        String value = "(x" + feature + (shift < 0 ? "-" : "+") + Math.abs(shift) + ")";
        ToDoubleFunction<double[]> fallback = reflected ? row -> -(row[feature] + shift) : row -> row[feature] + shift;
        var prediction = ScientificNativeProgram.describe(fallback, () -> {
            var program = ScientificNativeProgram.input(feature).add(ScientificNativeProgram.literal(shift));
            return reflected ? program.negate() : program;
        });
        return new Factor(reflected ? "(-" + value + ")" : value, reflected ? 4 : 3, prediction);
    }

    record Factor(String text, int complexity, ToDoubleFunction<double[]> value, Factor fixedShift) {
        Factor(String text, int complexity, ToDoubleFunction<double[]> value) { this(text, complexity, value, null); }
    }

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
                                 List<EquationModel> models, boolean rational) {
        Column extra = new Column(factor, x);
        if (extra.variesInMagnitude()) {
            inputs.add(extra);
            fitConfiguration(inputs, y, true, models, rational);
            inputs.removeLast();
        }
    }

    private static void fitConfiguration(List<Column> columns, double[] y, boolean composed,
                                         List<EquationModel> models, boolean rational) {
        double[] powers = fitPowers(columns, y);
        if (powers == null) return;
        if (!rational) {
            addCandidate(columns, y, powers, composed, false, models);
            return;
        }
        double[] previous = null;
        for (double tolerance : new double[] {0.002, 0.025}) {
            double[] rounded = Arrays.stream(powers).map(v -> simplePower(v, tolerance)).toArray();
            if (Arrays.equals(previous, rounded)) continue;
            previous = rounded;
            if (Arrays.equals(powers, rounded) && Arrays.stream(rounded).noneMatch(v -> oddDenominator(v) > 1)) continue;
            addCandidate(columns, y, rounded, composed, true, models);
        }
    }

    private static void addCandidate(List<Column> columns, double[] y, double[] powers, boolean composed,
                                     boolean rational, List<EquationModel> models) {
        if (composed && powers[powers.length - 1] == 0 || Arrays.stream(powers).allMatch(p -> p == 0)) return;
        int[] parity = new int[powers.length];
        for (int i = 0; i < powers.length; i++) {
            int denominator = rational ? oddDenominator(powers[i]) : 0;
            if (powers[i] == Math.rint(powers[i])) denominator = 1;
            parity[i] = denominator == 0 ? -1 : (int) Math.rint(powers[i] * denominator) & 1;
        }
        double coefficient = signedCoefficient(columns, powers, parity, y);
        if (Double.isFinite(coefficient) && coefficient != 0) {
            var fitted = model(columns, powers, parity, coefficient, composed, rational);
            if (!SearchGrammar.current().restricted()) {
                models.add(fitted);
            } else {
                addPortable(columns, powers, coefficient, fitted, models);
            }
        }
    }

    /**
     * Fit a separate executable proposal. Signed log products themselves are
     * guarded native predictors and cannot merely be relabelled as pure trees.
     * Only use typed factors, then validate the new arithmetic in its own right.
     */
    private static void addPortable(List<Column> columns, double[] powers, double coefficient,
                                    EquationModel fitted, List<EquationModel> models) {
        var language = SearchGrammar.current();
        ScientificFormula top = coefficient == 1 ? null : ScientificFormula.literal(coefficient);
        ScientificFormula bottom = null;
        for (int i = 0; i < powers.length; i++) {
            double power = powers[i];
            if (power == 0) continue;
            var col = columns.get(i);
            var base = ScientificNativeProgram.of(col.factor.value)
                    .flatMap(program -> program.expressionExport().orderedFormula()).orElse(null);
            if (base == null) return;
            boolean inverse = power < 0 && language.allows(FormulaOperator.DIVIDE);
            var term = magnitude(col, base, inverse ? -power : power, language);
            if (term == null) return;
            if (inverse) bottom = bottom == null ? term : bottom.multiply(term);
            else top = top == null ? term : top.multiply(term);
        }
        if (top == null) top = ScientificFormula.literal(1);
        var formula = bottom == null ? top : top.divide(bottom);
        if (language.allows(formula)) {
            models.add(new EquationModel(fitted.family(), formula.expression(), formula.boundedOperationCount() + 1,
                    fitted.fittedParameterCount(), formula));
        }
    }

    private static ScientificFormula magnitude(Column column, ScientificFormula base, double exponent,
                                                FormulaLanguage language) {
        if (exponent == 1) return base;
        if (exponent == 0.5 && language.allows(FormulaOperator.SQRT)) return base.sqrt();
        if (language.allows(FormulaOperator.POWER)) return base.pow(ScientificFormula.literal(exponent));
        if (exponent > 0 && exponent == Math.rint(exponent) && language.allows(FormulaOperator.MULTIPLY)) {
            // Exponents are bounded by MAX_ABS_EXPONENT during fitting.
            var result = base;
            for (int i = 1; i < exponent; i++) result = result.multiply(base);
            return result;
        }
        if (!language.allows(FormulaOperator.EXP) || !language.allows(FormulaOperator.LOG)
                || Arrays.stream(column.values).anyMatch(v -> !(v > 0))) return null;
        var ratio = SimpleConstantSearch.exponent(exponent);
        if (ratio == null || ratio.value() != exponent) return null;
        var log = base.log();
        if (ratio.numerator() != 1) log = ScientificFormula.literal(ratio.numerator()).multiply(log);
        if (ratio.denominator() != 1) log = log.divide(ScientificFormula.literal(ratio.denominator()));
        return log.exp();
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
            powers[i] = simplePower(powers[i], SIMPLE_POWER_TOLERANCE);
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
                                          int[] parity, int[] signs, double[] magnitudes) {
        int sign = 1;
        double log = 0;
        for (int c = 0; c < powers.length; c++) {
            if (powers[c] == 0) {
                continue;
            }
            Column col = columns.get(c);
            double base = col.values[row];
            if (!Double.isFinite(base) || base < 0 && parity[c] < 0
                    || base == 0 && powers[c] < 0) {
                return false;
            }
            if (base < 0 && parity[c] == 1) {
                sign = -sign;
            }
            log += powers[c] * col.logs[row];
        }
        signs[row] = sign;
        magnitudes[row] = log;
        return true;
    }

    private static double signedCoefficient(List<Column> columns, double[] powers, int[] parity, double[] y) {
        // Zeros excluded from the logarithmic fit still participate in the signed coefficient fit.
        double[] magnitudes = new double[y.length];
        int[] signs = new int[y.length];
        double maxLog = Double.NEGATIVE_INFINITY;
        double maxY = 0;
        for (int r = 0; r < y.length; r++) {
            if (!writeSignedLog(columns, powers, r, parity, signs, magnitudes)) {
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

    private static double simplePower(double p, double tolerance) {
        for (int denominator = 1; denominator <= 6; denominator++) {
            double fraction = Math.rint(p * denominator) / denominator;
            if (Math.abs(p - fraction) <= tolerance) {
                return fraction;
            }
        }
        return p;
    }

    /** Only odd reduced denominators have a real extension to negative inputs. */
    private static int oddDenominator(double power) {
        for (int denominator = 1; denominator <= 5; denominator += 2) {
            if (power == Math.rint(power * denominator) / denominator) return denominator;
        }
        return 0;
    }

    private static boolean isDiscretePower(double power) {
        for (int denominator = 1; denominator <= 6; denominator++) {
            if (power == Math.rint(power * denominator) / denominator) return true;
        }
        return false;
    }

    private record PoweredFactor(Factor base, double exponent, int parity) { }

    private static EquationModel model(List<Column> columns, double[] powers, int[] parity, double coefficient,
                                       boolean composed, boolean rational) {
        List<PoweredFactor> factors = new ArrayList<>();
        for (int c = 0; c < columns.size(); c++) {
            if (powers[c] != 0) factors.add(new PoweredFactor(columns.get(c).factor, powers[c], parity[c]));
        }
        var raw = product(factors, coefficient, composed, rational, false);
        // Keep only compact factors in the returned predictor, never the training columns.
        return SimpleConstantSearch.withVariant(raw, () -> bind(factors, coefficient, composed, rational));
    }

    private static EquationModel bind(List<PoweredFactor> factors, double coefficient, boolean composed, boolean rational) {
        double bound = SimpleConstantSearch.unit(coefficient);
        boolean changed = bound != coefficient;
        var fixed = new ArrayList<PoweredFactor>();
        for (PoweredFactor factor : factors) {
            SmallRatio ratio = SimpleConstantSearch.exponent(factor.exponent);
            double exponent = ratio == null ? factor.exponent : ratio.value();
            Factor base = factor.base.fixedShift == null ? factor.base : factor.base.fixedShift;
            changed |= exponent != factor.exponent || base != factor.base;
            if (exponent != 0) {
                int parity = ratio == null || exponent == factor.exponent ? factor.parity
                        : (ratio.denominator() & 1) == 1 ? ratio.numerator() & 1 : -1;
                fixed.add(new PoweredFactor(base, exponent, parity));
            }
        }
        return changed ? product(fixed, bound, composed, rational, true) : null;
    }

    private static EquationModel product(List<PoweredFactor> factors, double coefficient, boolean composed,
                                         boolean rational, boolean fixed) {
        StringBuilder text = new StringBuilder(Double.toString(coefficient));
        int complexity = 1;
        int parameters = fixed && Math.abs(coefficient) == 1 ? 0 : 1;
        for (var power : factors) {
            double exponent = power.exponent;
            if (!isDiscretePower(exponent)) parameters++;
            Factor factor = power.base;
            int denominator = (rational || fixed && power.parity >= 0) ? oddDenominator(exponent) : 0;
            if (denominator > 1) {
                if (power.parity == 1) {
                    text.append("*sign(").append(factor.text).append(')');
                    complexity += 2 + factor.complexity;
                }
                text.append("*Abs(").append(factor.text).append(")**(")
                        .append((int) Math.rint(exponent * denominator)).append('/').append(denominator).append(')');
                complexity += 5 + factor.complexity;
                continue;
            }
            text.append('*').append(factor.text);
            complexity += 1 + factor.complexity;
            if (exponent != 1) {
                SmallRatio ratio = fixed ? SimpleConstantSearch.exponent(exponent) : null;
                text.append("**(").append(ratio == null ? Double.toString(exponent) : ratio.expression()).append(')');
                complexity += 2;
            }
        }
        String family = composed ? "composed_power_product" : "power_product";
        ToDoubleFunction<double[]> prediction = row -> predict(factors, coefficient, row);
        var nativeFactors = new ArrayList<ScientificNativeProgram.PowerFactor>();
        for (var factor : factors) {
            var base = ScientificNativeProgram.of(factor.base.value);
            if (base.isEmpty()) break;
            nativeFactors.add(new ScientificNativeProgram.PowerFactor(base.orElseThrow(), factor.exponent, factor.parity));
        }
        if (nativeFactors.size() == factors.size()) {
            prediction = ScientificNativeProgram.describe(prediction, () -> ScientificNativeProgram.signedLogProduct(coefficient, nativeFactors));
        }
        return new EquationModel(rational ? "simple_" + family : family, text.toString(), complexity,
                parameters, prediction);
    }

    private static double predict(List<PoweredFactor> factors, double coefficient, double[] row) {
        int sign = coefficient < 0 ? -1 : 1;
        double log = Math.log(Math.abs(coefficient));
        for (PoweredFactor factor : factors) {
            double base = factor.base.value.applyAsDouble(row);
            double p = factor.exponent;
            if (!Double.isFinite(base) || base == 0 && p < 0 || base < 0 && factor.parity < 0) {
                return Double.NaN;
            }
            if (base < 0 && factor.parity == 1) {
                sign = -sign;
            }
            log += p * Math.log(Math.abs(base));
        }
        return sign * Math.exp(log);
    }
}
