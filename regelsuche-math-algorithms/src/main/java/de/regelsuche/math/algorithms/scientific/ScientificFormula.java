package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/** A pure expression over measurement columns. Its structure and executable Java double
 * semantics are constructed together; fitted constants retain their exact binary bits. */
public final class ScientificFormula implements ToDoubleFunction<double[]> {
    enum Op {
        ADD("+"), SUBTRACT("-"), MULTIPLY("*"), DIVIDE("/"), POWER("**"),
        SIN("sin"), COS("cos"), TANH("tanh"), ATAN("atan"), SIGN("sign"),
        EXP("exp"), LOG("log"), ABS("abs"), SQRT("sqrt"), TAN("tan");

        final String symbol;
        final String key;
        Op(String symbol) { this.symbol = symbol; key = name().toLowerCase(Locale.ROOT); }

        double evaluate(double x, double y) {
            return switch (this) {
                case ADD -> x + y;
                case SUBTRACT -> x - y;
                case MULTIPLY -> x * y;
                case DIVIDE -> x / y;
                case POWER -> Math.pow(x, y);
                case SIN -> Math.sin(x);
                case COS -> Math.cos(x);
                case TAN -> Math.tan(x);
                case TANH -> Math.tanh(x);
                case ATAN -> Math.atan(x);
                case SIGN -> Math.signum(x);
                case EXP -> Math.exp(x);
                case LOG -> Math.log(x);
                case ABS -> Math.abs(x);
                case SQRT -> Math.sqrt(x);
            };
        }
    }

    private static final String LITERAL = "binary64_";
    // Retain the source partition before lowering it to arithmetic. No parser of display strings.
    record Split(ScientificFormula input, ScientificFormula boundary, ScientificFormula low, ScientificFormula high) {}
    final Split split;
    private final String factoredSource;
    private final Expr tree;
    private final ToDoubleFunction<double[]> evaluate;
    private final long operations;
    private final int depth;
    private final int directOperations;
    private final boolean treeEvaluator;
    private final Optional<ScientificNativeProgram> nativeDescription;

    private ScientificFormula(Expr tree, ToDoubleFunction<double[]> evaluate, long operations, int depth) {
        this(tree, evaluate, operations, depth, (int)Math.min(Integer.MAX_VALUE,operations), true);
    }

    private ScientificFormula(Expr tree, ToDoubleFunction<double[]> evaluate, long operations, int depth, int directOperations, boolean treeEvaluator) {
        this(tree, evaluate, operations, depth, directOperations, treeEvaluator, Optional.empty());
    }

    private ScientificFormula(Expr tree, ToDoubleFunction<double[]> evaluate, long operations, int depth,
            int directOperations, boolean treeEvaluator, Optional<ScientificNativeProgram> nativeDescription) {
        this(tree, evaluate, operations, depth, directOperations, treeEvaluator, nativeDescription, null);
    }

    private ScientificFormula(Expr tree, ToDoubleFunction<double[]> evaluate, long operations, int depth,
            int directOperations, boolean treeEvaluator, Optional<ScientificNativeProgram> nativeDescription, Split split) {
        this(tree, evaluate, operations, depth, directOperations, treeEvaluator, nativeDescription, split, null);
    }

    private ScientificFormula(Expr tree, ToDoubleFunction<double[]> evaluate, long operations, int depth,
            int directOperations, boolean treeEvaluator, Optional<ScientificNativeProgram> nativeDescription,
            Split split, String factoredSource) {
        this.factoredSource = factoredSource;
        this.split = split;
        this.tree = tree;
        this.evaluate = evaluate;
        this.operations = operations;
        this.depth = depth;
        this.directOperations = directOperations;
        this.treeEvaluator = treeEvaluator;
        this.nativeDescription = nativeDescription;
    }

    public static final int MAX_INPUTS = 16;

    static boolean validInput(String name, int columns) {
        if (name.length() < 2 || name.length() > 3 || name.charAt(0) != 'x') return false;
        int index = name.charAt(1) - '0';
        if (index < 0 || index > 9) return false;
        if (name.length() == 3) {
            int units = name.charAt(2) - '0';
            if (index == 0 || units < 0 || units > 9) return false;
            index = 10 * index + units;
        }
        return index < columns;
    }

