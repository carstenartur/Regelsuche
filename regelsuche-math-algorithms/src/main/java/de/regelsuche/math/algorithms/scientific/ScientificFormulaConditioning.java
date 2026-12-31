package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Optional, bounded estimate of relative local-noise amplification in a native expression tree.
 * The EIC-inspired model gives each leaf/operation occurrence independent unit noise and propagates
 * its variance with local relative derivatives. It is not a floating-point error certificate, a
 * domain certificate, or a model-selection rule. Repeated inputs are separate tree occurrences;
 * correlated errors in a shared computation graph are not modeled.
 *
 * <p>Predictions and intermediates come from {@link ScientificNativeProgram#trace(double[], int)}
 * without rewriting or reassociating the native operations. The smooth derivative model is
 * evaluated at these binary64 intermediates. Every consumed value must be finite and nonzero;
 * zeros, guards, opaque predictors and unsupported operations produce {@link Status#UNKNOWN}.
 * Variances are accumulated in the log domain so their squares need not fit in binary64.
 * Nothing invokes this diagnostic automatically during fitting or ranking.
 */
public final class ScientificFormulaConditioning {
    public static final int MAX_SAMPLES = 1_024;
    private static final double LOG_TEN = Math.log(10);

    private ScientificFormulaConditioning() {}

    public enum Status { ESTIMATED, UNKNOWN }

    public enum Reason {
        TREE_NOISE_MODEL, OPAQUE_MODEL, NODE_LIMIT, SAMPLE_LIMIT, EMPTY_SAMPLES,
        GUARDED_PROGRAM, UNSUPPORTED_OPERATION, NONFINITE_VALUE, SINGULAR_VALUE,
        UNEXPECTED_TRACE
    }

    /** A hard bound, not an instruction to select or truncate the caller's samples. */
    public record Limits(int maximumNodes, int maximumSamples) {
        public Limits {
            if (maximumNodes < 1 || maximumNodes > ScientificNativeProgram.MAX_NODES
                    || maximumSamples < 1 || maximumSamples > MAX_SAMPLES) {
                throw new IllegalArgumentException("conditioning limits outside native node / sample bounds");
            }
        }

        public static Limits defaults() { return new Limits(256, 128); }
    }

    /**
     * Score = max over tree nodes of log10(sqrt(mean sample noise variance)). Only ESTIMATED has
     * a finite score. The path identifies the maximum node or first unsupported/singular node;
     * it is empty when no node was examined. Work includes a whole native trace even when a
     * subsequent diagnostic check rejects one of its intermediates.
     */
    public record Result(Status status, Reason reason, OptionalDouble score, String nodePath,
                         int completedSamples, long evaluatedNodeEvents) {
        public Result {
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(reason, "reason");
            Objects.requireNonNull(score, "score");
            Objects.requireNonNull(nodePath, "nodePath");
            if (completedSamples < 0 || evaluatedNodeEvents < 0
                    || (status == Status.ESTIMATED) != score.isPresent()
                    || (status == Status.ESTIMATED) != (reason == Reason.TREE_NOISE_MODEL)
                    || score.isPresent() && (!Double.isFinite(score.getAsDouble()) || score.getAsDouble() < 0)) {
                throw new IllegalArgumentException("inconsistent conditioning result");
            }
        }
    }

    /** Never calls an opaque evaluator or reconstructs executable meaning from display text. */
    public static Result analyze(EquationModel model, double[][] samples, Limits limits) {
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(samples, "samples");
        Objects.requireNonNull(limits, "limits");
        return model.nativeProgram().map(program -> analyze(program, samples, limits))
                .orElseGet(() -> unknown(Reason.OPAQUE_MODEL, "", 0, 0));
    }

    /**
     * Examines exactly the supplied input rows, without labels, sampling, fitting or selection.
     * Oversized requests return UNKNOWN before prediction. Inputs are borrowed read-only for the
     * duration of this call; callers must not mutate them concurrently. Missing referenced columns
     * are an invalid request. Unreferenced columns need not be finite.
     */
    public static Result analyze(ScientificNativeProgram program, double[][] samples, Limits limits) {
        Objects.requireNonNull(program, "program");
        Objects.requireNonNull(samples, "samples");
        Objects.requireNonNull(limits, "limits");
        if (program.nodeCount() > limits.maximumNodes()) return unknown(Reason.NODE_LIMIT, "", 0, 0);
        if (samples.length > limits.maximumSamples()) return unknown(Reason.SAMPLE_LIMIT, "", 0, 0);
        if (samples.length == 0) return unknown(Reason.EMPTY_SAMPLES, "", 0, 0);
        int completed = 0;
        long work = 0;
        try {
            var plan = new ArrayList<Node>(program.nodeCount());
            append(program.tree(), "root", plan);
            if (plan.size() != program.nodeCount()) throw new Unknown(Reason.UNEXPECTED_TRACE, "root");
            int columns = plan.stream().mapToInt(Node::column).max().orElse(-1) + 1;
            double[] logTotals = new double[plan.size()];
            Arrays.fill(logTotals, Double.NEGATIVE_INFINITY);
            double[] logVariances = new double[plan.size()];
            for (double[] row : samples) {
                Objects.requireNonNull(row, "sample row");
                if (row.length < columns) throw new IllegalArgumentException("sample lacks a referenced input column");
                var trace = program.trace(row, plan.size());
                work += trace.evaluatedEvents();
                accumulateTrace(trace, plan, logVariances, logTotals);
                completed++;
            }
            double maximum = 0;
            String maximumPath = "root";
            for (int i = 0; i < plan.size(); i++) {
                double candidate = (logTotals[i] - Math.log(samples.length)) / (2 * LOG_TEN);
                if (candidate > maximum) {
                    maximum = candidate;
                    maximumPath = plan.get(i).path();
                }
            }
            return new Result(Status.ESTIMATED, Reason.TREE_NOISE_MODEL, OptionalDouble.of(maximum),
                    maximumPath, completed, work);
        } catch (Unknown unknown) {
            return unknown(unknown.reason, unknown.path, completed, work);
        }
    }

    private static void accumulateTrace(ScientificNativeProgram.Trace trace, List<Node> plan,
            double[] logVariances, double[] logTotals) {
        if (trace.truncated() || trace.events().size() != plan.size()
                || trace.evaluatedEvents() != plan.size()) {
            throw new Unknown(Reason.UNEXPECTED_TRACE, "root");
        }
        for (int i = 0; i < plan.size(); i++) {
            double logVariance = nodeLogVariance(plan.get(i), trace.events().get(i), logVariances);
            logVariances[i] = logVariance;
            logTotals[i] = logAdd(logTotals[i], logVariance);
        }
    }

    private static double nodeLogVariance(Node node, ScientificNativeProgram.Event event, double[] logVariances) {
        if (!node.path().equals(event.path()) || node.kind() != event.kind()
                || !node.symbol().equals(event.operation()) || event.rejected()) {
            throw new Unknown(Reason.UNEXPECTED_TRACE, node.path());
        }
        double value = event.result();
        if (!Double.isFinite(value)) throw new Unknown(Reason.NONFINITE_VALUE, node.path());
        if (value == 0) throw new Unknown(Reason.SINGULAR_VALUE, node.path());
        double logVariance = 0;
        if (node.operation() != null) {
            if (event.operandBits().size() != node.operation().arity) {
                throw new Unknown(Reason.UNEXPECTED_TRACE, node.path());
            }
            double a = Double.longBitsToDouble(event.operandBits().getFirst());
            double logLeft = logRelativeDerivative(node.operation(), a, value);
            logVariance = logAdd(logVariance, 2 * logLeft + logVariances[node.left()]);
            if (node.right() >= 0) {
                double b = Double.longBitsToDouble(event.operandBits().get(1));
                double logRight = switch (node.operation()) {
                    case ADD, SUBTRACT -> logAbs(b) - logAbs(value);
                    case MULTIPLY, DIVIDE -> 0;
                    default -> throw new Unknown(Reason.UNSUPPORTED_OPERATION, node.path());
                };
                logVariance = logAdd(logVariance, 2 * logRight + logVariances[node.right()]);
            }
        }
        if (!Double.isFinite(logVariance)) throw new Unknown(Reason.NONFINITE_VALUE, node.path());
        return logVariance;
    }

    private record Node(String path, ScientificNativeProgram.EventKind kind, String symbol,
                        NativeScalarNode.Operation operation, int left, int right, int column) {}

    /** Builds a postorder plan from typed native data, not from an equation's display string. */
    private static int append(Expr tree, String path, List<Node> plan) {
        Node node;
        if (tree instanceof VariableExpr variable) {
            node = new Node(path, ScientificNativeProgram.EventKind.INPUT, "input", null, -1, -1,
                    Integer.parseInt(variable.name().substring(1)));
        } else if (tree instanceof FunctionExpr function && ScientificFormula.isLiteral(function)) {
            node = new Node(path, ScientificNativeProgram.EventKind.LITERAL, "literal", null, -1, -1, -1);
        } else if (tree instanceof FunctionExpr function) {
            String name = function.name();
            if (name.equals("native_finite") || name.equals("native_denominator")
                    || name.equals("native_finite_denominator")) {
                throw new Unknown(Reason.GUARDED_PROGRAM, path);
            }
            NativeScalarNode.Operation operation;
            try {
                if (!name.startsWith("native_")) throw new IllegalArgumentException();
                operation = NativeScalarNode.Operation.valueOf(name.substring(7).toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new Unknown(Reason.UNSUPPORTED_OPERATION, path);
            }
            if (!supported(operation)) throw new Unknown(Reason.UNSUPPORTED_OPERATION, path);
            if (function.arguments().size() != operation.arity) throw new Unknown(Reason.UNEXPECTED_TRACE, path);
            int left = append(function.argument(), path + "/0", plan);
            int right = operation.arity == 2 ? append(function.arguments().get(1), path + "/1", plan) : -1;
            node = new Node(path, ScientificNativeProgram.EventKind.OPERATION, operation.symbol(), operation,
                    left, right, -1);
        } else {
            throw new Unknown(Reason.UNSUPPORTED_OPERATION, path);
        }
        plan.add(node);
        return plan.size() - 1;
    }

    private static boolean supported(NativeScalarNode.Operation operation) {
        return switch (operation) {
            case ADD, SUBTRACT, MULTIPLY, DIVIDE, SIN, COS, TAN, TANH, ATAN, EXP, LOG,
                    ABS, SQRT, CBRT, LOG1P, NEGATE -> true;
            default -> false;
        };
    }

    /** log |a * derivative(operation, a) / value|, avoiding squared or product intermediates. */
    private static double logRelativeDerivative(NativeScalarNode.Operation operation, double a, double value) {
        return switch (operation) {
            case ADD, SUBTRACT -> logAbs(a) - logAbs(value);
            case MULTIPLY, DIVIDE, ABS, NEGATE -> 0;
            case SQRT -> -Math.log(2);
            case CBRT -> -Math.log(3);
            case EXP -> logAbs(a);
            case LOG -> -logAbs(value);
            case LOG1P -> logAbs(a) - Math.log1p(a) - logAbs(value);
            case SIN -> logAbs(a) + logAbs(Math.cos(a)) - logAbs(value);
            case COS -> logAbs(a) + logAbs(Math.sin(a)) - logAbs(value);
            case TAN -> logAbs(a) - 2 * logAbs(Math.cos(a)) - logAbs(value);
            case ATAN -> logAbs(a) - 2 * Math.log(Math.hypot(1, a)) - logAbs(value);
            case TANH -> logAbs(a) + Math.log(4) - 2 * Math.abs(a)
                    - 2 * Math.log1p(Math.exp(-2 * Math.abs(a))) - logAbs(value);
            default -> throw new IllegalArgumentException("unsupported local derivative");
        };
    }

    private static double logAbs(double value) { return Math.log(Math.abs(value)); }

    private static double logAdd(double a, double b) {
        double maximum = Math.max(a, b);
        if (maximum == Double.NEGATIVE_INFINITY) return maximum;
        return maximum + Math.log1p(Math.exp(Math.min(a, b) - maximum));
    }

    private static Result unknown(Reason reason, String path, int completed, long work) {
        return new Result(Status.UNKNOWN, reason, OptionalDouble.empty(), path, completed, work);
    }

    private static final class Unknown extends RuntimeException {
        @java.io.Serial private static final long serialVersionUID = 1L;
        private final Reason reason;
        private final String path;

        private Unknown(Reason reason, String path) {
            super(reason.name(), null, false, false);
            this.reason = reason;
            this.path = path;
        }
    }
}
