package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;

/** Conservative connected-interval domain check; failure may reject a valid but unproved expression. */
final class ScalarIntegralDomain {
    private ScalarIntegralDomain() {}

    static boolean accepts(ScientificFormula formula, double lower, double upper, Runnable visit) {
        return interval(formula.tree(), lower, upper, visit) != null;
    }

    private record Range(double lower, double upper) {}

    private static Range interval(Expr tree, double lower, double upper, Runnable visit) {
        visit.run();
        if (tree instanceof VariableExpr) return new Range(lower, upper);
        var function = (FunctionExpr) tree;
        if (ScientificFormula.isLiteral(function)) {
            double value = ScientificFormula.literalValue(function);
            return Double.isFinite(value) ? new Range(value, value) : null;
        }
        var left = interval(function.argument(), lower, upper, visit);
        if (left == null) return null;
        var operation = ScientificFormula.operation(function);
        if (function.arguments().size() == 1) return unary(operation, left);
        var right = interval(function.arguments().get(1), lower, upper, visit);
        if (right == null) return null;
        return switch (operation) {
            case ADD -> outward(left.lower + right.lower, left.upper + right.upper);
            case SUBTRACT -> outward(left.lower - right.upper, left.upper - right.lower);
            case MULTIPLY -> multiply(left, right);
            case DIVIDE -> right.lower <= 0 && right.upper >= 0 ? null
                    : multiply(left, outward(1 / right.upper, 1 / right.lower));
            case POWER -> power(left, right);
            default -> null;
        };
    }

    private static Range unary(ScientificFormula.Op operation, Range input) {
        return switch (operation) {
            case SIN, COS -> new Range(-1, 1);
            case TANH -> outward(Math.tanh(input.lower), Math.tanh(input.upper));
            case EXP -> outward(Math.exp(input.lower), Math.exp(input.upper));
            case LOG -> input.lower > 0 ? outward(Math.log(input.lower), Math.log(input.upper)) : null;
            case SQRT -> input.lower >= 0 ? outward(Math.sqrt(input.lower), Math.sqrt(input.upper)) : null;
            case ABS -> input.lower >= 0 ? input : input.upper <= 0
                    ? new Range(-input.upper, -input.lower) : new Range(0, Math.max(-input.lower, input.upper));
            default -> null;
        };
    }

    private static Range multiply(Range left, Range right) {
        if (right == null) return null;
        double a = left.lower * right.lower, b = left.lower * right.upper;
        double c = left.upper * right.lower, d = left.upper * right.upper;
        return outward(Math.min(Math.min(a, b), Math.min(c, d)), Math.max(Math.max(a, b), Math.max(c, d)));
    }

    private static Range power(Range base, Range exponent) {
        if (exponent.lower != exponent.upper) return null;
        double e = exponent.lower;
        boolean integer = Math.rint(e) == e;
        if (!integer && base.lower < 0 || e < 0 && base.lower <= 0 && base.upper >= 0) return null;
        double a = Math.pow(base.lower, e), b = Math.pow(base.upper, e);
        double low = Math.min(a, b), high = Math.max(a, b);
        if (integer && e > 0 && Math.IEEEremainder(e, 2) == 0 && base.lower <= 0 && base.upper >= 0) low = 0;
        return outward(low, high);
    }

    private static Range outward(double lower, double upper) {
        if (!Double.isFinite(lower) || !Double.isFinite(upper)) return null;
        double lo = Math.nextDown(lower), hi = Math.nextUp(upper);
        return Double.isFinite(lo) && Double.isFinite(hi) ? new Range(lo, hi) : null;
    }
}
