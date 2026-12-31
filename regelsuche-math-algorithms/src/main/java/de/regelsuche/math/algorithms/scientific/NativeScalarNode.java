package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram.EventKind;
import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram.Recorder;

/** The evaluator used by both native prediction and native trace replay. */
sealed interface NativeScalarNode {
    int nodes();
    int depth();
    double evaluate(double[] row, Recorder recorder, String path);

    enum Operation {
        ADD(2), SUBTRACT(2), MULTIPLY(2), DIVIDE(2), POWER(2), SIN(1), COS(1), TANH(1),
        ATAN(1), SIGN(1), EXP(1), LOG(1), ABS(1), SQRT(1), CBRT(1), LOG1P(1), NEGATE(1), EXPM1(1), TAN(1);

        final int arity;
        Operation(int arity) { this.arity = arity; }
        String symbol() { return name().toLowerCase(Locale.ROOT); }

        double apply(double left, double right) {
            return switch (this) {
                case ADD -> left + right;
                case SUBTRACT -> left - right;
                case MULTIPLY -> left * right;
                case DIVIDE -> left / right;
                case POWER -> Math.pow(left, right);
                case SIN -> Math.sin(left);
                case COS -> Math.cos(left);
                case TAN -> Math.tan(left);
                case TANH -> Math.tanh(left);
                case ATAN -> Math.atan(left);
                case SIGN -> Math.signum(left);
                case EXP -> Math.exp(left);
                case LOG -> Math.log(left);
                case ABS -> Math.abs(left);
                case SQRT -> Math.sqrt(left);
                case CBRT -> Math.cbrt(left);
                case LOG1P -> Math.log1p(left);
                case NEGATE -> -left;
                case EXPM1 -> Math.expm1(left);
            };
        }
    }

    record Input(int column) implements NativeScalarNode {
        @Override public int nodes() { return 1; }
        @Override public int depth() { return 0; }
        @Override public double evaluate(double[] row, Recorder recorder, String path) {
            double result = row[column];
            if (recorder != null) recorder.record(path, EventKind.INPUT, "input", result, false, column);
            return result;
        }
    }

    record Literal(double value) implements NativeScalarNode {
        @Override public int nodes() { return 1; }
        @Override public int depth() { return 0; }
        @Override public double evaluate(double[] row, Recorder recorder, String path) {
            if (recorder != null) recorder.record(path, EventKind.LITERAL, "literal", value, false);
            return value;
        }
    }

    record Scalar(Operation operation, NativeScalarNode left, NativeScalarNode right, int nodes, int depth)
            implements NativeScalarNode {
        Scalar(Operation operation, NativeScalarNode left, NativeScalarNode right) {
            this(operation, left, right, size(1L + left.nodes() + (right == null ? 0 : right.nodes())),
                    1 + Math.max(left.depth(), right == null ? 0 : right.depth()));
            if ((operation.arity == 1) != (right == null)) throw new IllegalArgumentException("invalid native operation arity");
        }

        @Override public double evaluate(double[] row, Recorder recorder, String path) {
            double a = left.evaluate(row, recorder, child(recorder, path, "0"));
            double b = right == null ? 0 : right.evaluate(row, recorder, child(recorder, path, "1"));
            double result = operation.apply(a, b);
            if (recorder != null) {
                if (right == null) recorder.record(path, EventKind.OPERATION, operation.symbol(), result, false, a);
                else recorder.record(path, EventKind.OPERATION, operation.symbol(), result, false, a, b);
            }
            return result;
        }
    }

    record Finite(NativeScalarNode operand, int nodes, int depth) implements NativeScalarNode {
        Finite(NativeScalarNode operand) { this(operand, size(1L + operand.nodes()), 1 + operand.depth()); }
        @Override public double evaluate(double[] row, Recorder recorder, String path) {
            double value = operand.evaluate(row, recorder, child(recorder, path, "0"));
            boolean rejected = !Double.isFinite(value);
            double result = rejected ? Double.NaN : value;
            if (recorder != null) recorder.record(path, EventKind.GUARD, "finite", result, rejected, value);
            return result;
        }
    }

