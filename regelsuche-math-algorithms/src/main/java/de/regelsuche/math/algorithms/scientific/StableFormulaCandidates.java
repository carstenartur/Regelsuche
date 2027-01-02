package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Additional real-domain-equivalent hypotheses that avoid an unnecessary exponential or square.
 * These are new fits, not binary64 identities: their rounding and finite range can differ from
 * the original predictor. Only the fitting observations participate here; both validation folds
 * must still judge the returned models. */
final class StableFormulaCandidates {
    private static final int MAX_PROPOSALS = 64;
    private static final int ROUNDING_ULPS = 64;
    private static final double MAX_RELATIVE_ROUNDING = 1e-12;

    private StableFormulaCandidates() {}

    /** Returns additional hypotheses, retaining the caller's original models and their order. */
    static List<EquationModel> fit(List<EquationModel> candidates, double[][] fitX, double[] fitY) {
        if (fitX.length != fitY.length) throw new IllegalArgumentException("expected paired fitting observations");
        if (fitX.length == 0 || fitX[0] == null) return List.of();
        int width = fitX[0].length;
        for (int i = 0; i < fitX.length; i++) {
            if (fitX[i] == null || fitX[i].length != width || !Double.isFinite(fitY[i])) return List.of();
            for (double value : fitX[i]) if (!Double.isFinite(value)) return List.of();
        }
        var known = new HashSet<Expr>();
        for (var candidate : candidates) {
            var formula = candidate.formula().orElse(null);
            // FunctionExpr hashing is recursive. Reject oversized sources using their cached
            // bounds before hashing or traversing a tree that cannot equal an admissible output.
            if (portable(formula)) known.add(formula.tree());
        }
        var proposals = new ArrayList<EquationModel>();
        for (var raw : candidates) {
            var revised = variant(raw);
            if (revised == null || known.contains(revised.formula().orElseThrow().tree())) continue;
            if (compatible(raw, revised, fitX, fitY)) {
                known.add(revised.formula().orElseThrow().tree());
                proposals.add(revised);
                if (proposals.size() == MAX_PROPOSALS) break;
            }
        }
        return List.copyOf(proposals);
    }

    /** Structural proposal only. No fitted labels, source names or expression strings are inspected. */
    static EquationModel variant(EquationModel raw) {
        if (raw.signalComponent().isPresent()) return null;
        var source = raw.formula().orElse(null);
        if (!portable(source)) return null;
        var revised = rebuild(source.tree(), false);
        if (!portable(revised) || !propagatesInvalidValues(revised.tree()) || source.tree().equals(revised.tree())) return null;
        return new EquationModel("stable_" + raw.family(), revised.expression(), revised.boundedOperationCount() + 1,
                raw.fittedParameterCount(), revised);
    }

    private static boolean portable(ScientificFormula formula) {
        if (formula == null || formula.depth() > 64 || formula.boundedOperationCount() >= 1024
                || formula.portableTree().isEmpty()) return false;
        try {
            // Use the actual archive contract, including all leaves, axis names and literal bits.
            ScientificFormula.fromPortableTree(formula.tree(), 8);
            return true;
        } catch (IllegalArgumentException outsideArchiveContract) {
            return false;
        }
    }

    /** Every undefined partial operation must remain nonfinite through the complete predictor.
     * This conservative language excludes saturation, reciprocals of composite expressions and
     * general powers, even outside the rewritten branch. Otherwise a repaired finite numerator
     * divided by an unrelated infinite 1/y could return zero at the genuine pole y=0. */
    private static boolean propagatesInvalidValues(Expr node) {
        if (node instanceof VariableExpr) return true; // input rows are finite
        var function = (FunctionExpr) node;
        if (ScientificFormula.isLiteral(function)) return Double.isFinite(ScientificFormula.literalValue(function));
        var op = ScientificFormula.operation(function);
        if (op == ScientificFormula.Op.EXP || op == ScientificFormula.Op.TANH
                || op == ScientificFormula.Op.ATAN || op == ScientificFormula.Op.SIGN) return false;
        if (op == ScientificFormula.Op.DIVIDE && !finiteDivisor(function.arguments().get(1))) return false;
        if (op == ScientificFormula.Op.POWER) {
            var exponent = function.arguments().get(1);
            if (!(exponent instanceof FunctionExpr literal) || !ScientificFormula.isLiteral(literal)
                    || !Double.isFinite(ScientificFormula.literalValue(literal))
                    || ScientificFormula.literalValue(literal) <= 0) return false;
        }
        for (var child : function.arguments()) if (!propagatesInvalidValues(child)) return false;
        return true;
    }

    private static boolean finiteDivisor(Expr node) {
        if (node instanceof VariableExpr) return true;
        var function = (FunctionExpr) node;
        if (ScientificFormula.isLiteral(function)) return Double.isFinite(ScientificFormula.literalValue(function));
        return switch (ScientificFormula.operation(function)) {
            case ABS, SIN, COS -> finiteDivisor(function.argument());
            default -> false;
        };
    }

