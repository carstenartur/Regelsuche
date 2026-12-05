package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Adds a signed square root or square around an additive model fitted in transformed target units. */
final class OutputPowerSearch {
    private OutputPowerSearch() {}

    static List<EquationModel> fit(double[][] fitX, double[] fitY, BiConsumer<EquationModel, EquationModel> link) {
        int sign = 0;
        for (double value : fitY) {
            if (value == 0) continue;
            int nextSign = value < 0 ? -1 : 1;
            if (sign != 0 && sign != nextSign) return List.of();
            sign = nextSign;
        }
        if (sign == 0) return List.of();
        var models = new ArrayList<EquationModel>();
        add(models, fitX, fitY, sign, true, link);
        add(models, fitX, fitY, sign, false, link);
        return models;
    }

    private static void add(List<EquationModel> models, double[][] x, double[] y, int sign, boolean squareRoot,
                            BiConsumer<EquationModel, EquationModel> link) {
        double[] transformed = new double[y.length];
        for (int i = 0; i < y.length; i++) {
            transformed[i] = squareRoot ? square(y[i]) : Math.sqrt(Math.abs(y[i]));
            if (!Double.isFinite(transformed[i])) return;
        }
        var wrappers = new IdentityHashMap<EquationModel, EquationModel>();
        Function<EquationModel, EquationModel> wrapped = m -> wrappers.computeIfAbsent(m, inner -> wrap(inner, sign, squareRoot));
        var fitted = SparseAdditiveSearch.fit(x, transformed,
                (free, restricted) -> link.accept(wrapped.apply(free), wrapped.apply(restricted)));
        for (EquationModel inner : fitted) models.add(wrapped.apply(inner));
    }

    static EquationModel wrap(EquationModel inner, int sign, boolean squareRoot) {
        String expression = squareRoot ? "sqrt(" + inner.expression() + ")" : "(" + inner.expression() + ")**2";
        int complexity = inner.complexity() + (squareRoot ? 2 : 3);
        if (sign < 0) {
            expression = "-" + expression;
            complexity++;
        }
        return new EquationModel(squareRoot ? "sqrt_additive" : "squared_additive",
                expression, complexity, inner.fittedParameterCount(), row -> {
                    double value = inner.predict(row);
                    if (!Double.isFinite(value)) return Double.NaN;
                    return sign * (squareRoot ? Math.sqrt(value) : square(value));
                });
    }

    // Keep exact zeros while marking overflow and a nonzero square that rounds to zero as undefined.
    private static double square(double value) {
        double result = value * value;
        return Double.isFinite(result) && (result != 0 || value == 0) ? result : Double.NaN;
    }
}
