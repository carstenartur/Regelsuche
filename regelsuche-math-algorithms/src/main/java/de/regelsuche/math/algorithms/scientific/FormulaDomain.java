package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.util.HashMap;
import java.util.Map;

/**
 * Conservative interval screening of a typed binary64 expression on one closed box.
 * Every intermediate must be finite. An unresolved interval (null) can be retried on
 * smaller boxes. The caller must not interpret a rejection as a witnessed domain error.
 */
final class FormulaDomain {
    private record Range(double low, double high) {
        boolean spansZero() { return low <= 0 && high >= 0; }

        Range absolute() {
            return new Range(spansZero() ? 0 : Math.min(Math.abs(low), Math.abs(high)),
                    Math.max(Math.abs(low), Math.abs(high)));
        }
    }

    private final double[] lower;
    private final double[] upper;
    private final Map<Expr, Range> cache = new HashMap<>();

    private FormulaDomain(double[] lower, double[] upper) {
        this.lower = lower;
        this.upper = upper;
    }

    static boolean finiteOn(ScientificFormula formula, double[] lower, double[] upper) {
        return finiteOn(formula, lower, upper, -Double.MAX_VALUE, Double.MAX_VALUE);
    }

    static boolean finiteOn(ScientificFormula formula, double[] lower, double[] upper,
                            double minResponse, double maxResponse) {
        return finiteOn(formula, lower, upper, minResponse, maxResponse, 1024);
    }

    static boolean finiteOn(ScientificFormula formula, double[] lower, double[] upper,
                            double minResponse, double maxResponse, int operationLimit) {
        if (formula.portableTree().isEmpty() || formula.depth() > 128 || formula.operationCount() > 8192
                || formula.directOperationCount() > operationLimit) return false;
        if (lower.length != upper.length || !ordered(minResponse, maxResponse)) return false;
        for (int i = 0; i < lower.length; i++) if (!ordered(lower[i], upper[i])) return false;
        var range = new FormulaDomain(lower, upper).evaluate(formula.tree());
        return range != null && range.low >= minResponse && range.high <= maxResponse;
    }

    private static boolean ordered(double low, double high) {
        return Double.isFinite(low) && Double.isFinite(high) && low <= high;
    }

    private Range evaluate(Expr expression) {
        var known = cache.get(expression);
        if (known != null) return known;
        Range result;
        if (expression instanceof VariableExpr variable) {
            int index = Integer.parseInt(variable.name().substring(1));
            if (index >= lower.length) return null;
            result = new Range(lower[index], upper[index]);
        } else {
            var function = (FunctionExpr) expression;
            if (ScientificFormula.isLiteral(function)) {
                double value = ScientificFormula.literalValue(function);
                result = new Range(value, value);
            } else {
                result = apply(function);
            }
        }
        if (result == null || !ordered(result.low, result.high)) return null;
        cache.put(expression, result);
        return result;
    }

    private Range apply(FunctionExpr function) {
        var op = ScientificFormula.operation(function);
        var a = evaluate(function.argument());
        if (a == null) return null;
        if (function.arguments().size() == 1) return unary(op, a);
        var b = evaluate(function.arguments().get(1));
        if (b == null) return null;
        // Cached ranges are identical by reference for structurally equal subtrees.
        return switch (op) {
            case ADD -> new Range(sum(a.low, b.low, false), sum(a.high, b.high, true));
            case SUBTRACT -> a == b ? new Range(0, 0)
                    : new Range(sum(a.low, -b.high, false), sum(a.high, -b.low, true));
            case MULTIPLY -> a == b ? square(a.absolute()) : corners(op, a, b);
            case DIVIDE -> b.spansZero() ? null : corners(op, a, b);
            case POWER -> power(a, b);
            default -> null;
        };
    }

    // TwoSum recovers the rounding error, preserving exact closed boundaries such as sqrt(x-1) at x=1.
    private static double sum(double a, double b, boolean upper) {
        double rounded = a + b;
        double part = rounded - a;
        double error = (a - (rounded - part)) + (b - part);
        return directed(rounded, error, upper);
    }

    private static double directed(double rounded, double error, boolean upper) {
        if (upper && error > 0) return Math.nextUp(rounded);
        if (!upper && error < 0) return Math.nextDown(rounded);
        return rounded;
    }

    private static Range square(Range a) {
        return new Range(endpoint(Op.MULTIPLY, a.low, a.low, false),
                endpoint(Op.MULTIPLY, a.high, a.high, true));
    }

