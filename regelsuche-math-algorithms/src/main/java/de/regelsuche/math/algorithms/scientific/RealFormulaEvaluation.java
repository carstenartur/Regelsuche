package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.OptionalDouble;

/**
 * Opt-in point evaluation of portable real expressions, not bitwise native replay.
 * No expression is inferred from display text. A reported domain violation is at
 * the evaluated operands, not a proof about a surrounding interval.
 */
public final class RealFormulaEvaluation {
    private RealFormulaEvaluation() {}

    public enum Status { FINITE, DOMAIN, RANGE, UNSUPPORTED }

    public record Result(Status status, OptionalDouble value) {
        public Result {
            if (status == null || value.isPresent() != (status == Status.FINITE)
                    || value.isPresent() && !Double.isFinite(value.getAsDouble()))
                throw new IllegalArgumentException("inconsistent point result");
        }
    }

    private static final Result DOMAIN = new Result(Status.DOMAIN, OptionalDouble.empty());
    private static final Result RANGE = new Result(Status.RANGE, OptionalDouble.empty());
    private static final Result UNSUPPORTED = new Result(Status.UNSUPPORTED, OptionalDouble.empty());

    private static Result finite(double value) {
        return Double.isFinite(value) ? new Result(Status.FINITE, OptionalDouble.of(value)) : RANGE;
    }

    /** 0^0 is undefined. Negative bases require an integral binary64 exponent.
     * The tree has no metadata identifying exact odd-denominator rationals. */
    public static Result evaluate(ScientificFormula formula, double[] point) {
        for (double coordinate : point)
            if (!Double.isFinite(coordinate)) throw new IllegalArgumentException("nonfinite coordinate");
        if (formula.portableTree().isEmpty() || formula.depth()>128 || formula.boundedOperationCount()>1024)
            return UNSUPPORTED;
        Result result = at(formula.tree(), point);
        if (result.status() != Status.RANGE) return result;
        // A rounded zero is valid at the output, but can introduce a false pole
        // inside a quotient. Retry a bounded arithmetic subset with a wider exponent.
        try {
            return finite(wide(formula.tree(), point).doubleValue());
        } catch (ArithmeticException unresolved) {
            return RANGE;
        }
    }

    private static final MathContext MC = MathContext.DECIMAL128;

    private static BigDecimal wide(Expr node, double[] point) {
        Result ordinary = at(node, point);
        if (ordinary.status() == Status.FINITE) return new BigDecimal(ordinary.value().getAsDouble());
        if (ordinary.status() != Status.RANGE || !(node instanceof FunctionExpr f)
                || ScientificFormula.isLiteral(f)) throw new ArithmeticException();
        BigDecimal a = wide(first(f), point);
        Op op = ScientificFormula.operation(f);
        if (op == Op.EXP) {
            if (a.abs().compareTo(BigDecimal.valueOf(1_000_000)) > 0) throw new ArithmeticException();
            // |z| <= 1/8. Taylor remainder after term 24 is below 1e-46.
            BigDecimal z = a.divide(BigDecimal.valueOf(8388608), MC);
            BigDecimal r = BigDecimal.ONE;
            for (int i = 24; i > 0; i--)
                r = BigDecimal.ONE.add(z.multiply(r, MC).divide(BigDecimal.valueOf(i), MC), MC);
            for (int i = 0; i < 23; i++) r = r.multiply(r, MC);
            return r;
        }
        if (op == Op.ABS) return a.abs();
        if (op == Op.SQRT) return a.sqrt(MC);
        if (f.arguments().size() != 2) throw new ArithmeticException();
        BigDecimal b = wide(second(f), point);
        return switch (op) {
            case ADD -> a.add(b, MC);
            case SUBTRACT -> a.subtract(b, MC);
            case MULTIPLY -> a.multiply(b, MC);
            case DIVIDE -> a.divide(b, MC);
            case POWER -> {
                if (b.abs().compareTo(BigDecimal.valueOf(32)) > 0 || a.signum()==0 && b.signum()<=0)
                    throw new ArithmeticException();
                yield a.pow(b.intValueExact(), MC);
            }
            default -> throw new ArithmeticException();
        };
    }