    public static ScientificFormula input(int column) {
        if (column < 0) throw new IllegalArgumentException("column must be nonnegative");
        return new ScientificFormula(new VariableExpr("x" + column), row -> row[column], 0, 0);
    }

    static ScientificFormula normalizedInput(int column, double origin, double scale) {
        return input(column).subtract(literal(origin)).divide(literal(scale));
    }

    /**
     * Typed Horner evaluation with one evaluation of the shared coordinate. Coefficients
     * are in ascending degree order. The tree and loop execute the same multiply/add
     * order, including signed zeros and nonfinite classifications; no reassociation or
     * fused multiply-add is introduced. An opaque coordinate remains nonportable.
     */
    static ScientificFormula horner(ScientificFormula coordinate, double[] coefficients) {
        Objects.requireNonNull(coordinate, "coordinate");
        if (coefficients.length < 1 || coefficients.length > 32)
            throw new IllegalArgumentException("expected one to 32 Horner coefficients");
        double[] retained = coefficients.clone();
        var formula = literal(retained[retained.length - 1]);
        if (retained.length == 1) return formula;
        for (int i = retained.length - 2; i >= 0; i--)
            formula = formula.multiply(coordinate).add(literal(retained[i]));
        return new ScientificFormula(formula.tree, row -> {
            double value = retained[retained.length - 1];
            double argument = coordinate.applyAsDouble(row);
            for (int i = retained.length - 2; i >= 0; i--) value = value * argument + retained[i];
            return value;
        }, formula.operations, formula.depth,
                Math.addExact(coordinate.directOperations, 2 * (retained.length - 1)), coordinate.treeEvaluator);
    }

    ScientificFormula quadraticTrend(double intercept, double linear, double quadratic) {
        return literal(intercept).add(literal(linear).multiply(this)).add(literal(quadratic).multiply(this).multiply(this));
    }

    /**
     * Typed direct spectral loop. Its native description uses the same grouping as the
     * loop, while its existing nonportable algebraic-seed status remains unchanged.
     * Unlike withDirectEvaluator, this factory accepts coefficients rather than code.
     */
    static ScientificFormula spectralTrend(int column, double origin, double scale, double intercept,
            double[] coefficients, double[] frequencies) {
        var coordinate = normalizedInput(column, origin, scale);
        var directCoordinate = new ScientificFormula(coordinate.tree, row -> (row[column] - origin) / scale,
                coordinate.operations, coordinate.depth);
        return spectralTrend(directCoordinate, intercept, coefficients, frequencies);
    }

    static ScientificFormula spectralTrend(ScientificFormula coordinate, double intercept,
            double[] coefficients, double[] frequencies) {
        Objects.requireNonNull(coordinate, "coordinate");
        if (coefficients.length != 2 + 2 * frequencies.length) throw new IllegalArgumentException("invalid spectral coefficients");
        double[] b = coefficients.clone(), omega = frequencies.clone();
        var formula = coordinate.quadraticTrend(intercept, b[0], b[1]);
        for (int j = 0; j < omega.length; j++) {
            var phase = literal(omega[j]).multiply(coordinate);
            formula = formula.add(literal(b[2 + 2 * j]).multiply(phase.sin())
                    .add(literal(b[3 + 2 * j]).multiply(phase.cos())));
        }
        var evaluator = new SpectralPrediction(coordinate, intercept, b, omega);
        return new ScientificFormula(formula.tree, evaluator, formula.operations, formula.depth,
                Math.addExact(coordinate.directOperations, 5 + 7 * omega.length), false, ScientificNativeProgram.fromFormula(formula));
    }

