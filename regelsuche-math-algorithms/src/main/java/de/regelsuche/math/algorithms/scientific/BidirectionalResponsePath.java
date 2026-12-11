package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** A reversible path on fitting observations, with the original branch retained explicitly. */
record BidirectionalResponsePath(double[] values, List<Step> steps) {
    enum Operation { LOG, EXP, SQUARE, ROOT, RECIPROCAL, ADD, SUBTRACT, MULTIPLY, DIVIDE }
    record Step(Operation operation, ScientificFormula factor, double[] factorValues, int sign) {
        double forward(double value, int row) {
            double other = factorValues == null ? 0 : factorValues[row];
            return switch (operation) {
                case LOG -> value > 0 ? Math.log(value) : Double.NaN;
                case EXP -> Math.exp(value);
                case SQUARE -> sign * value >= 0 ? value * value : Double.NaN;
                case ROOT -> value >= 0 ? Math.sqrt(value) : Double.NaN;
                case RECIPROCAL -> value != 0 ? 1 / value : Double.NaN;
                case ADD -> value + other;
                case SUBTRACT -> value - other;
                case MULTIPLY -> other != 0 ? value * other : Double.NaN;
                case DIVIDE -> other != 0 ? value / other : Double.NaN;
            };
        }

        ScientificFormula inverse(ScientificFormula value) {
            return switch (operation) {
                case LOG -> value.exp();
                case EXP -> value.log();
                case SQUARE -> sign > 0 ? value.sqrt() : ScientificFormula.literal(-1).multiply(value.sqrt());
                case ROOT -> value.pow(ScientificFormula.literal(2));
                case RECIPROCAL -> ScientificFormula.literal(1).divide(value);
                case ADD -> value.subtract(factor);
                case SUBTRACT -> value.add(factor);
                case MULTIPLY -> value.divide(factor);
                case DIVIDE -> value.multiply(factor);
            };
        }
    }

    BidirectionalResponsePath extend(Step step, IntPredicate spend) {
        var transformed = new double[values.length];
        for (int i = 0; i < values.length; i++) {
            if (!spend.test(1)) return null;
            transformed[i] = step.forward(values[i], i);
            if (!Double.isFinite(transformed[i]) || step.operation == Operation.EXP && transformed[i] == 0) return null;
        }
        var path = new ArrayList<>(steps);
        path.add(step);
        return new BidirectionalResponsePath(transformed, List.copyOf(path));
    }

    ScientificFormula invert(ScientificFormula value) {
        for (int i = steps.size() - 1; i >= 0; i--) value = steps.get(i).inverse(value);
        return value;
    }

    List<Step> unarySteps() {
        var result = new ArrayList<Step>();
        for (var operation : List.of(Operation.LOG, Operation.EXP, Operation.ROOT, Operation.RECIPROCAL)) {
            result.add(new Step(operation, null, null, 0));
        }
        boolean nonnegative = true, nonpositive = true;
        for (double value : values) { nonnegative &= value >= 0; nonpositive &= value <= 0; }
        if (nonnegative || nonpositive) result.add(new Step(Operation.SQUARE, null, null, nonnegative ? 1 : -1));
        return result;
    }
}
