package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.Objects;

/**
 * Sound but incomplete normalization over the reals on the common domain.
 * A sign must be a caller guarantee, never a guess from sampled inputs.
 * No comparison of sampled values is a proof.
 */
public final class DomainEquivalence {
    public enum Sign { UNKNOWN, POSITIVE, NONNEGATIVE, NEGATIVE, NONPOSITIVE, ZERO }
    private final Sign[] axes;

    public DomainEquivalence(Sign... axes) {
        if (axes.length==0 || axes.length>MAX_INPUTS) throw new IllegalArgumentException("dimensions");
        this.axes=axes.clone();
        for (Sign sign:this.axes) Objects.requireNonNull(sign);
    }
    private static boolean op(Expr node,Op operator) {
        return node instanceof FunctionExpr f && !isLiteral(f) && operation(f)==operator;
    }
    private static boolean number(Expr node,double value) {
        return node instanceof FunctionExpr f && isLiteral(f) && literalValue(f)==value;
    }
    private Sign sign(Expr node) {
        if(node instanceof VariableExpr v) return axes[Integer.parseInt(v.name().substring(1))];
        var f=(FunctionExpr) node;
        if(isLiteral(f))return literalValue(f)>0?Sign.POSITIVE:literalValue(f)<0?Sign.NEGATIVE:Sign.ZERO;
        if(op(f,Op.EXP))return Sign.POSITIVE;
        if(op(f,Op.SQRT)||op(f,Op.ABS)||square(f))return Sign.NONNEGATIVE;
        return Sign.UNKNOWN;
    }
    private static boolean square(Expr e) {
        if(!(e instanceof FunctionExpr f))return false;
        return (op(f,Op.MULTIPLY) && f.argument().equals(f.arguments().get(1)))
            || (op(f,Op.POWER) && number(f.arguments().get(1),2));
    }
    private Expr absolute(Expr node) {
        return switch(sign(node)) {
            case POSITIVE, NONNEGATIVE, ZERO -> node;
            case NEGATIVE, NONPOSITIVE -> literal(-1).multiply(fromPortableTree(node,axes.length)).tree();
            case UNKNOWN -> fromPortableTree(node,axes.length).abs().tree();
        };
    }
    private Expr reduce(Expr node) {
        if(!(node instanceof FunctionExpr f) || isLiteral(f))return node;
        var args=f.arguments().stream().map(this::reduce).toList();
        var a=args.getFirst();
        if(op(f,Op.ABS))return absolute(a);
        if(op(f,Op.SQRT) && square(a))return absolute(((FunctionExpr)a).argument());
        if(op(f,Op.LOG) && op(a,Op.EXP))return ((FunctionExpr)a).argument();
        if(op(f,Op.EXP) && op(a,Op.LOG) && sign(((FunctionExpr)a).argument())==Sign.POSITIVE)
            return ((FunctionExpr)a).argument();
        if(op(f,Op.DIVIDE) && a.equals(args.get(1)) && (sign(a)==Sign.POSITIVE||sign(a)==Sign.NEGATIVE))
            return literalTree(1);
        if(op(f,Op.POWER) && number(args.get(1),2) && op(a,Op.SQRT)) {
            var inner=((FunctionExpr)a).argument();
            if(sign(inner)==Sign.POSITIVE||sign(inner)==Sign.NONNEGATIVE||sign(inner)==Sign.ZERO)return inner;
        }
        return new FunctionExpr(f.name(),args);
    }
    public ScientificFormula normal(ScientificFormula f) {
        var root=f.portableTree().orElseThrow();
        fromPortableTree(root,axes.length);
        return fromPortableTree(reduce(root),axes.length);
    }
    public boolean provenEqual(ScientificFormula a,ScientificFormula b) {
        return normal(a).tree().equals(normal(b).tree());
    }
}