    // Compute the sign of the rounding error without rounding the intermediate product.
    // If even a low product bit could underflow, widen in both directions.
    private static double endpoint(Op op, double a, double b, boolean upper) {
        double rounded = op.evaluate(a, b);
        if (!Double.isFinite(rounded) || a == 0 || op == Op.MULTIPLY && b == 0) return rounded;
        double error = switch (op) {
            case MULTIPLY -> Math.fma(a, b, -rounded);
            case DIVIDE -> Math.fma(-rounded, b, a) * Math.signum(b);
            case SQRT -> Math.fma(-rounded, rounded, a);
            default -> throw new IllegalArgumentException("Expected multiplication, division or square root");
        };
        double product = op == Op.MULTIPLY ? rounded : a;
        if (error == 0 && Math.abs(product) < Math.scalb(Double.MIN_NORMAL, 54)) {
            if (rounded == 0 && Math.copySign(1, rounded) == (upper ? -1 : 1)) return rounded;
            return upper ? Math.nextUp(rounded) : Math.nextDown(rounded);
        }
        return directed(rounded, error, upper);
    }

    private static Range corners(Op op, Range a, Range b) {
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;
        for (double x : new double[] {a.low, a.high}) {
            for (double y : new double[] {b.low, b.high}) {
                low = Math.min(low, op == Op.POWER ? Math.pow(x, y) : endpoint(op, x, y, false));
                high = Math.max(high, op == Op.POWER ? Math.pow(x, y) : endpoint(op, x, y, true));
            }
        }
        return new Range(low, high);
    }

    private static Range power(Range a, Range b) {
        if (a.spansZero() && b.low <= 0) return null;
        if (a.low < 0 && (b.low != b.high || b.low != Math.rint(b.low))) return null;
        // A fixed even integer power has an interior extremum at zero.
        if (b.low == b.high && b.low % 2 == 0) a = a.absolute();
        var result = corners(Op.POWER, a, b);
        return expand(result.low, result.high, a.low >= 0 ? 0 : -Double.MAX_VALUE, Double.MAX_VALUE);
    }

    private static Range unary(Op op, Range a) {
        return switch (op) {
            case ABS -> a.absolute();
            case SQRT -> a.low < 0 ? null : new Range(endpoint(op, a.low, 0, false), endpoint(op, a.high, 0, true));
            case LOG -> a.low <= 0 ? null : expand(Math.log(a.low), Math.log(a.high),
                    a.low >= 1 ? 0 : -Double.MAX_VALUE, a.high <= 1 ? 0 : Double.MAX_VALUE);
            case EXP -> expand(Math.exp(a.low), Math.exp(a.high), 0, Double.MAX_VALUE);
            case TANH -> expand(Math.tanh(a.low), Math.tanh(a.high), -1, 1);
            case ATAN -> expand(Math.atan(a.low), Math.atan(a.high),
                    -Math.nextUp(Math.PI / 2), Math.nextUp(Math.PI / 2));
            case SIGN -> new Range(Math.signum(a.low), Math.signum(a.high));
            case SIN, COS -> periodic(op, a);
            default -> null;
        };
    }

    private static Range periodic(Op op, Range a) {
        double first = op.evaluate(a.low, 0);
        double last = op.evaluate(a.high, 0);
        double peak = op == Op.COS ? 0 : 0.5;
        double low = includesPhase(a, peak - 1) ? -1 : Math.min(first, last);
        double high = includesPhase(a, peak) ? 1 : Math.max(first, last);
        return expand(low, high, -1, 1);
    }

    // Enclose (x / pi - phase) / 2 before checking for an integer. In particular
    // a rounded phase reduction cannot hide a critical point near an endpoint.
    private static boolean includesPhase(Range a, double phase) {
        double low = Math.nextDown(a.low / (a.low < 0 ? Math.nextDown(Math.PI) : Math.nextUp(Math.PI)));
        double high = Math.nextUp(a.high / (a.high < 0 ? Math.nextUp(Math.PI) : Math.nextDown(Math.PI)));
        return Math.ceil(Math.nextDown((low - phase) * .5)) <= Math.floor(Math.nextUp((high - phase) * .5));
    }

    // Elementary functions need an outward allowance for library approximation
    // at both endpoints as well as interior evaluations (including tanh).
    private static Range expand(double low, double high, double floor, double ceiling) {
        if (!ordered(low, high)) return null;
        for (int i = 0; i < 8; i++) {
            low = Math.nextDown(low);
            high = Math.nextUp(high);
        }
        if (!ordered(low, high)) return null;
        return new Range(Math.max(low, floor), Math.min(high, ceiling));
    }
}
