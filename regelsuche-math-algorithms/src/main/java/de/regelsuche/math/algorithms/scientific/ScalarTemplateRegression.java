package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;

/** Shared univariate template fits with the original observation indices and a numerical predictor. */
public final class ScalarTemplateRegression {
    private ScalarTemplateRegression() {}

    public record Sample(int index, double x, double y) {
        public Sample {
            if (index < 0 || !Double.isFinite(x) || !Double.isFinite(y)) {
                throw new IllegalArgumentException("finite sample and nonnegative index required");
            }
        }
    }

    public record Fit(String templateName, String expression, List<Sample> supportingSamples,
            double maxResidual, double confidence, DoubleUnaryOperator evaluator) {
        public Fit {
            supportingSamples = List.copyOf(supportingSamples);
            java.util.Objects.requireNonNull(evaluator, "evaluator");
        }

        java.util.function.ToDoubleFunction<double[]> bindColumn(int column) {
            if (evaluator instanceof TemplateExpression structured) {
                return structured.builder.apply(ScientificFormula.input(column));
            }
            return row -> evaluator.applyAsDouble(row[column]);
        }
    }

    private record TemplateExpression(UnaryOperator<ScientificFormula> builder, ScientificFormula scalar)
            implements DoubleUnaryOperator {
        TemplateExpression(UnaryOperator<ScientificFormula> builder) {
            this(builder, builder.apply(ScientificFormula.input(0)));
        }
        @Override public double applyAsDouble(double x) { return scalar.applyAsDouble(new double[]{x}); }
    }

    private static ScientificFormula coefficient(double value) {
        return ScientificFormula.literal(displayed(value));
    }

    private static ScientificFormula offset(ScientificFormula base, double value) {
        return value >= 0 ? base.add(coefficient(value)) : base.subtract(coefficient(-value));
    }

    private static final double RELATIVE_SUPPORT_TOLERANCE = 1e-9;
    private static final double INPUT_RANK_TOLERANCE = 1e-9;

    public static List<Fit> fit(List<Sample> samples, int minimumSupport) {
        if (samples == null || samples.isEmpty() || samples.size() < minimumSupport) {
            return List.of();
        }
        double responseScale = samples.stream().mapToDouble(sample -> Math.abs(sample.y())).max().orElseThrow();
        return templateLibrary().stream()
            .map(template -> template.fit(samples, minimumSupport, responseScale))
            .flatMap(java.util.Optional::stream)
            .toList();
    }

    public static String format(double value) {
        if (displaysAsInteger(value)) {
            return Long.toString((long) Math.rint(value));
        }
        return Double.toString(value);
    }

    /** Exact integer formatting only canonicalizes signed zero; nonzero coefficients retain their bits. */
    private static double displayed(double value) {
        return displaysAsInteger(value) ? (double) (long) Math.rint(value) : value;
    }

    private static boolean displaysAsInteger(double value) {
        return value >= -0x1p63 && value < 0x1p63 && value == Math.rint(value);
    }

    private static List<Template> templateLibrary() {
        return List.of(
            Template.constant(),
            Template.shift(),
            Template.scale(),
            Template.affine(),
            Template.square(),
            Template.polynomialDegree(2),
            Template.polynomialDegree(3),
            Template.reciprocalShift(),
            Template.geometricSequence()
        );
    }

    private interface Template {
        java.util.Optional<Fit> fit(List<Sample> samples, int minimumSupport, double responseScale);

        static Template constant() {
            return (samples, minimumSupport, responseScale) -> {
                double c = samples.getFirst().y();
                return supported("constant", format(c), samples,
                        new TemplateExpression(x -> coefficient(c)), minimumSupport, responseScale);
            };
        }

        static Template shift() {
            return (samples, minimumSupport, responseScale) -> {
                double c = samples.getFirst().y() - samples.getFirst().x();
                return supported("shift", c >= 0
                        ? "x + " + format(c)
                        : "x - " + format(-c), samples,
                        new TemplateExpression(x -> offset(x, c)), minimumSupport, responseScale);
            };
        }

        static Template scale() {
            return (samples, minimumSupport, responseScale) -> {
                Sample anchor = samples.stream().filter(sample -> sample.x() != 0).findFirst().orElse(null);
                if (anchor == null) {
                    return java.util.Optional.empty();
                }
                double a = anchor.y() / anchor.x();
                return supported("scale", format(a) + " * x", samples,
                        new TemplateExpression(x -> coefficient(a).multiply(x)), minimumSupport, responseScale);
            };
        }

