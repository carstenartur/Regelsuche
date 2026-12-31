package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import java.util.function.Supplier;

/**
 * An executable, immutable binary64 description of a predictor. Runtime guards and
 * ordered log-space products are retained explicitly. Typed direct loops can describe
 * an output-equivalent ordered expansion of reused pure expressions: its replay events
 * are not a count of the optimized source loop's work. This is deliberately separate
 * from {@link ScientificFormula}: a native program is not an algebraic proposal or a search seed.
 */
public final class ScientificNativeProgram implements ToDoubleFunction<double[]> {
    public static final String SEMANTICS = "scientific-native-binary64/v1";
    public static final int MAX_NODES = 8_192;
    public static final int MAX_DEPTH = 128;
    public static final int MAX_COLUMNS = 64;
    public static final int MAX_TRACE_EVENTS = 65_536;

    public enum EventKind { INPUT, LITERAL, OPERATION, GUARD }

    /** Raw bits retain signed zero and nonfinite values without JSON numeric coercion. */
    public record Event(String path, EventKind kind, String operation, List<Long> operandBits,
                        long resultBits, boolean rejected) {
        public Event {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(operation, "operation");
            operandBits = List.copyOf(operandBits);
            if (rejected && kind != EventKind.GUARD) throw new IllegalArgumentException("only a guard rejects a value");
        }

        public double result() { return Double.longBitsToDouble(resultBits); }
    }

    /** A nonfinite intermediate is evidence, not an assertion that the final prediction failed. */
    public record Trace(long predictionBits, List<Event> events, long evaluatedEvents, boolean truncated) {
        public Trace {
            events = List.copyOf(events);
            if (evaluatedEvents < events.size() || truncated != (evaluatedEvents > events.size())) {
                throw new IllegalArgumentException("inconsistent native trace accounting");
            }
        }

        public double prediction() { return Double.longBitsToDouble(predictionBits); }
    }

    /** The parity is native metadata: -1 forbids negative bases, 0 is even and 1 is odd. */
    public record PowerFactor(ScientificNativeProgram base, double exponent, int parity) {
        public PowerFactor {
            Objects.requireNonNull(base, "base");
            if (!Double.isFinite(exponent) || exponent == 0 || parity < -1 || parity > 1) {
                throw new IllegalArgumentException("invalid native powered factor");
            }
        }
    }

    private final NativeScalarNode root;

    ScientificNativeProgram(NativeScalarNode root) {
        this.root = Objects.requireNonNull(root, "root");
        if (root.nodes() > MAX_NODES || root.depth() > MAX_DEPTH) {
            throw new IllegalArgumentException("native program exceeds structural bounds");
        }
    }

    public static ScientificNativeProgram input(int column) {
        if (column < 0 || column >= MAX_COLUMNS) throw new IllegalArgumentException("native measurement column outside range");
        return new ScientificNativeProgram(new NativeScalarNode.Input(column));
    }

    public static ScientificNativeProgram literal(double value) {
        return new ScientificNativeProgram(new NativeScalarNode.Literal(value));
    }

    /** Adapts only an executing typed formula or typed direct operation; arbitrary callbacks stay opaque. */
    public static Optional<ScientificNativeProgram> fromFormula(ScientificFormula formula) {
        Objects.requireNonNull(formula, "formula");
        var direct = formula.nativeDescription();
        if (direct.isPresent()) return direct;
        return formula.portableTree().flatMap(tree -> {
            try { return Optional.of(new ScientificNativeProgram(NativeProgramTrees.formula(tree))); }
            catch (IllegalArgumentException ex) { return Optional.empty(); }
        });
    }

    static Optional<ScientificNativeProgram> of(ToDoubleFunction<double[]> evaluator) {
        var raw = EquationModel.underlyingPredictor(SimpleConstantSearch.underlyingPredictor(evaluator));
        if (raw != evaluator) return of(raw);
        if (raw instanceof ScientificNativeProgram program) return Optional.of(program);
        if (raw instanceof NativeSourcePredictor source) return source.nativeProgram();
        return raw instanceof ScientificFormula formula ? fromFormula(formula) : Optional.empty();
    }

    /** Runtime metadata is optional: exceeding its bounds must not exclude an existing predictor. */
    static ToDoubleFunction<double[]> describe(ToDoubleFunction<double[]> fallback, Supplier<ScientificNativeProgram> factory) {
        Objects.requireNonNull(fallback, "fallback");
        try { return Objects.requireNonNull(factory.get(), "native program"); }
        catch (IllegalArgumentException ex) { return fallback; }
    }

