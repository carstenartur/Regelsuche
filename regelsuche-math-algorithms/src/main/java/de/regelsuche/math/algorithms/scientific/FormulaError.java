package de.regelsuche.math.algorithms.scientific;

import java.util.function.DoubleUnaryOperator;

/** Keep the squared error and row count together until the final division. */
record FormulaError(double sse, long rows) {
    static double squared(ScientificFormula f, double[] x, double target, DoubleUnaryOperator units) {
        double residual = units.applyAsDouble(f.applyAsDouble(x)) - target;
        return residual * residual;
    }

    /** The caller supplies observed targets in deployment units. */
    static FormulaError measure(ScientificFormula f, double[][] x, double[] targets, DoubleUnaryOperator units) {
        double sum = 0;
        for (int i = 0; i < targets.length; i++) sum += squared(f, x[i], targets[i], units);
        return new FormulaError(sum, targets.length);
    }

    FormulaError plus(FormulaError other) { return new FormulaError(sse + other.sse, rows + other.rows); }
    double rmse() { return Math.sqrt(sse / rows); }
}