        static Template affine() {
            return (samples, minimumSupport, responseScale) -> {
                List<Sample> distinct = distinctByX(samples, 2);
                if (distinct.size() < 2) {
                    return java.util.Optional.empty();
                }
                Sample first = distinct.get(0);
                Sample second = distinct.get(1);
                double a = (second.y() - first.y()) / (second.x() - first.x());
                double b = first.y() - a * first.x();
                return supported("affine", format(a) + " * x"
                        + (b >= 0 ? " + " + format(b) : " - " + format(-b)), samples,
                        new TemplateExpression(x -> offset(coefficient(a).multiply(x), b)), minimumSupport, responseScale);
            };
        }

        static Template square() {
            return (samples, minimumSupport, responseScale) -> supported("square", "x^2", samples,
                    new TemplateExpression(x -> x.multiply(x)), minimumSupport, responseScale);
        }

        static Template polynomialDegree(int degree) {
            return (samples, minimumSupport, responseScale) -> {
                List<Sample> distinct = distinctByX(samples, degree + 1);
                if (distinct.size() < degree + 1) {
                    return java.util.Optional.empty();
                }
                double[] coefficients = solveVandermonde(distinct, degree);
                if (coefficients.length == 0) {
                    return java.util.Optional.empty();
                }
                return supported(
                    degree == 2 ? "polynomial-degree-2" : "polynomial-degree-3",
                    polynomialExpression(coefficients),
                    samples,
                    polynomialEvaluator(coefficients),
                    minimumSupport,
                    responseScale
                );
            };
        }

        static Template reciprocalShift() {
            return (samples, minimumSupport, responseScale) -> {
                List<Sample> distinct = samples.stream()
                    .filter(sample -> sample.y() != 0)
                    .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
                if (distinct.size() < 2) {
                    return java.util.Optional.empty();
                }
                Sample first = distinct.get(0);
                Sample second = distinct.stream()
                    .filter(sample -> sample.y() != first.y())
                    .findFirst()
                    .orElse(null);
                if (second == null) {
                    return java.util.Optional.empty();
                }
                double b = (second.y() * second.x() - first.y() * first.x()) / (first.y() - second.y());
                double a = first.y() * (first.x() + b);
                if (!Double.isFinite(a) || !Double.isFinite(b) || a == 0) {
                    return java.util.Optional.empty();
                }
                return supported(
                    "rational-reciprocal-shift",
                    format(a) + " / (x " + (b >= 0 ? "+ " + format(b) : "- " + format(-b)) + ")",
                    samples,
                    new TemplateExpression(x -> coefficient(a).divide(offset(x, b))),
                    minimumSupport,
                    responseScale
                );
            };
        }

        static Template geometricSequence() {
            return (samples, minimumSupport, responseScale) -> {
                List<Sample> distinct = distinctByX(samples, 2);
                if (distinct.size() < 2 || distinct.stream().anyMatch(sample -> sample.y() <= 0)) {
                    return java.util.Optional.empty();
                }
                Sample first = distinct.get(0);
                Sample second = distinct.get(1);
                double deltaX = second.x() - first.x();
                if (Math.abs(deltaX) <= INPUT_RANK_TOLERANCE) {
                    return java.util.Optional.empty();
                }
                double r = Math.pow(second.y() / first.y(), 1.0 / deltaX);
                double a = first.y() / Math.pow(r, first.x());
                if (!Double.isFinite(a) || !Double.isFinite(r) || a <= 0 || r <= 0) {
                    return java.util.Optional.empty();
                }
                var language = SearchGrammar.current();
                if (!language.allows(FormulaOperator.POWER)) {
                    if (!language.allows(FormulaOperator.EXP) || !language.allows(FormulaOperator.LOG)
                            || !language.allows(FormulaOperator.MULTIPLY)) return java.util.Optional.empty();
                    // Measure support with the actual candidate, including the rounding of exp and log.
                    return supported("geometric-sequence", format(a) + " * exp(log(" + format(r) + ") * x)",
                            samples, new TemplateExpression(x -> coefficient(a).multiply(coefficient(r).log().multiply(x).exp())),
                            minimumSupport, responseScale);
                }
                return supported(
                    "geometric-sequence",
                    format(a) + " * " + format(r) + "^x",
                    samples,
                    new TemplateExpression(x -> coefficient(a).multiply(coefficient(r).pow(x))),
                    minimumSupport,
                    responseScale
                );
            };
        }

