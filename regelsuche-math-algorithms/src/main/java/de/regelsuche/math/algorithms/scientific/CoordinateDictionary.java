package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Bounded, data-independent grammar. Each entry is a real-valued expression on the fitting sample. */
final class CoordinateDictionary {
    record Column(ScientificFormula formula, double[] direction) {}
    private static final int MAX_COLUMNS = 768;
    private final List<Column> columns = new ArrayList<>();
    private final List<ScientificFormula> factors = new ArrayList<>();
    private final double[][] rows;

    CoordinateDictionary(double[][] rows) {
        this(rows, false);
    }

    CoordinateDictionary(double[][] rows, boolean nested) {
        this.rows = rows;
        ScientificFormula[] inputs = new ScientificFormula[rows[0].length];
        Arrays.setAll(inputs, ScientificFormula::input);
        var expressions = new ArrayList<ScientificFormula>();
        factors.add(ScientificFormula.literal(1));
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
        for (ScientificFormula expression : expressions) add(expression);
        if (nested) {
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

    List<Column> columns() { return columns; }
    List<ScientificFormula> factors() { return factors; }

    private void add(ScientificFormula expression) {
        double[] values = values(expression, rows);
        if (values != null && unitDirection(values)) columns.add(new Column(expression, values));
    }

    static double[] values(ScientificFormula expression, double[][] rows) {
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
