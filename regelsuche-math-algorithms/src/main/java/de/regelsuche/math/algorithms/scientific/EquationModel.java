package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.util.function.ToDoubleFunction;

/**
 * A fitted numerical hypothesis with variables x0, x1, … in measurement-column order.
 * The fitted parameter count records continuous response-fitted coefficients, excluding discrete
 * operator choices and fixed rational powers. A value of -1 means the count was not supplied.
 */
public record EquationModel(String family, String expression, int complexity, int fittedParameterCount,
                            ToDoubleFunction<double[]> evaluator) {
    public EquationModel {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(expression, "expression");
        Objects.requireNonNull(evaluator, "evaluator");
        if (fittedParameterCount < -1) throw new IllegalArgumentException("invalid fitted parameter count");
        if (complexity < 1) {
            throw new IllegalArgumentException("complexity must be positive");
        }
    }

    /** Constructs a hypothesis whose continuous parameter count is unknown. */
    public EquationModel(String family, String expression, int complexity, ToDoubleFunction<double[]> evaluator) {
        this(family, expression, complexity, -1, evaluator);
    }

    /** Evaluates one observation. An undefined real value can produce NaN or infinity. */
    public double predict(double[] inputs) {
        return evaluator.applyAsDouble(inputs);
    }
}
