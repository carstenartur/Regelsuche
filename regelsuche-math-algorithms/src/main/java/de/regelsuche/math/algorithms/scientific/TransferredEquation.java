package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;

/** Applies an independent fitted shape and competes affine calibrations using the new fitting rows. */
final class TransferredEquation {
    private TransferredEquation() {}

    static List<EquationModel> fit(EquationModel source, double[][] x, double[] y) {
        double[][] predictions = new double[x.length][1];
        for (int i = 0; i < x.length; i++) {
            double value = source.predict(x[i]);
            if (!Double.isFinite(value)) return List.of();
            predictions[i][0] = value;
        }

        var candidates = new ArrayList<EquationModel>();
        candidates.add(new EquationModel("transferred_equation", source.expression(), source.complexity(),
                source.fittedParameterCount(), source.evaluator()));
        for (EquationModel calibration : UnivariateEquationSearch.fit(predictions, y)) {
            switch (calibration.family()) {
                case "shift", "scale", "affine", "least-squares-degree-1" -> {
                    String expression = calibration.expression().replace("x0", "(" + source.expression() + ")");
                    int parameters = source.fittedParameterCount() < 0 ? -1
                            : boundedSum(source.fittedParameterCount(), calibration.fittedParameterCount());
                    // The calibrated expression replaces the single scalar input by the source expression.
                    int complexity = boundedSum(source.complexity(), calibration.complexity() - 1);
                    candidates.add(new EquationModel("recalibrated_equation", expression, complexity, parameters,
                            row -> calibration.predict(new double[] {source.predict(row)})));
                }
                default -> { /* Calibration preserves the shape of the source response. */ }
            }
        }
        return candidates;
    }

    private static int boundedSum(int first, int second) {
        return (int) Math.min(Integer.MAX_VALUE, (long) first + second);
    }
}
