package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

/** Bounded, data-independent grammar. Each entry is a real-valued expression on the fitting sample. */
final class CoordinateDictionary {
    enum Mode { GREEDY, JOINT, EXPANDED }
    private static final List<UnaryOperator<ScientificFormula>> TRANSFORMS = List.of(
            x -> ScientificFormula.literal(1).divide(x), x -> x.multiply(x), ScientificFormula::sqrt,
            ScientificFormula::log, ScientificFormula::sin, ScientificFormula::cos,
            ScientificFormula::exp, ScientificFormula::tanh, ScientificFormula::abs);

    record Column(ScientificFormula formula, double[] direction) {}
    static final ScientificFormula UNIT_FACTOR = ScientificFormula.literal(1);
    private static final int MAX_COLUMNS = 768;
    private final List<Column> columns = new ArrayList<>();
    private final List<ScientificFormula> factors = new ArrayList<>();
    private final double[][] rows;

    CoordinateDictionary(double[][] rows, Mode mode) {
        this.rows = rows;
        ScientificFormula[] inputs = new ScientificFormula[rows[0].length];
        Arrays.setAll(inputs, ScientificFormula::input);
        if (mode == Mode.EXPANDED) {
            expand(inputs);
            return;
        }
        var expressions = new ArrayList<ScientificFormula>();
        factors.add(UNIT_FACTOR);
        for (ScientificFormula input : inputs) {
            expressions.add(input);
            factors.add(input);
            factors.add(ScientificFormula.literal(1).divide(input));
        }
        for (int i = 0; i < inputs.length; i++) {
            for (int j = 0; j < i; j++) {
                var a = inputs[j];
                var b = inputs[i];
                var product = a.multiply(b);
                var ratio = a.divide(b);
                var inverse = b.divide(a);
                expressions.addAll(List.of(a.add(b), a.subtract(b), product, ratio, inverse));
                factors.addAll(List.of(product, ratio, inverse));
            }
        }
        if (SearchGrammar.current().restricted()) {
            expressions.removeIf(f -> !SearchGrammar.current().allows(f));
            factors.removeIf(f -> !SearchGrammar.current().allows(f));
        }
        for (ScientificFormula expression : expressions) add(expression);
        if (mode == Mode.JOINT) {
            // Reuse the same inner coordinate in multiple positions, independently of its marginal score.
            for (ScientificFormula z : expressions.subList(0, Math.min(24, expressions.size()))) {
                var square = z.multiply(z);
                add(z.multiply(z.sin()));
                add(square.sin());
                add(ScientificFormula.literal(1).add(square).log());
                add(ScientificFormula.literal(1).divide(ScientificFormula.literal(1).add(square)));
            }
        }
        for (var op : List.of(ScientificFormula.Op.POWER, ScientificFormula.Op.SQRT, ScientificFormula.Op.COS,
                ScientificFormula.Op.SIN, ScientificFormula.Op.LOG, ScientificFormula.Op.EXP)) {
            for (ScientificFormula expression : expressions) {
                if (columns.size() == MAX_COLUMNS) return;
                add(op == ScientificFormula.Op.POWER ? expression.multiply(expression) : expression.unary(op));
            }
        }
    }

    /** Breadth first, across all axes before increasing expression depth. */
    private void expand(ScientificFormula[] inputs) {
        factors.add(UNIT_FACTOR);
        for (var input : inputs) addFactor(input);
        var unary = new ArrayList<ScientificFormula>();
        var levels = new ArrayList<List<ScientificFormula>>();
        for (var transform : TRANSFORMS) {
            var level = new ArrayList<ScientificFormula>();
            for (var input : inputs) {
                var term = transform.apply(input);
                if (addFactor(term)) level.add(term);
            }
            levels.add(level);
            unary.addAll(level);
        }
        var arithmetic = new ArrayList<ScientificFormula>();
        for (int i = 0; i < inputs.length; i++) {
            for (int j = 0; j < i; j++) {
                var a = inputs[j];
                var b = inputs[i];
                for (var term : List.of(a.add(b), a.subtract(b), a.multiply(b), a.divide(b), b.divide(a))) {
                    if (addFactor(term)) arithmetic.add(term);
                }
            }
        }
        // Interleave the three production rules so that no one rule consumes the entire dictionary.
        for (int i = 0; i < TRANSFORMS.size(); i++) {
            var transform = TRANSFORMS.get(i);
            for (var term : unary) addDistinct(transform.apply(term));
            for (var term : levels.get(i)) {
                for (var other : inputs) {
                    addDistinct(term.multiply(other));
                    addDistinct(term.divide(other));
                    addDistinct(other.divide(term));
                }
            }
            for (var term : arithmetic) addDistinct(transform.apply(term));
            if (columns.size() == MAX_COLUMNS) return;
        }
    }

    private boolean addFactor(ScientificFormula term) {
        if (!addDistinct(term)) return false;
        factors.add(term);
        return true;
    }

    private boolean addDistinct(ScientificFormula term) {
        if (columns.size() >= MAX_COLUMNS) return false;
        double[] direction = values(term, rows);
        if (direction == null || !unitDirection(direction)) return false;
        for (var column : columns) {
            if (Arrays.equals(column.direction(), direction)) return false;
        }
        columns.add(new Column(term, direction));
        return true;
    }

    List<Column> columns() { return columns; }
    List<ScientificFormula> factors() { return factors; }

    private void add(ScientificFormula expression) {
        double[] values = values(expression, rows);
        if (values != null && unitDirection(values)) columns.add(new Column(expression, values));
    }

    static double[] values(ScientificFormula expression, double[][] rows) {
        if (!SearchGrammar.current().allows(expression)) return null;
        double[] values = new double[rows.length];
        for (int i = 0; i < values.length; i++) {
            values[i] = expression.applyAsDouble(rows[i]);
            if (!Double.isFinite(values[i])) return null;
        }
        return values;
    }

    /** Scale before centering to avoid overflow; exactly constant directions cannot enter the fit. */
    static boolean unitDirection(double[] values) {
        double scale = 0;
        for (double value : values) scale = Math.max(scale, Math.abs(value));
        if (!(scale > 0)) return false;
        double origin = values[0] / scale;
        double mean = 0;
        for (int i = 0; i < values.length; i++) {
            values[i] = values[i] / scale - origin;
            mean += values[i];
        }
        mean /= values.length;
        for (int i = 0; i < values.length; i++) values[i] -= mean;
        double norm = Math.sqrt(dot(values, values));
        if (!(norm > 0)) return false;
        for (int i = 0; i < values.length; i++) values[i] /= norm;
        return true;
    }

    static double dot(double[] a, double[] b) {
        double result = 0;
        for (int i = 0; i < a.length; i++) result += a[i] * b[i];
        return result;
    }
}