    record Denominator(NativeScalarNode sum, NativeScalarNode magnitude, boolean requireFinite, int nodes, int depth)
            implements NativeScalarNode {
        Denominator(NativeScalarNode sum, NativeScalarNode magnitude, boolean requireFinite) {
            this(sum, magnitude, requireFinite, size(1L + sum.nodes() + magnitude.nodes()), 1 + Math.max(sum.depth(), magnitude.depth()));
        }

        @Override public double evaluate(double[] row, Recorder recorder, String path) {
            double value = sum.evaluate(row, recorder, child(recorder, path, "sum"));
            double norm = magnitude.evaluate(row, recorder, child(recorder, path, "magnitude"));
            double tolerance = 32 * Math.ulp(norm);
            boolean rejected = requireFinite && !Double.isFinite(value) || Math.abs(value) <= tolerance;
            double result = rejected ? Double.NaN : value;
            if (recorder != null) recorder.record(path, EventKind.GUARD,
                    requireFinite ? "finite_denominator_32ulp" : "denominator_32ulp", result, rejected, value, norm, tolerance);
            return result;
        }
    }

    record Factor(NativeScalarNode base, double exponent, int parity) {
        public Factor {
            Objects.requireNonNull(base, "base");
            if (!Double.isFinite(exponent) || exponent == 0 || parity < -1 || parity > 1) {
                throw new IllegalArgumentException("invalid native powered factor");
            }
        }
    }

    record LogProduct(double coefficient, List<Factor> factors, int nodes, int depth) implements NativeScalarNode {
        LogProduct(double coefficient, List<Factor> factors) {
            this(coefficient, List.copyOf(factors), productSize(factors), productDepth(factors));
            if (!Double.isFinite(coefficient)) throw new IllegalArgumentException("invalid native coefficient");
        }

        @Override public double evaluate(double[] row, Recorder recorder, String path) {
            int sign = coefficient < 0 ? -1 : 1;
            double log = Math.log(Math.abs(coefficient));
            if (recorder != null) recorder.record(child(recorder, path, "coefficient_log"), EventKind.OPERATION,
                    "log_abs", log, false, coefficient);
            for (int i = 0; i < factors.size(); i++) {
                Factor factor = factors.get(i);
                String part = recorder == null ? null : child(recorder, path, Integer.toString(i));
                double base = factor.base.evaluate(row, recorder, child(recorder, part, "base"));
                boolean rejected = !Double.isFinite(base) || base == 0 && factor.exponent < 0 || base < 0 && factor.parity < 0;
                if (recorder != null) recorder.record(child(recorder, part, "guard"), EventKind.GUARD,
                        "power_base", rejected ? Double.NaN : base, rejected, base, factor.exponent, factor.parity);
                if (rejected) return Double.NaN;
                if (base < 0 && factor.parity == 1) sign = -sign;
                double logarithm = Math.log(Math.abs(base));
                double weighted = factor.exponent * logarithm;
                double previous = log;
                log += weighted;
                if (recorder != null) {
                    recorder.record(child(recorder, part, "log"), EventKind.OPERATION, "log_abs", logarithm, false, base);
                    recorder.record(child(recorder, part, "weight"), EventKind.OPERATION, "multiply", weighted, false, factor.exponent, logarithm);
                    recorder.record(child(recorder, part, "sum"), EventKind.OPERATION, "add", log, false, previous, weighted);
                }
            }
            double magnitude = Math.exp(log);
            double result = sign * magnitude;
            if (recorder != null) {
                recorder.record(child(recorder, path, "exp"), EventKind.OPERATION, "exp", magnitude, false, log);
                recorder.record(path, EventKind.OPERATION, "multiply", result, false, sign, magnitude);
            }
            return result;
        }

        private static int productSize(List<Factor> factors) {
            long count = 2;
            for (Factor factor : factors) count += 2L + factor.base.nodes();
            return size(count);
        }

        private static int productDepth(List<Factor> factors) {
            int deepest = 1;
            for (Factor factor : factors) deepest = Math.max(deepest, 2 + factor.base.depth());
            return deepest;
        }
    }

    private static int size(long nodes) {
        if (nodes > ScientificNativeProgram.MAX_NODES) throw new IllegalArgumentException("native program exceeds node bound");
        return (int) nodes;
    }

    private static String child(Recorder recorder, String path, String child) {
        return recorder == null ? null : path + "/" + child;
    }
}