    private static boolean is(Expr node, Op op) {
        return node instanceof FunctionExpr f && !ScientificFormula.isLiteral(f)
                && ScientificFormula.operation(f)==op;
    }

    private static boolean one(Expr node) {
        return node instanceof FunctionExpr f && ScientificFormula.isLiteral(f)
                && ScientificFormula.literalValue(f)==1;
    }

    private static Expr first(Expr node) { return ((FunctionExpr) node).argument(); }
    private static Expr second(Expr node) { return ((FunctionExpr) node).arguments().get(1); }

    private static Result at(Expr node, double[] point) {
        if (node instanceof VariableExpr variable) {
            int index=Integer.parseInt(variable.name().substring(1));
            if (index >= point.length) throw new IllegalArgumentException("missing coordinate");
            return finite(point[index]);
        }
        FunctionExpr f=(FunctionExpr) node;
        if (ScientificFormula.isLiteral(f)) return finite(ScientificFormula.literalValue(f));
        Op op=ScientificFormula.operation(f);
        Expr left=first(f);
        // Apply only identities that preserve the domain of every retained operand.
        if (op==Op.LOG && is(left,Op.EXP)) return at(first(left), point);
        if (op==Op.SQRT && is(left,Op.MULTIPLY) && first(left).equals(second(left))) {
            var v=at(first(left),point);
            return v.status()!=Status.FINITE ? v : finite(Math.abs(v.value().getAsDouble()));
        }
        if (op==Op.LOG && is(left,Op.ADD) && (one(first(left)) || one(second(left)))) {
            var v=at(one(first(left)) ? second(left) : first(left),point);
            if (v.status()!=Status.FINITE) return v;
            double x=v.value().getAsDouble();
            return x<=-1 ? DOMAIN : finite(Math.log1p(x));
        }
        if (op==Op.SUBTRACT && is(left,Op.EXP) && one(second(f))) {
            var v=at(first(left),point);
            return v.status()!=Status.FINITE ? v : finite(Math.expm1(v.value().getAsDouble()));
        }
        if (op==Op.DIVIDE && is(left,Op.EXP) && is(second(f),Op.EXP)) {
            return exponentialRatio(left,second(f),point);
        }
        return evaluateOperands(f,op,left,point);
    }

    private static Result exponentialRatio(Expr left,Expr right,double[] point) {
        var a=at(first(left),point);
        if (a.status()!=Status.FINITE) return a;
        var b=at(first(right),point);
        if (b.status()!=Status.FINITE) return b;
        return exponential(a.value().getAsDouble()-b.value().getAsDouble());
    }

    private static Result evaluateOperands(FunctionExpr f,Op op,Expr left,double[] point) {
        var a=at(left,point);
        if (a.status()!=Status.FINITE) return a;
        double x=a.value().getAsDouble();
        if (op==Op.EXP) return exponential(x);
        if ((op==Op.LOG && x<=0) || (op==Op.SQRT && x<0)) return DOMAIN;
        if (f.arguments().size()==1) return finite(op.evaluate(x,0));
        var b=at(second(f),point);
        if (b.status()!=Status.FINITE) return b;
        double y=b.value().getAsDouble();
        if (op==Op.DIVIDE && y==0) return DOMAIN;
        if (op==Op.POWER && ((x==0 && y<=0) || (x<0 && y!=Math.rint(y)))) return DOMAIN;
        double value=op.evaluate(x,y);
        if (value==0 && x!=0 && (op==Op.POWER || op==Op.DIVIDE || op==Op.MULTIPLY && y!=0))
            return RANGE;
        return finite(value);
    }

    private static Result exponential(double x) {
        double value=Math.exp(x);
        return value==0 ? RANGE : finite(value);
    }
}