    private record SpectralPrediction(ScientificFormula coordinate, double intercept, double[] coefficients,
            double[] frequencies) implements ToDoubleFunction<double[]> {
        @Override public double applyAsDouble(double[] row) {
            double t = coordinate.applyAsDouble(row);
            double value = intercept + coefficients[0] * t + coefficients[1] * t * t;
            for (int j = 0; j < frequencies.length; j++) {
                double phase = frequencies[j] * t;
                value += coefficients[2 + 2 * j] * Math.sin(phase) + coefficients[3 + 2 * j] * Math.cos(phase);
            }
            return value;
        }
    }

    Optional<ScientificNativeProgram> nativeDescription() {
        return nativeDescription;
    }

    public static ScientificFormula literal(double value) {
        return new ScientificFormula(literalTree(value), row -> value, 0, 0);
    }

    public ScientificFormula add(ScientificFormula right) { return binary(Op.ADD, right); }
    public ScientificFormula subtract(ScientificFormula right) { return binary(Op.SUBTRACT, right); }
    public ScientificFormula multiply(ScientificFormula right) { return binary(Op.MULTIPLY, right); }
    public ScientificFormula divide(ScientificFormula right) { return binary(Op.DIVIDE, right); }
    public ScientificFormula pow(ScientificFormula right) { return binary(Op.POWER, right); }
    /** Piecewise selection on finite inputs. Both arms are evaluated and must be finite.
     * Lower to ordinary operations so the language, serialization and costs stay inspectable. */
    public static ScientificFormula split(ScientificFormula value, ScientificFormula threshold,
                                          ScientificFormula low, ScientificFormula high) {
        var half = literal(0.5);
        var side = value.subtract(threshold).sign().subtract(half).sign().multiply(half);
        var f = half.subtract(side).multiply(low).add(half.add(side).multiply(high));
        return new ScientificFormula(f.tree, f.evaluate, f.operations, f.depth, f.directOperations,
                f.treeEvaluator, f.nativeDescription, new Split(value, threshold, low, high));
    }

    public ScientificFormula sin() { return unary(Op.SIN); }
    public ScientificFormula cos() { return unary(Op.COS); }
    public ScientificFormula tan() { return unary(Op.TAN); }
    public ScientificFormula tanh() { return unary(Op.TANH); }
    public ScientificFormula atan() { return unary(Op.ATAN); }
    public ScientificFormula sign() { return unary(Op.SIGN); }
    public ScientificFormula exp() { return unary(Op.EXP); }
    public ScientificFormula log() { return unary(Op.LOG); }
    public ScientificFormula abs() { return unary(Op.ABS); }
    public ScientificFormula sqrt() { return unary(Op.SQRT); }

    // Expanded counts are descriptive only. A compact graph can denote more than 2^31 operations.
    private static long size(long left, long right) {
        return left >= Long.MAX_VALUE-right ? Long.MAX_VALUE : left+right+1;
    }

    private static int size(int left, int right) {
        return (int)Math.min(Integer.MAX_VALUE, (long)left + right + 1);
    }

    ScientificFormula unary(Op op) {
        var nativeProgram = treeEvaluator ? Optional.<ScientificNativeProgram>empty() : boundedNative(() ->
                ScientificNativeProgram.fromFormula(this).map(p -> p.unary(NativeScalarNode.Operation.valueOf(op.name()))));
        return new ScientificFormula(new FunctionExpr(op.key, tree),
                row -> op.evaluate(applyAsDouble(row), 0), size(operations, 0), depth + 1,
                size(directOperations, 0), treeEvaluator, nativeProgram);
    }

    ScientificFormula binary(Op op, ScientificFormula right) {
        Objects.requireNonNull(right, "right");
        var nativeProgram = treeEvaluator && right.treeEvaluator ? Optional.<ScientificNativeProgram>empty() : boundedNative(() ->
                ScientificNativeProgram.fromFormula(this).flatMap(l -> ScientificNativeProgram.fromFormula(right)
                        .map(r -> l.binary(NativeScalarNode.Operation.valueOf(op.name()), r))));
        return new ScientificFormula(new FunctionExpr(op.key, List.of(tree, right.tree)),
                row -> op.evaluate(applyAsDouble(row), right.applyAsDouble(row)),
                size(operations, right.operations), Math.max(depth, right.depth) + 1,
                size(directOperations, right.directOperations), treeEvaluator && right.treeEvaluator, nativeProgram);
    }

