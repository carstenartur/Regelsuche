package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Compares executable source laws and their bounded outer transforms on one shared target fit. */
final class SourceLawPortfolio {
    private SourceLawPortfolio() {}

    static List<EquationModel> fit(List<EquationSearchResult> sources, double[][] x, double[] y) {
        var candidates = new ArrayList<EquationModel>();
        for (var previous : sources) {
            previous.best().map(RankedEquation::model).ifPresent(model -> candidates.addAll(fitModel(model, x, y)));
        }
        return candidates;
    }

    static List<EquationModel> fitModel(EquationModel model, double[][] x, double[] y) {
        var candidates = new ArrayList<>(TransferredEquation.fit(model, x, y));
        var parent = "(" + model.expression() + ")";
        add(candidates, model, "tanh" + parent, row -> Math.tanh(model.predict(row)), ScientificFormula::tanh, x);
        add(candidates, model, "sin" + parent, row -> Math.sin(model.predict(row)), ScientificFormula::sin, x);
        for (int column = 0; column < Math.min(x[0].length, 8); column++) {
            int axis = column;
            add(candidates, model, parent + "*x" + axis, row -> model.predict(row) * row[axis],
                    formula -> formula.multiply(ScientificFormula.input(axis)), x);
        }
        return candidates;
    }

    static void addProduct(List<EquationModel> candidates, EquationModel model, ScientificFormula factor, double[][] x) {
        add(candidates, model, "(" + model.expression() + ")*" + factor.expression(),
                row -> model.predict(row) * factor.applyAsDouble(row), formula -> formula.multiply(factor), x, factor.boundedOperationCount());
    }

    private static void add(List<EquationModel> candidates, EquationModel source, String expression,
                            ToDoubleFunction<double[]> fallback, UnaryOperator<ScientificFormula> compose, double[][] x) {
        add(candidates, source, expression, fallback, compose, x, 0);
    }

    private static void add(List<EquationModel> candidates, EquationModel source, String expression,
                            ToDoubleFunction<double[]> fallback, UnaryOperator<ScientificFormula> compose,
                            double[][] x, int extraOperations) {
        Optional<ScientificFormula> formula = source.formula().map(compose);
        ToDoubleFunction<double[]> evaluator = formula.<ToDoubleFunction<double[]>>map(f -> f).orElse(fallback);
        for (var row : x) if (!Double.isFinite(evaluator.applyAsDouble(row))) return;
        int cost = (int) Math.min(Integer.MAX_VALUE, source.complexity() + 2L + extraOperations);
        candidates.add(new EquationModel("composed_source_law", expression, cost, source.fittedParameterCount(), evaluator));
    }
}
