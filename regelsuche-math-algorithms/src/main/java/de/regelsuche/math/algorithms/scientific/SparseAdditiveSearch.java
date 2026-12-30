package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.ToDoubleFunction;

/** Sequentially refitted sparse linear combinations of nonlinear functions of the observed coordinates. */
final class SparseAdditiveSearch {
    private static final int MAX_FEATURES = 6;
    private static final int MAX_TERMS = 10;

    private SparseAdditiveSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, (free, linked) -> {});
    }

    static List<EquationModel> fit(double[][] x, double[] y, BiConsumer<EquationModel, EquationModel> link) {
        if (x[0].length > MAX_FEATURES || y.length < 12) return List.of();
        var models = new ArrayList<EquationModel>();
        var polynomial = polynomial(x);
        if (polynomial.size() + 2 >= y.length) {
            var affine = polynomial.stream().filter(term -> term.complexity == 1).toList();
            path(affine, y, models, link);
        }
        path(polynomial, y, models, link);
        var elementary = withElementary(x, polynomial);
        path(elementary, y, models, link);
        if (x[0].length <= 4) path(withBounded(x, elementary), y, models, link);
        addHarmonics(x, y, polynomial, elementary, models, link);
        return models;
    }

    static List<Column> fixedDictionary(double[][] x) {
        var elementary = withElementary(x, polynomial(x));
        return x[0].length <= 4 ? withBounded(x, elementary) : elementary;
    }

    private static List<Column> withElementary(double[][] x, List<Column> polynomial) {
        var elementary = new ArrayList<>(polynomial);
        for (int i = 0; i < x[0].length; i++) {
            var input = ScientificFormula.input(i);
            add(elementary, x, "sin(x" + i + ")", 2, input.sin());
            add(elementary, x, "cos(x" + i + ")", 2, input.cos());
            add(elementary, x, "Abs(x" + i + ")", 2, input.abs());
            add(elementary, x, "x" + i + "*Abs(x" + i + ")", 4, input.multiply(input.abs()));
        }
        return elementary;
    }

    private static List<Column> withBounded(double[][] x, List<Column> elementary) {
        var bounded = new ArrayList<>(elementary);
        for (int i = 0; i < x[0].length; i++) {
            var input = ScientificFormula.input(i);
            var negative = ScientificFormula.literal(-1).multiply(input);
            var negativeAbs = ScientificFormula.literal(-1).multiply(input.abs());
            String v = "x" + i;
            // Preserve the original Math.pow calls and left-to-right products; these are
            // executable transports, not algebraic simplifications of the display strings.
            if (SearchGrammar.current().allows(FormulaOperator.POWER)) {
                add(bounded, x, v + "**4", 3, input.pow(ScientificFormula.literal(4)));
                add(bounded, x, v + "**5", 3, input.pow(ScientificFormula.literal(5)));
            } else if (SearchGrammar.current().allows(FormulaOperator.MULTIPLY)) {
                // Fit new columns in their executable order. Do not rewrite an already validated Math.pow.
                var square = input.multiply(input);
                var fourth = square.multiply(square);
                var fifth = fourth.multiply(input);
                add(bounded, x, fourth.expression(), 7, fourth);
                add(bounded, x, fifth.expression(), 9, fifth);
            }
            add(bounded, x, v + "*sqrt(Abs(" + v + "))", 5, input.multiply(input.abs().sqrt()));
            add(bounded, x, "exp(-" + v + ")", 3, negative.exp());
            add(bounded, x, "tanh(" + v + ")", 2, input.tanh());
            add(bounded, x, "atan(" + v + ")", 2, input.atan());
            add(bounded, x, "sign(" + v + ")", 2, input.sign());
            add(bounded, x, v + "/(1+Abs(" + v + "))", 6,
                    input.divide(ScientificFormula.literal(1).add(input.abs())));
            add(bounded, x, v + "/(1+" + v + "**2)", 7,
                    input.divide(ScientificFormula.literal(1).add(input.multiply(input))));
            add(bounded, x, "exp(-" + v + "**2)", 5, negative.multiply(input).exp());
            add(bounded, x, v + "*exp(-" + v + "**2)", 7, input.multiply(negative.multiply(input).exp()));
            add(bounded, x, v + "*exp(-Abs(" + v + "))", 6, input.multiply(negativeAbs.exp()));
            add(bounded, x, "exp(-Abs(" + v + "))", 4, negativeAbs.exp());
        }
        return bounded;
    }

    static ArrayList<Column> polynomial(double[][] x) {
        var terms = new ArrayList<Column>();
        int dimensions = x[0].length;
        for (int i = 0; i < dimensions; i++) {
            var a = ScientificFormula.input(i);
            addPowers(terms, x, i);
            for (int j = 0; j < dimensions; j++) {
                var b = ScientificFormula.input(j);
                if (i < j) add(terms, x, "x" + i + "*x" + j, 3, a.multiply(b));
                if (i != j && dimensions <= 4) {
                    add(terms, x, "x" + i + "**2*x" + j, 5, a.multiply(a).multiply(b));
                }
                for (int k = j + 1; i < j && k < dimensions && dimensions <= 4; k++) {
                    add(terms, x, "x" + i + "*x" + j + "*x" + k, 5,
                            a.multiply(b).multiply(ScientificFormula.input(k)));
                }
            }
        }
        return terms;
    }

    static void addPowers(List<Column> terms, double[][] x, int axis) {
        String variable = "x" + axis;
        var input = ScientificFormula.input(axis);
        add(terms, x, variable, 1, input);
        add(terms, x, variable + "**2", 3, input.multiply(input));
        add(terms, x, variable + "**3", 3, input.multiply(input).multiply(input));
    }

    private static void addHarmonics(double[][] x, double[] y, List<Column> polynomial,
                                     List<Column> elementary, List<EquationModel> models,
                                     BiConsumer<EquationModel, EquationModel> link) {
        if (x[0].length > 4 || y.length < 40) return;
        var extended = new ArrayList<>(elementary);
        for (int i = 0; i < x[0].length; i++) {
            int feature = i;
            double frequency = HarmonicFrequencySearch.estimate(x, y, feature);
            if (Double.isFinite(frequency)) {
                String argument = Double.toString(frequency) + "*x" + feature;
                var formula = ScientificFormula.literal(frequency).multiply(ScientificFormula.input(feature));
                add(extended, x, "sin(" + argument + ")", 4, feature, formula.sin());
                add(extended, x, "cos(" + argument + ")", 4, feature, formula.cos());
            }
        }
        if (extended.size() > elementary.size()) {
            // Also fit the learned phases with polynomial backgrounds alone. Fixed-frequency
            // functions can be nearly parallel to a nearby learned frequency on a short interval.
            var simple = new ArrayList<>(polynomial);
            simple.addAll(extended.subList(elementary.size(), extended.size()));
            path(simple, y, models, link);
            path(extended, y, models, link);
        }
    }

    record Column(String expression, int complexity, int frequencyAxis, ToDoubleFunction<double[]> evaluate,
                          double[] values, double scale) {}

    static void add(List<Column> terms, double[][] x, String expression, int complexity,
                    ToDoubleFunction<double[]> evaluate) {
        addColumn(terms, x, expression, complexity, evaluate);
    }

    /** Returns the accepted fit-fold column for reuse by restricted dictionaries. */
    static Column addColumn(List<Column> terms, double[][] x, String expression, int complexity,
                            ToDoubleFunction<double[]> evaluate) {
        return add(terms, x, expression, complexity, -1, evaluate);
    }

    private static Column add(List<Column> terms, double[][] x, String expression, int complexity,
                            int frequencyAxis, ToDoubleFunction<double[]> evaluate) {
        Column column = column(x, expression, complexity, frequencyAxis, evaluate);
        if (column != null) terms.add(column);
        return column;
    }

    static Column column(double[][] x, String expression, int complexity, ToDoubleFunction<double[]> evaluate) {
        return column(x, expression, complexity, -1, evaluate);
    }

    private static Column column(double[][] x, String expression, int complexity, int frequencyAxis,
                                 ToDoubleFunction<double[]> evaluate) {
        if (evaluate instanceof ScientificFormula f && !SearchGrammar.current().allows(f)) return null;
        double[] values = new double[x.length];
        double magnitude = 0;
        for (int i = 0; i < values.length; i++) {
            values[i] = evaluate.applyAsDouble(x[i]);
            if (!Double.isFinite(values[i])) return null;
            magnitude = Math.max(magnitude, Math.abs(values[i]));
        }
        if (magnitude == 0) return null;
        double mean = 0;
        for (double v : values) mean += v / magnitude / values.length;
        double variation = 0;
        for (double v : values) {
            double deviation = v / magnitude - mean;
            variation += deviation * deviation;
        }
        double scale = magnitude * Math.sqrt(variation / values.length);
        if (scale > magnitude * 1e-14 && Double.isFinite(scale)) {
            return new Column(expression, complexity, frequencyAxis, evaluate, values, scale);
        }
        return null;
    }

    record Weighted(Column column, double slope) {
        double contribution() { return Math.abs(slope) * column.scale; }
    }

    private static void path(List<Column> dictionary, double[] y, List<EquationModel> models,
                             BiConsumer<EquationModel, EquationModel> link) {
        if (dictionary.isEmpty() || dictionary.size() + 2 >= y.length) return;
        var active = new ArrayList<>(dictionary);
        while (!active.isEmpty()) {
            double[][] design = new double[active.size()][];
            for (int i = 0; i < design.length; i++) design[i] = active.get(i).values.clone();
            double[] slopes = CenteredLeastSquares.solve(design, y.clone());
            var fitted = new ArrayList<Weighted>(slopes.length);
            for (int i = 0; i < slopes.length; i++) {
                if (!Double.isFinite(slopes[i])) return;
                if (slopes[i] != 0) fitted.add(new Weighted(active.get(i), slopes[i]));
            }
            if (fitted.isEmpty()) return;
            if (fitted.size() <= MAX_TERMS) model(fitted, y, models, link);
            fitted.sort(Comparator.comparingDouble(Weighted::contribution).reversed());
            int keep = fitted.size() > MAX_TERMS ? Math.max(MAX_TERMS, fitted.size() * 2 / 3) : fitted.size() - 1;
            active.clear();
            for (int i = 0; i < keep; i++) active.add(fitted.get(i).column);
        }
    }

    private record Summand(double coefficient, ToDoubleFunction<double[]> factor) {}

    private static void model(List<Weighted> terms, double[] y, List<EquationModel> models,
                             BiConsumer<EquationModel, EquationModel> link) {
        double magnitude = 0;
        for (double value : y) magnitude = Math.max(magnitude, Math.abs(value));
        double offset = intercept(terms, y, magnitude);
        if (!Double.isFinite(offset)) return;
        var free = render(terms, offset, "sparse_additive");
        models.add(free);
        for (EquationModel restricted : LinkedAdditiveSearch.fit(terms, offset, y, magnitude)) {
            models.add(restricted);
            link.accept(free, restricted);
        }
    }

    static double intercept(List<Weighted> terms, double[] y, double magnitude) {
        // Mean residual, avoiding overflow of a raw sum of target values.
        double intercept = 0;
        for (int r = 0; r < y.length; r++) {
            double residual = y[r];
            for (Weighted term : terms) residual -= term.slope * term.column.values[r];
            intercept += residual / y.length;
        }
        return Math.abs(intercept) <= magnitude * 1e-13 ? 0 : intercept;
    }

    static EquationModel render(List<Weighted> terms, double intercept, String family) {
        var expression = new StringBuilder();
        int complexity = 0;
        if (intercept != 0) {
            expression.append(intercept);
            complexity = 1;
        }
        var retained = new ArrayList<Summand>(terms.size());
        var learnedFrequencies = new HashSet<Integer>();
        for (Weighted term : terms) {
            retained.add(new Summand(term.slope, term.column.evaluate));
            if (!expression.isEmpty()) {
                expression.append('+');
                complexity++;
            }
            String factor = term.column.expression;
            expression.append('(').append(term.slope).append(")*").append(factor);
            complexity += term.column.complexity + 2;
            if (term.column.frequencyAxis >= 0) learnedFrequencies.add(term.column.frequencyAxis);
        }
        int parameters = retained.size() + (intercept == 0 ? 0 : 1) + learnedFrequencies.size();
        if (terms.stream().allMatch(term -> term.column.evaluate instanceof ScientificFormula)) {
            var formula = ScientificFormula.literal(intercept);
            for (Weighted term : terms) {
                formula = formula.add(ScientificFormula.literal(term.slope)
                        .multiply((ScientificFormula) term.column.evaluate));
            }
            return new EquationModel(family, expression.toString(), complexity, parameters, formula);
        }
        double offset = intercept;
        ToDoubleFunction<double[]> prediction = row -> {
            double result = offset;
            for (Summand term : retained) result += term.coefficient * term.factor.applyAsDouble(row);
            return result;
        };
        var nativeTerms = terms.stream().map(term -> ScientificNativeProgram.of(term.column.evaluate)).toList();
        if (nativeTerms.stream().allMatch(java.util.Optional::isPresent)) {
            prediction = new NativePredictor(prediction, () -> {
                var program = ScientificNativeProgram.literal(offset);
                for (int i = 0; i < terms.size(); i++) {
                    program = program.add(ScientificNativeProgram.literal(terms.get(i).slope)
                            .multiply(nativeTerms.get(i).orElseThrow()));
                }
                return program;
            });
        }
        return new EquationModel(family, expression.toString(), complexity, parameters, prediction);
    }

    static final class NativePredictor extends NativeSourcePredictor {
        private final ToDoubleFunction<double[]> prediction;

        private NativePredictor(ToDoubleFunction<double[]> prediction, java.util.function.Supplier<ScientificNativeProgram> factory) {
            super(factory);
            this.prediction = prediction;
        }

        @Override public double applyAsDouble(double[] row) { return prediction.applyAsDouble(row); }
    }
}