    private static Optional<ScientificNativeProgram> boundedNative(Supplier<Optional<ScientificNativeProgram>> factory) {
        try { return factory.get(); }
        catch (IllegalArgumentException ex) { return Optional.empty(); }
    }

    static FunctionExpr literalTree(double value) {
        return new FunctionExpr(LITERAL + Long.toHexString(Double.doubleToRawLongBits(value)), List.of());
    }

    static boolean isLiteral(FunctionExpr function) { return function.name().startsWith(LITERAL); }
    static double literalValue(FunctionExpr function) {
        // Read unsigned bits in place. TeaVM has signed parseLong only, and the
        // high bit is significant even for a finite literal such as negative zero.
        String name = function.name();
        int start = LITERAL.length();
        if (name.startsWith("+", start)) start++;
        if (start >= name.length()) throw new NumberFormatException("missing binary64 digits");
        long bits = 0;
        for (int i = start; i < name.length(); i++) {
            int digit = Character.digit(name.charAt(i), 16);
            if (digit < 0 || (bits >>> 60) != 0) throw new NumberFormatException("invalid binary64 literal");
            bits = bits << 4 | digit;
        }
        return Double.longBitsToDouble(bits);
    }
    private static final java.util.Map<String, Op> OPERATORS = java.util.Arrays.stream(Op.values())
            .collect(java.util.stream.Collectors.toUnmodifiableMap(op -> op.key, op -> op));

    static Op operation(FunctionExpr function) {
        Op known = OPERATORS.get(function.name());
        return known != null ? known : Op.valueOf(function.name().toUpperCase(Locale.ROOT));
    }
    int depth() { return depth; }
    Expr tree() { return tree; }

    /** A built-in family can keep an existing evaluator that names and reuses intermediates.
     * Its actual operation count is the baseline when choosing whether to replace that evaluator. */
    ScientificFormula withDirectEvaluator(ToDoubleFunction<double[]> evaluator, int calls) {
        return new ScientificFormula(tree, evaluator, operations, depth, calls, false);
    }

    /** Export a bounded portable expression as a replayable search with bit-exact literals. */
    public String searchSource() {
        return factoredSource != null ? factoredSource : SharedFormula.compile(this).source();
    }

    String definitionSource() { return factoredSource; }

    ScientificFormula withDefinitions(String source) {
        return new ScientificFormula(tree, evaluate, operations, depth, directOperations, treeEvaluator,
                nativeDescription, split, source);
    }

    /** Execute each distinct portable subtree once per row. The original tree remains inspectable. */
    public ScientificFormula shared() {
        var program = SharedFormula.compile(this);

        var shared = new ScientificFormula(tree, program::evaluate, operations, depth, program.operations(), true, Optional.empty(), split);
        shared.deepPlan = program;
        return shared;
    }

    /** Scalar operations executed by the current predictor, including explicit local reuse. */
    public int directOperationCount() { return directOperations; }

    /** Exact expanded cost. Only overflow of the fast long counter needs arbitrary precision. */
    public java.math.BigInteger exactOperationCount() {
        if (operations < Long.MAX_VALUE) return java.math.BigInteger.valueOf(operations);
        var code = SharedFormula.compile(tree).slots();
        var counts = new java.math.BigInteger[code.size()];
        for (int i=0; i<counts.length; i++) {
            var s = code.get(i);
            if (s.op() == null) counts[i] = java.math.BigInteger.ZERO;
            else {
                counts[i] = counts[s.left()].add(java.math.BigInteger.ONE);
                if (!s.op().symbol.equals(s.op().key)) counts[i] = counts[i].add(counts[s.right()]);
            }
        }
        return counts[counts.length-1];
    }

    int compareSize(ScientificFormula other) {
        if (operations == Long.MAX_VALUE && other.operations == Long.MAX_VALUE)
            return exactOperationCount().compareTo(other.exactOperationCount());
        return Long.compare(operations,other.operations);
    }

