package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.Optional;

/** Factor one exact shared logarithm from an exponential. No numerical base guessing. */
public final class PowerCanonicalizer {
    private PowerCanonicalizer() {}
    private record Factor(double base,ScientificFormula exponent) {}
    private static boolean op(Expr node,Op kind) {
        return node instanceof FunctionExpr f && !isLiteral(f) && operation(f)==kind;
    }
    private static Factor factor(Expr e,int d) {
        if(!(e instanceof FunctionExpr f) || isLiteral(f))return null;
        if(op(e,Op.LOG) && f.argument() instanceof FunctionExpr b && isLiteral(b) && literalValue(b)>0)
            return new Factor(literalValue(b),literal(1));
        if(f.arguments().size()!=2)return null;
        var left=f.argument();
        var right=f.arguments().get(1);
        var a=factor(left,d);
        if(op(e,Op.ADD)||op(e,Op.SUBTRACT)) {
            var b=factor(right,d);
            if(a==null || b==null || a.base!=b.base)return null;
            return new Factor(a.base,op(e,Op.ADD)?a.exponent.add(b.exponent):a.exponent.subtract(b.exponent));
        }
        if(a!=null && op(e,Op.DIVIDE))
            return new Factor(a.base,a.exponent.divide(fromPortableTree(right,d)));
        if(op(e,Op.MULTIPLY)) {
            if(a!=null)return new Factor(a.base,a.exponent.multiply(fromPortableTree(right,d)));
            var b=factor(right,d);
            if(b!=null)return new Factor(b.base,b.exponent.multiply(fromPortableTree(left,d)));
        }
        return null;
    }
    private static Expr rewrite(Expr node,int d) {
        if(!(node instanceof FunctionExpr f)||isLiteral(f))return node;
        if(op(f,Op.EXP)) {
            var fact=factor(f.argument(),d);
            if(fact!=null)return literal(fact.base).pow(fact.exponent).tree();
        }
        return new FunctionExpr(f.name(),f.arguments().stream().map(child->rewrite(child,d)).toList());
    }
    public static Optional<ScientificFormula> canonical(ScientificFormula f,int d) {
        if(f.portableTree().isEmpty() || f.operationCount()>48)return Optional.empty();
        var tree=rewrite(f.tree(),d);
        if(tree.equals(f.tree()))return Optional.empty();
        return Optional.of(fromPortableTree(tree,d));
    }
}
