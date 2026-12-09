package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Proposes nearby decimal coefficients without fitting against the validation rows. */
final class ShortDecimalCoefficients {
    private static final MathContext DECIMAL = new MathContext(10, RoundingMode.HALF_EVEN);
    private static final int COEFFICIENT_ULPS = 16;
    private static final int PREDICTION_ULPS = 64;

    private ShortDecimalCoefficients() {}

    static EquationModel variant(EquationModel raw) {
        if (raw.fittedParameterCount() < 1 || raw.signalComponent().isPresent()) return null;
        var formula = raw.formula().orElse(null);
        if (formula == null) return null;
        var candidate = rebuild(formula.tree(), false);
        if (candidate.tree().equals(formula.tree())) return null;
        return new EquationModel("short_decimal_" + raw.family(), candidate.expression(),
                raw.complexity(), raw.fittedParameterCount(), candidate);
    }

    private static ScientificFormula rebuild(Expr node, boolean exponent) {
        if (node instanceof VariableExpr variable) {
            return ScientificFormula.input(Integer.parseInt(variable.name().substring(1)));
        }
        var function = (FunctionExpr) node;
        if (ScientificFormula.isLiteral(function)) {
            double value = ScientificFormula.literalValue(function);
            return ScientificFormula.literal(exponent ? value : shorten(value));
        }
        var op = ScientificFormula.operation(function);
        var left = rebuild(function.argument(), exponent);
        if (function.arguments().size() == 1) return left.unary(op);
        // Even a small change anywhere in an exponent can alter the real domain of a power.
        var right = rebuild(function.arguments().get(1), exponent || op == ScientificFormula.Op.POWER);
        return left.binary(op, right);
    }

    private static double shorten(double value) {
        if (!Double.isFinite(value) || value == Math.rint(value) || Math.abs(value) < Double.MIN_NORMAL) return value;
        double rounded = BigDecimal.valueOf(value).round(DECIMAL).doubleValue();
        return close(value, rounded, COEFFICIENT_ULPS) ? rounded : value;
    }

    /** Same-sign normal doubles have consecutive encodings, including at a change of binary exponent. */
    private static boolean close(double a, double b, int steps) {
        if (a == b) return true;
        if (Math.signum(a) != Math.signum(b) || Math.min(Math.abs(a), Math.abs(b)) < Double.MIN_NORMAL) return false;
        return Math.abs(Double.doubleToRawLongBits(a) - Double.doubleToRawLongBits(b)) <= steps;
    }

    static boolean compatible(EquationModel raw, EquationModel variant, double[][] x, double[] y, int[] rows) {
        if (rows.length == 0) return false;
        for (int row : rows) {
            double reference = y[row];
            double original = raw.predict(x[row]);
            double revised = variant.predict(x[row]);
            double before = Math.abs(original - reference);
            double after = Math.abs(revised - reference);
            if (!Double.isFinite(before) || !Double.isFinite(after)) return false;
            // A large target must not mask cancellation, or a distant prediction hide a small target.
            if (!close(original, revised, PREDICTION_ULPS)) return false;
            double allowance = Math.abs(reference) < Double.MIN_NORMAL ? 0 : PREDICTION_ULPS * Math.ulp(reference);
            if (after - before > allowance) return false;
        }
        return true;
    }
}