    /** Expanded count as long, throwing rather than truncating on overflow. */
    public long operationCountLong() {
        return operations == Long.MAX_VALUE ? exactOperationCount().longValueExact() : operations;
    }

    /** For bounded legacy budgets and fixed-width model metadata only. */
    public int boundedOperationCount() { return (int)Math.min(Integer.MAX_VALUE,operations); }

    /** @deprecated Use exactOperationCount for comparisons or operationCountLong for checked conversion. */
    @Deprecated
    public int operationCount() { return boundedOperationCount(); }

    private volatile SharedFormula deepPlan;

    @Override public double applyAsDouble(double[] inputs) {
        if (!treeEvaluator || (depth <= 64 && operations <= 1024)) return evaluate.applyAsDouble(inputs);
        var plan = deepPlan;
        if (plan == null) deepPlan = plan = SharedFormula.compile(this);
        return plan.evaluate(inputs);
    }

    /**
     * Inspect alternative representations using only the supplied training rows.
     * This immutable predictor stays unchanged. Use the same monotone clock for
     * the deadline and for inspection. Pass an empty list if no high-precision
     * exponential terms are available from the caller.
     *
     * @see RecoveryAlternatives.Report#selectedConservatively()
     * @see RecoveryAlternatives.Report#selectedForPositiveRealLogs()
     */
    public RecoveryAlternatives.Report recoveryAlternatives(double[][] samples, double[] targets,
            List<RecoveryAlternatives.TinyTerm> tiny, java.util.function.LongSupplier clock, long deadline) {
        return RecoveryAlternatives.inspect(this, samples, targets, tiny, clock, deadline);
    }

    /** Exact syntax of a predictor evaluated solely by this expression. An opaque optimized evaluator cannot be transported. */
    public Optional<Expr> portableTree() {
        return treeEvaluator ? Optional.of(tree) : Optional.empty();
    }

    /** Validate the archive format before compiling. Repeated edges count as separate tree nodes. */
    public static ScientificFormula fromPortableTree(Expr root, int columns) {
        checkArchiveSize(root, 64, 1024);
        return fromGraph(root, columns);
    }

    private static int checkArchiveSize(Expr node, int depth, int remaining) {
        if (depth < 0 || remaining <= 0) throw new IllegalArgumentException("formula exceeds the archive bounds");
        remaining--;
        if (node instanceof FunctionExpr function) {
            for (var child : function.arguments()) remaining = checkArchiveSize(child, depth - 1, remaining);
        }
        return remaining;
    }

    /** Rebuild a shared search graph without expanding it into the bounded archive format. */
    public static ScientificFormula fromGraph(Expr root, int columns) {
        if (columns < 1 || columns > ScientificFormula.MAX_INPUTS) throw new IllegalArgumentException("expected one to sixteen source columns");
        var program = SharedFormula.compile(root);
        if (program.width() > columns) throw new IllegalArgumentException("Unknown input");
        var inputs = new ScientificFormula[columns];
        for (int i = 0; i < columns; i++) inputs[i] = input(i);
        return program.substitute(inputs).shared();
    }

    ScientificFormula withInputs(ScientificFormula[] inputs) {
        return SharedFormula.compile(tree).substitute(inputs);
    }

    /** Human-readable expression; execution always uses the typed structure. */
    public String expression() {
        if (treeEvaluator && (depth > 128 || operations > 8192)) return searchSource();
        return display(tree);
    }

    private static String display(Expr tree) {
        if (tree instanceof VariableExpr variable) return variable.name();
        FunctionExpr function = (FunctionExpr) tree;
        if (isLiteral(function)) {
            String literal = Double.toString(literalValue(function));
            // The sign of a negative power base must stay inside the exponentiation.
            return literal.startsWith("-") ? "(" + literal + ")" : literal;
        }
        var op = operation(function);
        var left = display(function.argument());
        if (function.arguments().size() == 1) return op.symbol + "(" + left + ")";
        return "(" + left + op.symbol + display(function.arguments().get(1)) + ")";
    }
}