    public ScientificNativeProgram add(ScientificNativeProgram other) { return binary(NativeScalarNode.Operation.ADD, other); }
    public ScientificNativeProgram subtract(ScientificNativeProgram other) { return binary(NativeScalarNode.Operation.SUBTRACT, other); }
    public ScientificNativeProgram multiply(ScientificNativeProgram other) { return binary(NativeScalarNode.Operation.MULTIPLY, other); }
    public ScientificNativeProgram divide(ScientificNativeProgram other) { return binary(NativeScalarNode.Operation.DIVIDE, other); }
    public ScientificNativeProgram pow(ScientificNativeProgram other) { return binary(NativeScalarNode.Operation.POWER, other); }
    public ScientificNativeProgram sin() { return unary(NativeScalarNode.Operation.SIN); }
    public ScientificNativeProgram cos() { return unary(NativeScalarNode.Operation.COS); }
    public ScientificNativeProgram tan() { return unary(NativeScalarNode.Operation.TAN); }
    public ScientificNativeProgram tanh() { return unary(NativeScalarNode.Operation.TANH); }
    public ScientificNativeProgram atan() { return unary(NativeScalarNode.Operation.ATAN); }
    public ScientificNativeProgram sign() { return unary(NativeScalarNode.Operation.SIGN); }
    public ScientificNativeProgram exp() { return unary(NativeScalarNode.Operation.EXP); }
    public ScientificNativeProgram expm1() { return unary(NativeScalarNode.Operation.EXPM1); }
    public ScientificNativeProgram log() { return unary(NativeScalarNode.Operation.LOG); }
    public ScientificNativeProgram abs() { return unary(NativeScalarNode.Operation.ABS); }
    public ScientificNativeProgram sqrt() { return unary(NativeScalarNode.Operation.SQRT); }
    public ScientificNativeProgram cbrt() { return unary(NativeScalarNode.Operation.CBRT); }
    public ScientificNativeProgram log1p() { return unary(NativeScalarNode.Operation.LOG1P); }
    public ScientificNativeProgram negate() { return unary(NativeScalarNode.Operation.NEGATE); }

    /** Rebinds only input-column identities, retaining all guards and operation ordering. */
    public ScientificNativeProgram remapColumns(int... columns) {
        Objects.requireNonNull(columns, "columns");
        if (columns.length < 1 || columns.length > MAX_COLUMNS) throw new IllegalArgumentException("invalid native column mapping");
        int[] retained = columns.clone();
        for (int column : retained) {
            if (column < 0 || column >= MAX_COLUMNS) throw new IllegalArgumentException("native column mapping outside range");
        }
        return new ScientificNativeProgram(NativeProgramTrees.remap(root, retained));
    }

    /** Returns the operand unchanged when finite, including either sign of zero; otherwise NaN. */
    public ScientificNativeProgram requireFinite() {
        return new ScientificNativeProgram(new NativeScalarNode.Finite(root));
    }

    /** Preserves the two existing rational families' distinct cancellation guards. */
    public static ScientificNativeProgram guardedDenominator(ScientificNativeProgram sum,
            ScientificNativeProgram magnitude, boolean requireFinite) {
        return new ScientificNativeProgram(new NativeScalarNode.Denominator(sum.root, magnitude.root, requireFinite));
    }

    /** Executes sign * exp(log(abs(coefficient)) + ordered exponent * log(abs(base))). */
    public static ScientificNativeProgram signedLogProduct(double coefficient, List<PowerFactor> factors) {
        if (!Double.isFinite(coefficient)) throw new IllegalArgumentException("nonfinite native coefficient");
        var retained = List.copyOf(factors).stream().map(f -> new NativeScalarNode.Factor(f.base.root, f.exponent, f.parity)).toList();
        return new ScientificNativeProgram(new NativeScalarNode.LogProduct(coefficient, retained));
    }

    ScientificNativeProgram unary(NativeScalarNode.Operation operation) {
        return new ScientificNativeProgram(new NativeScalarNode.Scalar(operation, root, null));
    }

    ScientificNativeProgram binary(NativeScalarNode.Operation operation, ScientificNativeProgram other) {
        return new ScientificNativeProgram(new NativeScalarNode.Scalar(operation, root, Objects.requireNonNull(other).root));
    }

    /** Canonical typed data, unrelated to the human-readable equation display. */
    public Expr tree() { return NativeProgramTrees.tree(root); }

    /** Restores only the bounded native language; no callbacks, reflection or source code. */
    public static ScientificNativeProgram fromTree(Expr tree, int columns) {
        if (columns < 1 || columns > MAX_COLUMNS) throw new IllegalArgumentException("native measurement width outside range");
        return new ScientificNativeProgram(NativeProgramTrees.restore(tree, columns));
    }

    public int nodeCount() { return root.nodes(); }

    /**
     * Projects only identical ordinary formula operations. Guards, specialized native
     * arithmetic and unsupported function spellings are reported rather than removed.
     * This accessor does not change algebraic search-seed or archive eligibility.
     */
    public ScientificExpressionExport expressionExport() { return ScientificExpressionExport.project(root); }

    @Override public double applyAsDouble(double[] inputs) { return root.evaluate(inputs, null, null); }

    /** Tracing executes this program's node methods and bounds retained replay events, not source-loop work. */
    public Trace trace(double[] inputs, int maximumEvents) {
        if (maximumEvents < 0 || maximumEvents > MAX_TRACE_EVENTS) throw new IllegalArgumentException("native trace limit outside range");
        var recorder = new Recorder(maximumEvents);
        double result = root.evaluate(inputs, recorder, "root");
        return new Trace(Double.doubleToRawLongBits(result), recorder.events, recorder.count, recorder.count > recorder.events.size());
    }

    static final class Recorder {
        private final int maximum;
        private final List<Event> events = new ArrayList<>();
        private long count;

        Recorder(int maximum) { this.maximum = maximum; }

        void record(String path, EventKind kind, String operation, double result, boolean rejected, double... operands) {
            count++;
            if (events.size() == maximum) return;
            var bits = new ArrayList<Long>(operands.length);
            for (double operand : operands) bits.add(Double.doubleToRawLongBits(operand));
            events.add(new Event(path, kind, operation, bits, Double.doubleToRawLongBits(result), rejected));
        }
    }
}
