package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Low-dimensional ridge competitors with fixed penalties and an unpenalized intercept. */
public final class RegularizedResponseSurfaces {
    private RegularizedResponseSurfaces() { }

    private record Column(ScientificFormula formula, double[] values) { }

    /**
     * Fit only on the supplied training fold. Both the inputs and the resulting design
     * columns use population standard deviations. The objective is the residual sum of
     * squares plus squared slopes weighted by one for linear terms and the design width
     * for second-order terms. Skip constant columns and families adding no new terms.
     * More than eight inputs exceed the portable formula format and yield no models.
     */
    public static Map<String, EquationModel> fit(double[][] x, double[] y) {
        if (x == null || y == null || x.length != y.length || x.length == 0 || x[0] == null || x[0].length == 0) {
            throw new IllegalArgumentException("Expected training rows with inputs and targets");
        }
        int width = x[0].length;
        if (width > 8) return Map.of();
        for (int i = 0; i < y.length; i++) {
            if (x[i] == null || x[i].length != width || !Double.isFinite(y[i])
                    || !Arrays.stream(x[i]).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("Invalid training row " + i);
            }
        }

        var inputs = new ArrayList<Column>();
        for (int j = 0; j < width; j++) addColumn(inputs, ScientificFormula.input(j), x);
        if (inputs.isEmpty()) return Map.of();

        var models = new LinkedHashMap<String, EquationModel>();
        var design = new ArrayList<Column>();
        for (var input : inputs) addColumn(design, input.formula(), x);
        int linear = design.size();
        fitModel(models, "ridge", x, y, design, linear);
        for (int i = 0; i < inputs.size(); i++) {
            for (int j = i + 1; j < inputs.size(); j++) {
                addColumn(design, inputs.get(i).formula().multiply(inputs.get(j).formula()), x);
            }
        }
        if (design.size() > linear) fitModel(models, "interaction", x, y, design, linear);
        int previous = design.size();
        for (var input : inputs) addColumn(design, input.formula().multiply(input.formula()), x);
        if (design.size() > previous) fitModel(models, "quadratic", x, y, design, linear);
        return Collections.unmodifiableMap(models);
    }

    // Exact binary rescaling leaves ample headroom for sums, centering and squared deviations.
    private static double divisor(double[] values) {
        double largest = 0;
        for (double value : values) largest = Math.max(largest, Math.abs(value));
        int exponent = Math.getExponent(largest);
        return largest > 0 && Math.abs(exponent) > 400 ? Math.scalb(1.0, exponent) : 1;
    }

    private static void addColumn(List<Column> columns, ScientificFormula term, double[][] x) {
        double[] values = Arrays.stream(x).mapToDouble(term).toArray();
        double scale = divisor(values);
        if (scale != 1) {
            term = term.divide(literal(scale));
            for (int i = 0; i < values.length; i++) values[i] /= scale;
        }
        var stats = Arrays.stream(values).summaryStatistics();
        if (stats.getMin() == stats.getMax()) return;
        // For an evenly split binary axis the exact standardized values are -1 and +1.
        // Rounding its midpoint (e.g. 0.1 and 0.2) could make its square appear variable.
        if (stats.getMin() != -stats.getMax() && balancedBinary(values, stats.getMin(), stats.getMax())) {
            double halfRange = (stats.getMax() - stats.getMin()) / 2;
            term = term.subtract(literal(stats.getMin())).divide(literal(halfRange)).subtract(literal(1));
            for (int i = 0; i < values.length; i++) values[i] = values[i] == stats.getMin() ? -1 : 1;
            columns.add(new Column(term, values));
            return;
        }
        double mean = stats.getAverage();
        double squares = 0;
        for (int i = 0; i < values.length; i++) {
            values[i] -= mean;
            squares += values[i] * values[i];
        }
        double sd = Math.sqrt(squares / values.length);
        if (!(sd > 0) || !Double.isFinite(sd)) return;
        for (int i = 0; i < values.length; i++) values[i] /= sd;
        if (mean != 0) term = term.subtract(literal(mean));
        if (sd != 1) term = term.divide(literal(sd));
        columns.add(new Column(term, values));
    }

    private static boolean balancedBinary(double[] values, double low, double high) {
        int count = 0;
        for (double value : values) {
            if (value == low) count++;
            else if (value != high) return false;
        }
        return count == values.length - count;
    }

    private static void fitModel(Map<String, EquationModel> models, String family, double[][] x, double[] y,
                                 List<Column> design, int linear) {
        int count = design.size();
        double scale = divisor(y);
        double mean = Arrays.stream(y).map(value -> value / scale).average().orElseThrow();
        double[] response = new double[y.length + count];
        for (int i = 0; i < y.length; i++) response[i] = y[i] / scale - mean;

        // Augment the centered design with sqrt(penalty) * I. QR overwrites its arguments.
        double[][] columns = new double[count][];
        for (int j = 0; j < count; j++) {
            columns[j] = Arrays.copyOf(design.get(j).values(), response.length);
            columns[j][y.length + j] = j < linear ? 1 : Math.sqrt(count);
        }
        double[] slopes = CenteredLeastSquares.solve(columns, response, false);
        var formula = literal(mean);
        for (int j = 0; j < count; j++) {
            if (!Double.isFinite(slopes[j])) return;
            if (slopes[j] != 0) formula = formula.add(literal(slopes[j]).multiply(design.get(j).formula()));
        }
        if (scale != 1) formula = formula.multiply(literal(scale));
        for (double[] row : x) if (!Double.isFinite(formula.applyAsDouble(row))) return;
        models.put(family, new EquationModel(family, formula.expression(), formula.boundedOperationCount() + 1, count + 1, formula));
    }
}
