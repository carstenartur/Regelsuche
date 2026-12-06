package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Projects measurements onto individual columns, retaining competing laws on correlated columns. */
final class UnivariateEquationSearch {
    private UnivariateEquationSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        Map<String, EquationModel> result = new LinkedHashMap<>();
        double targetScale = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        double mean = targetScale == 0 ? 0 : Arrays.stream(y).map(v -> v / targetScale).average().orElseThrow();
        double constant = mean * targetScale;
        result.put(Double.toString(constant), new EquationModel("mean", Double.toString(constant), 1, 1, ScientificFormula.literal(constant)));
        for (int column = 0; column < x[0].length; column++) {
            int feature = column;
            List<ScalarTemplateRegression.Sample> points = new ArrayList<>(x.length);
            for (int i = 0; i < x.length; i++) {
                points.add(new ScalarTemplateRegression.Sample(i, x[i][column], y[i]));
            }
            for (var fit : ScalarTemplateRegression.fit(points, 2)) {
                String expression = fit.expression().replace("x", "x" + column).replace("^", "**");
                var size = templateSize(fit.templateName());
                EquationModel model = new EquationModel(fit.templateName(), expression, size.complexity(), size.parameters(),
                    fit.bindColumn(feature));
                result.putIfAbsent(expression, model);
            }
            if (targetScale != 0) {
                addPolynomials(result, x, y, column, targetScale, mean);
            }
        }
        return List.copyOf(result.values());
    }

    private record TemplateSize(int complexity, int parameters) {}

    private static TemplateSize templateSize(String templateName) {
        return switch (templateName) {
            case "constant" -> new TemplateSize(1, 1);
            case "shift", "scale" -> new TemplateSize(3, 1);
            case "square" -> new TemplateSize(3, 0);
            case "affine", "rational-reciprocal-shift", "geometric-sequence" -> new TemplateSize(5, 2);
            case "polynomial-degree-2" -> new TemplateSize(7, 3);
            case "polynomial-degree-3" -> new TemplateSize(10, 4);
            default -> throw new IllegalStateException("Unknown scalar template: " + templateName);
        };
    }

    private static void addPolynomials(Map<String, EquationModel> result, double[][] x, double[] y, int column,
            double targetScale, double targetMean) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (double[] row : x) {
            min = Math.min(min, row[column]);
            max = Math.max(max, row[column]);
        }
        if (max == min) {
            return;
        }
        double center = min * 0.5 + max * 0.5;
        double scale = Math.max(max - center, center - min);
        double[][] powers = new double[3][x.length];
        for (int i = 0; i < x.length; i++) {
            double z = (x[i][column] - center) / scale;
            powers[0][i] = z;
            powers[1][i] = z * z;
            powers[2][i] = z * z * z;
        }
        double[] means = Arrays.stream(powers).mapToDouble(power -> Arrays.stream(power).average().orElseThrow()).toArray();
        for (int degree = 1; degree <= 3 && degree < x.length; degree++) {
            double[][] columns = new double[degree][];
            for (int j = 0; j < degree; j++) {
                columns[j] = powers[j].clone();
            }
            double[] response = Arrays.stream(y).map(v -> v / targetScale).toArray();
            double[] fitted = CenteredLeastSquares.solve(columns, response);
            if (fitted[degree - 1] == 0.0) {
                continue;
            }
            double intercept = targetMean;
            double[] coefficients = new double[degree + 1];
            for (int j = 0; j < degree; j++) {
                intercept -= fitted[j] * means[j];
                coefficients[j + 1] = fitted[j] * targetScale;
            }
            coefficients[0] = intercept * targetScale;
            if (Arrays.stream(coefficients).allMatch(Double::isFinite)) {
                String z = "((x" + column + "-(" + center + "))/" + scale + ")";
                String expression = Double.toString(coefficients[degree]);
                var coordinate = ScientificFormula.normalizedInput(column, center, scale);
                var polynomial = ScientificFormula.literal(coefficients[degree]);
                for (int j = degree - 1; j >= 0; j--) {
                    polynomial = polynomial.multiply(coordinate).add(ScientificFormula.literal(coefficients[j]));
                    expression = "(" + expression + "*" + z + "+(" + coefficients[j] + "))";
                }
                polynomial = polynomial.withDirectEvaluator(row -> {
                    double t = (row[column] - center) / scale;
                    double value = coefficients[coefficients.length - 1];
                    for (int j = coefficients.length - 2; j >= 0; j--) value = value * t + coefficients[j];
                    return value;
                }, 2 + 2 * degree);
                result.putIfAbsent(expression, new EquationModel("least-squares-degree-" + degree, expression,
                    3 * degree + 1, degree + 1, polynomial));
            }
        }
    }

}