        private static java.util.Optional<Fit> supported(
            String name,
            String expression,
            List<Sample> samples,
            DoubleUnaryOperator evaluator,
            int minimumSupport,
            double responseScale
        ) {
            List<Sample> support = new ArrayList<>();
            double maxResidual = 0.0;
            for (Sample sample : samples) {
                double predicted = evaluator.applyAsDouble(sample.x());
                if (!Double.isFinite(predicted)) {
                    continue;
                }
                // Normalize before subtracting so target units cannot create an absolute floor
                // or overflow the comparison. A zero response has no nonzero support tolerance.
                if (sample.y() == predicted || (responseScale != 0
                        && Math.abs(sample.y() / responseScale - predicted / responseScale)
                        <= RELATIVE_SUPPORT_TOLERANCE)) {
                    support.add(sample);
                    maxResidual = Math.max(maxResidual, Math.abs(sample.y() - predicted));
                }
            }
            if (support.size() < minimumSupport) {
                return java.util.Optional.empty();
            }
            double confidence = (double) support.size() / (double) samples.size();
            return java.util.Optional.of(new Fit(name, expression, support, maxResidual, confidence, evaluator));
        }

        private static List<Sample> distinctByX(List<Sample> samples, int limit) {
            List<Sample> distinct = new ArrayList<>();
            for (Sample sample : samples) {
                if (distinct.stream().noneMatch(existing -> sameCoordinate(existing.x(), sample.x()))) {
                    distinct.add(sample);
                }
                if (distinct.size() == limit) {
                    break;
                }
            }
            return distinct;
        }

        private static double[] solveVandermonde(List<Sample> samples, int degree) {
            int n = degree + 1;
            double[][] matrix = new double[n][n + 1];
            for (int row = 0; row < n; row++) {
                double power = 1.0;
                for (int col = 0; col < n; col++) {
                    matrix[row][col] = power;
                    power *= samples.get(row).x();
                }
                matrix[row][n] = samples.get(row).y();
            }
            for (int pivot = 0; pivot < n; pivot++) {
                int best = pivot;
                for (int row = pivot + 1; row < n; row++) {
                    if (Math.abs(matrix[row][pivot]) > Math.abs(matrix[best][pivot])) {
                        best = row;
                    }
                }
                if (Math.abs(matrix[best][pivot]) <= INPUT_RANK_TOLERANCE) {
                    return new double[0];
                }
                double[] tmp = matrix[pivot];
                matrix[pivot] = matrix[best];
                matrix[best] = tmp;
                double divisor = matrix[pivot][pivot];
                for (int col = pivot; col <= n; col++) {
                    matrix[pivot][col] /= divisor;
                }
                for (int row = 0; row < n; row++) {
                    if (row == pivot) {
                        continue;
                    }
                    double factor = matrix[row][pivot];
                    for (int col = pivot; col <= n; col++) {
                        matrix[row][col] -= factor * matrix[pivot][col];
                    }
                }
            }
            double[] coefficients = new double[n];
            for (int i = 0; i < n; i++) {
                coefficients[i] = matrix[i][n];
            }
            return coefficients;
        }

        private static DoubleUnaryOperator polynomialEvaluator(double[] coefficients) {
            double[] emitted = java.util.Arrays.stream(coefficients).map(ScalarTemplateRegression::displayed).toArray();
            // polynomialExpression prints an expanded sum in descending order. Horner's method
            // is algebraically equivalent but can give a different number near cancellation.
            return new TemplateExpression(x -> {
                ScientificFormula sum = null;
                for (int power = emitted.length - 1; power >= 0; power--) {
                    double c = emitted[power];
                    if (c == 0.0) continue;
                    var term = ScientificFormula.literal(c);
                    if (power != 0) term = term.multiply(power == 1 ? x : x.pow(ScientificFormula.literal(power)));
                    sum = sum == null ? term : sum.add(term);
                }
                return sum == null ? ScientificFormula.literal(0.0) : sum;
            });
        }

        private static String polynomialExpression(double[] coefficients) {
            StringBuilder expression = new StringBuilder();
            for (int power = coefficients.length - 1; power >= 0; power--) {
                double coefficient = coefficients[power];
                if (coefficient == 0.0) {
                    continue;
                }
                boolean negative = coefficient < 0;
                double absolute = Math.abs(coefficient);
                if (!expression.isEmpty()) {
                    expression.append(negative ? " - " : " + ");
                } else if (negative) {
                    expression.append("-");
                }
                if (power == 0) {
                    expression.append(format(absolute));
                } else {
                    if (absolute != 1.0) {
                        expression.append(format(absolute)).append(" * ");
                    }
                    expression.append("x");
                    if (power > 1) {
                        expression.append("^").append(power);
                    }
                }
            }
            return expression.isEmpty() ? "0" : expression.toString();
        }

        private static boolean sameCoordinate(double left, double right) {
            return Math.abs(left - right) <= INPUT_RANK_TOLERANCE;
        }
    }
}