    private static ScientificFormula rebuild(Expr node, boolean preserve) {
        if (node instanceof VariableExpr variable) {
            return ScientificFormula.input(Integer.parseInt(variable.name().substring(1)));
        }
        var function = (FunctionExpr) node;
        if (ScientificFormula.isLiteral(function)) return ScientificFormula.literal(ScientificFormula.literalValue(function));
        var op = ScientificFormula.operation(function);
        if (!preserve) {
            // A rounded reassociation can change the sign of a finite value, before any NaN
            // is produced. Try only the local proven identity on the original operand. A
            // generic root or logarithm must not receive a recursively rewritten argument.
            if (op == ScientificFormula.Op.LOG) return logarithm(unchanged(function.argument()));
            if (op == ScientificFormula.Op.SQRT) return squareRoot(unchanged(function.argument()));
        }
        if (function.arguments().size() == 2) {
            var rightTree = function.arguments().get(1);
            // Denominator zeros and the domains of noninteger powers must use their original
            // numerical operands. Positive integer powers are defined for every finite base.
            boolean preserveBase = op == ScientificFormula.Op.POWER && !positiveInteger(rightTree);
            var left = rebuild(function.argument(), preserve || preserveBase);
            var right = rebuild(rightTree, preserve || op == ScientificFormula.Op.POWER || op == ScientificFormula.Op.DIVIDE);
            return left.binary(op, right);
        }
        return rebuild(function.argument(), preserve).unary(op);
    }

    private static boolean positiveInteger(Expr node) {
        if (!(node instanceof FunctionExpr function) || !ScientificFormula.isLiteral(function)) return false;
        double value = ScientificFormula.literalValue(function);
        return Double.isFinite(value) && value > 0 && value == Math.rint(value);
    }

    private static ScientificFormula logarithm(ScientificFormula value) {
        var exponential = argument(value, ScientificFormula.Op.EXP);
        ScientificFormula reduced = null;
        if (exponential != null) {
            reduced = exponential;
        } else if (isOperation(value, ScientificFormula.Op.MULTIPLY)
                || isOperation(value, ScientificFormula.Op.DIVIDE)) {
            var function = (FunctionExpr) value.tree();
            var left = unchanged(function.argument());
            var right = unchanged(function.arguments().get(1));
            var leftExp = argument(left, ScientificFormula.Op.EXP);
            var rightExp = argument(right, ScientificFormula.Op.EXP);
            boolean product = ScientificFormula.operation(function) == ScientificFormula.Op.MULTIPLY;
            // exp(a) is positive on its real domain. Thus the remaining factor must still be positive;
            // retaining its logarithm retains that condition, unlike splitting an arbitrary product.
            if (leftExp != null) {
                var other = rightExp == null ? right.log() : rightExp;
                reduced = product ? leftExp.add(other) : leftExp.subtract(other);
            } else if (rightExp != null) {
                reduced = product ? left.log().add(rightExp) : left.log().subtract(rightExp);
            }
        }
        // Math.log(1) has positive zero, including when its exponential argument was negative zero.
        return reduced == null ? value.log() : reduced.add(ScientificFormula.literal(+0.0));
    }

    private static ScientificFormula squareRoot(ScientificFormula value) {
        var squared = squareBase(value);
        if (squared != null) return squared.abs();
        if (isOperation(value, ScientificFormula.Op.DIVIDE)) {
            var function = (FunctionExpr) value.tree();
            var denominator = squareBase(unchanged(function.arguments().get(1)));
            if (denominator != null) {
                // The denominator remains present and absolute: zero is still a pole and its sign
                // cannot silently change the nonnegative square root into a signed quotient.
                return squareRoot(unchanged(function.argument())).divide(denominator.abs());
            }
        }
        return value.sqrt();
    }

    private static ScientificFormula squareBase(ScientificFormula value) {
        if (!(value.tree() instanceof FunctionExpr function) || ScientificFormula.isLiteral(function)) return null;
        var op = ScientificFormula.operation(function);
        if (op == ScientificFormula.Op.MULTIPLY && function.argument().equals(function.arguments().get(1))) {
            return unchanged(function.argument());
        }
        if (op == ScientificFormula.Op.POWER && function.arguments().get(1) instanceof FunctionExpr power
                && ScientificFormula.isLiteral(power) && ScientificFormula.literalValue(power) == 2.0) {
            return unchanged(function.argument());
        }
        return null;
    }

    private static ScientificFormula argument(ScientificFormula value, ScientificFormula.Op op) {
        return isOperation(value, op) ? unchanged(((FunctionExpr) value.tree()).argument()) : null;
    }

    private static boolean isOperation(ScientificFormula value, ScientificFormula.Op op) {
        return value.tree() instanceof FunctionExpr function && !ScientificFormula.isLiteral(function)
                && ScientificFormula.operation(function) == op;
    }

    private static ScientificFormula unchanged(Expr tree) { return rebuild(tree, true); }

    private static boolean compatible(EquationModel raw, EquationModel revised, double[][] x, double[] y) {
        for (int i = 0; i < x.length; i++) {
            double before;
            double after;
            try {
                before = Math.abs(raw.predict(x[i]) - y[i]);
                after = Math.abs(revised.predict(x[i]) - y[i]);
            } catch (ArrayIndexOutOfBoundsException missingAxis) {
                return false;
            }
            if (!Double.isFinite(after)) return false;
            double allowance = Math.min(ROUNDING_ULPS * Math.ulp(y[i]), MAX_RELATIVE_ROUNDING * Math.abs(y[i]));
            if (Double.isFinite(before)) {
                // A large prediction must not conceal cancellation at a small or zero response.
                if (after > before && after - before > allowance) return false;
            } else if (after > 1e-9 * Math.abs(y[i]) + allowance) {
                // Recovering an overflowing fit is allowed only when the observed response agrees.
                return false;
            }
        }
        return true;
    }
}
