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

        private Fit(String name, String expression, List<Sample> samples, DoubleUnaryOperator evaluator) {
            this(name, expression, samples, 0.0, 1.0, evaluator);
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

    private static final double EPSILON = 1e-9;

    public static List<Fit> fit(List<Sample> samples, int minimumSupport) {
        if (samples == null || samples.isEmpty() || samples.size() < minimumSupport) {
            return List.of();
        }
        return templateLibrary().stream()
            .map(template -> template.fit(samples, minimumSupport))
            .flatMap(java.util.Optional::stream)
            .toList();
    }

    public static String format(double value) {
        if (displaysAsInteger(value)) {
            return Long.toString((long) Math.rint(value));
        }
        return Double.toString(value);
    }

    /** Numerical value of the emitted coefficient after the legacy integer formatting rule. */
    private static double displayed(double value) {
        return displaysAsInteger(value) ? (double) (long) Math.rint(value) : value;
    }

    private static boolean displaysAsInteger(double value) {
        return value >= -0x1p63 && value < 0x1p63 && Math.abs(value - Math.rint(value)) <= EPSILON;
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
        java.util.Optional<Fit> fit(List<Sample> samples, int minimumSupport);

        static Template constant() {
            return (samples, minimumSupport) -> {
                double c = samples.getFirst().y();
                return supported(samples, sample -> close(sample.y(), c), minimumSupport)
                    .map(support -> new Fit("constant", format(c), support, new TemplateExpression(x -> coefficient(c))));
            };
        }

        static Template shift() {
            return (samples, minimumSupport) -> {
                double c = samples.getFirst().y() - samples.getFirst().x();
                return supported(samples, sample -> close(sample.y(), sample.x() + c), minimumSupport)
                    .map(support -> new Fit("shift", c >= 0
                        ? "x + " + format(c)
                        : "x - " + format(-c), support, new TemplateExpression(x -> offset(x, c))));
            };
        }

        static Template scale() {
            return (samples, minimumSupport) -> {
                Sample anchor = samples.stream().filter(sample -> Math.abs(sample.x()) > EPSILON).findFirst().orElse(null);
                if (anchor == null) {
                    return java.util.Optional.empty();
                }
                double a = anchor.y() / anchor.x();
                return supported(samples, sample -> close(sample.y(), a * sample.x()), minimumSupport)
                    .map(support -> new Fit("scale", format(a) + " * x", support, new TemplateExpression(x -> coefficient(a).multiply(x))));
            };
        }

        static Template affine() {
            return (samples, minimumSupport) -> {
                List<Sample> distinct = new ArrayList<>();
                for (Sample sample : samples) {
                    if (distinct.stream().noneMatch(existing -> close(existing.x(), sample.x()))) {
                        distinct.add(sample);
                    }
                    if (distinct.size() == 2) {
                        break;
                    }
                }
                if (distinct.size() < 2) {
                    return java.util.Optional.empty();
                }
                Sample first = distinct.get(0);
                Sample second = distinct.get(1);
                double a = (second.y() - first.y()) / (second.x() - first.x());
                double b = first.y() - a * first.x();
                return supported(samples, sample -> close(sample.y(), a * sample.x() + b), minimumSupport)
                    .map(support -> new Fit("affine", format(a) + " * x"
                        + (b >= 0 ? " + " + format(b) : " - " + format(-b)), support, new TemplateExpression(x -> offset(coefficient(a).multiply(x), b))));
            };
        }

        static Template square() {
            return (samples, minimumSupport) -> supported(samples, sample -> close(sample.y(), sample.x() * sample.x()), minimumSupport)
                .map(support -> new Fit("square", "x^2", support, new TemplateExpression(x -> x.multiply(x))));
        }

        static Template polynomialDegree(int degree) {
            return (samples, minimumSupport) -> {
                List<Sample> distinct = distinctByX(samples, degree + 1);
                if (distinct.size() < degree + 1) {
                    return java.util.Optional.empty();
                }
                double[] coefficients = solveVandermonde(distinct, degree);
                if (coefficients.length == 0) {
                    return java.util.Optional.empty();
                }
                return supportedWithResidual(
                    samples,
                    sample -> evaluatePolynomial(coefficients, sample.x()),
                    minimumSupport
                ).map(support -> new Fit(
                    degree == 2 ? "polynomial-degree-2" : "polynomial-degree-3",
                    polynomialExpression(coefficients),
                    support.samples(),
                    support.maxResidual(),
                    support.confidence(),
                    polynomialEvaluator(coefficients)
                ));
            };
        }

        static Template reciprocalShift() {
            return (samples, minimumSupport) -> {
                List<Sample> distinct = samples.stream()
                    .filter(sample -> Math.abs(sample.y()) > EPSILON)
                    .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
                if (distinct.size() < 2) {
                    return java.util.Optional.empty();
                }
                Sample first = distinct.get(0);
                Sample second = distinct.stream()
                    .filter(sample -> !close(sample.y(), first.y()))
                    .findFirst()
                    .orElse(null);
                if (second == null) {
                    return java.util.Optional.empty();
                }
                double b = (second.y() * second.x() - first.y() * first.x()) / (first.y() - second.y());
                double a = first.y() * (first.x() + b);
                if (!Double.isFinite(a) || !Double.isFinite(b) || Math.abs(a) <= EPSILON) {
                    return java.util.Optional.empty();
                }
                return supportedWithResidual(
                    samples,
                    sample -> Math.abs(sample.x() + b) <= EPSILON ? Double.NaN : a / (sample.x() + b),
                    minimumSupport
                ).map(support -> new Fit(
                    "rational-reciprocal-shift",
                    format(a) + " / (x " + (b >= 0 ? "+ " + format(b) : "- " + format(-b)) + ")",
                    support.samples(),
                    support.maxResidual(),
                    support.confidence(),
                    new TemplateExpression(x -> coefficient(a).divide(offset(x, b)))
                ));
            };
        }

        static Template geometricSequence() {
            return (samples, minimumSupport) -> {
                List<Sample> distinct = distinctByX(samples, 2);
                if (distinct.size() < 2 || distinct.stream().anyMatch(sample -> sample.y() <= 0)) {
                    return java.util.Optional.empty();
                }
                Sample first = distinct.get(0);
                Sample second = distinct.get(1);
                double deltaX = second.x() - first.x();
                if (Math.abs(deltaX) <= EPSILON) {
                    return java.util.Optional.empty();
                }
                double r = Math.pow(second.y() / first.y(), 1.0 / deltaX);
                double a = first.y() / Math.pow(r, first.x());
                if (!Double.isFinite(a) || !Double.isFinite(r) || a <= 0 || r <= 0) {
                    return java.util.Optional.empty();
                }
                return supportedWithResidual(
                    samples,
                    sample -> a * Math.pow(r, sample.x()),
                    minimumSupport
                ).map(support -> new Fit(
                    "geometric-sequence",
                    format(a) + " * " + format(r) + "^x",
                    support.samples(),
                    support.maxResidual(),
                    support.confidence(),
                    new TemplateExpression(x -> coefficient(a).multiply(coefficient(r).pow(x)))
                ));
            };
        }

        private static java.util.Optional<List<Sample>> supported(
            List<Sample> samples,
            java.util.function.Predicate<Sample> predicate,
            int minimumSupport
        ) {
            List<Sample> support = samples.stream().filter(predicate).toList();
            return support.size() >= minimumSupport ? java.util.Optional.of(support) : java.util.Optional.empty();
        }

        private static java.util.Optional<SupportFit> supportedWithResidual(
            List<Sample> samples,
            java.util.function.ToDoubleFunction<Sample> evaluator,
            int minimumSupport
        ) {
            List<Sample> support = new ArrayList<>();
            double maxResidual = 0.0;
            for (Sample sample : samples) {
                double predicted = evaluator.applyAsDouble(sample);
                if (!Double.isFinite(predicted)) {
                    continue;
                }
                double residual = Math.abs(sample.y() - predicted);
                if (residual <= EPSILON) {
                    support.add(sample);
                    maxResidual = Math.max(maxResidual, residual);
                }
            }
            if (support.size() < minimumSupport) {
                return java.util.Optional.empty();
            }
            double confidence = (double) support.size() / (double) samples.size();
            return java.util.Optional.of(new SupportFit(support, maxResidual, confidence));
        }

        private static List<Sample> distinctByX(List<Sample> samples, int limit) {
            List<Sample> distinct = new ArrayList<>();
            for (Sample sample : samples) {
                if (distinct.stream().noneMatch(existing -> close(existing.x(), sample.x()))) {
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
                if (Math.abs(matrix[best][pivot]) <= EPSILON) {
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

        private static double evaluatePolynomial(double[] coefficients, double x) {
            double value = 0.0;
            for (int i = coefficients.length - 1; i >= 0; i--) {
                value = value * x + coefficients[i];
            }
            return value;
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
                if (Math.abs(coefficient) <= EPSILON) {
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
                    if (!close(absolute, 1.0)) {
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

        private static boolean close(double left, double right) {
            return Math.abs(left - right) <= EPSILON;
        }

        record SupportFit(List<Sample> samples, double maxResidual, double confidence) {
        }
    }
}
