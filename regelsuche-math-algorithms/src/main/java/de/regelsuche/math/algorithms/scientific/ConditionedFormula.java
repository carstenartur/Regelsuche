package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/** Bounded real identities and explicitly separate continuous extensions. */
public final class ConditionedFormula {
    private ConditionedFormula() {}

    private static boolean op(Expr e, Op kind) {
        return e instanceof FunctionExpr f && !ScientificFormula.isLiteral(f)
                && ScientificFormula.operation(f)==kind;
    }

    private static boolean literal(Expr e, double v) {
        return e instanceof FunctionExpr f && ScientificFormula.isLiteral(f)
                && ScientificFormula.literalValue(f)==v;
    }

    private static Expr left(Expr e) { return ((FunctionExpr)e).argument(); }
    private static Expr right(Expr e) { return ((FunctionExpr)e).arguments().get(1); }
    private static FunctionExpr make(Op kind, Expr... args) {
        return new FunctionExpr(kind.name().toLowerCase(java.util.Locale.ROOT), List.of(args));
    }

    private static Expr rewrite(Expr node) {
        if (!(node instanceof FunctionExpr f) || ScientificFormula.isLiteral(f)) return node;
        var kind = ScientificFormula.operation(f);
        Expr a = rewrite(left(node));
        if (kind==Op.LOG && op(a,Op.EXP)) return left(a);
        if (kind==Op.SQRT && op(a,Op.MULTIPLY) && left(a).equals(right(a)))
            return make(Op.ABS,left(a));
        if (f.arguments().size()==1) return make(kind,a);
        Expr b = rewrite(right(node));
        if (kind==Op.DIVIDE && op(a,Op.EXP) && op(b,Op.EXP))
            return make(Op.EXP,make(Op.SUBTRACT,left(a),left(b)));
        if (kind==Op.POWER && op(a,Op.EXP) && literal(b,-1))
            return make(Op.EXP,make(Op.MULTIPLY,b,left(a)));
        return make(kind,a,b);
    }

    /** Returns only structurally different candidates. Never cancels a denominator. */
    public static Optional<ScientificFormula> alternative(ScientificFormula f, int columns) {
        if (f.portableTree().isEmpty() || f.depth()>64 || f.boundedOperationCount()>512) return Optional.empty();
        Expr candidate = rewrite(f.tree());
        if (candidate.equals(f.tree())) return Optional.empty();
        try {
            return Optional.of(ScientificFormula.fromPortableTree(candidate,columns));
        } catch (IllegalArgumentException outsideArchive) {
            return Optional.empty();
        }
    }

    private static boolean zero(Expr e, double[] x) {
        return e instanceof VariableExpr v && x[Integer.parseInt(v.name().substring(1))]==0;
    }

    // Only constants, coordinates, sqrt(coordinate) and their sums/products
    // are admitted as finite continuous factors on the nonnegative side.
    private static boolean regular(Expr e, double[] x) {
        if (e instanceof VariableExpr) return true;
        if (ScientificFormula.isLiteral((FunctionExpr)e)) return true;
        if (op(e,Op.SQRT) && left(e) instanceof VariableExpr v)
            return x[Integer.parseInt(v.name().substring(1))]>=0;
        return (op(e,Op.ADD) || op(e,Op.SUBTRACT) || op(e,Op.MULTIPLY))
                && regular(left(e),x) && regular(right(e),x);
    }

    private static boolean decay(Expr e, double[] x) {
        if (op(e,Op.ADD)) return decay(left(e),x) && regular(right(e),x)
                || regular(left(e),x) && decay(right(e),x);
        if (!op(e,Op.MULTIPLY) || !(left(e) instanceof FunctionExpr c)
                || !ScientificFormula.isLiteral(c) || !(ScientificFormula.literalValue(c)<0)) return false;
        Expr r=right(e);
        return op(r,Op.DIVIDE) && literal(left(r),1) && op(right(r),Op.SQRT)
                && zero(left(right(r)),x);
    }

    /** A limit, never an assertion that the original expression is defined there. */
    public static OptionalDouble extension(ScientificFormula f, double[] x) {
        if (RealFormulaEvaluation.evaluate(f,x).status()!=RealFormulaEvaluation.Status.DOMAIN)
            return OptionalDouble.empty();
        Expr e=f.tree();
        if (op(e,Op.DIVIDE) && zero(right(e),x)) {
            Expr a=left(e), b=right(e);
            if (a.equals(b) || op(a,Op.SIN) && left(a).equals(b)
                    || op(a,Op.SUBTRACT) && op(left(a),Op.EXP) && left(left(a)).equals(b)
                    && literal(right(a),1)) return OptionalDouble.of(1);
        }
        if (op(e,Op.MULTIPLY) && op(left(e),Op.EXP) && regular(left(left(e)),x)) e=right(e);
        if (op(e,Op.EXP) && decay(left(e),x)) return OptionalDouble.of(0);
        return OptionalDouble.empty();
    }
}
