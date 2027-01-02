package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.util.Optional;

/**
 * For the supported univariate subset, f(x) ~ c |x|^order with sign(c)=sign.
 * Exact integer orders only. Possible leading cancellation and other axes return empty.
 */
public record AsymptoticOrder(int order, int sign) {
    public AsymptoticOrder {
        if (sign!=1 && sign!=-1) throw new IllegalArgumentException("nonzero leading term required");
    }

    public static Optional<AsymptoticOrder> analyze(ScientificFormula f, int axis, boolean positiveInfinity) {
        if (axis<0) throw new IllegalArgumentException("axis");
        if (f.portableTree().isEmpty() || f.depth()>64 || f.boundedOperationCount()>512) return Optional.empty();
        try {
            return Optional.ofNullable(term(f.tree(),"x"+axis,positiveInfinity ? 1 : -1));
        } catch (ArithmeticException tooLarge) {
            return Optional.empty();
        }
    }

    private static AsymptoticOrder term(Expr e, String axis, int direction) {
        if (e instanceof VariableExpr v)
            return v.name().equals(axis) ? new AsymptoticOrder(1,direction) : null;
        FunctionExpr f=(FunctionExpr)e;
        if (ScientificFormula.isLiteral(f)) {
            double c=ScientificFormula.literalValue(f);
            return c==0 || !Double.isFinite(c) ? null : new AsymptoticOrder(0,c>0 ? 1 : -1);
        }
        var a=term(f.argument(),axis,direction);
        if (a==null) return null;
        Op op=ScientificFormula.operation(f);
        if (op==Op.ABS) return new AsymptoticOrder(a.order,1);
        if (op==Op.SQRT && a.sign>0 && a.order%2==0) return new AsymptoticOrder(a.order/2,1);
        if (f.arguments().size()!=2) return null;
        return binary(a,op,f.arguments().get(1),axis,direction);
    }

    private static AsymptoticOrder binary(AsymptoticOrder a,Op op,Expr r,String axis,int direction) {
        if (op==Op.POWER && r instanceof FunctionExpr n && ScientificFormula.isLiteral(n)) {
            double k=ScientificFormula.literalValue(n);
            if (Math.abs(k)>64 || k!=Math.rint(k)) return null;
            return new AsymptoticOrder(Math.multiplyExact(a.order,(int)k),k%2==0 ? 1 : a.sign);
        }
        var b=term(r,axis,direction);
        if (b==null) return null;
        if (op==Op.MULTIPLY) return new AsymptoticOrder(Math.addExact(a.order,b.order),a.sign*b.sign);
        if (op==Op.DIVIDE) return new AsymptoticOrder(Math.subtractExact(a.order,b.order),a.sign*b.sign);
        if (op==Op.SUBTRACT) b=new AsymptoticOrder(b.order,-b.sign);
        if (op!=Op.ADD && op!=Op.SUBTRACT) return null;
        if (a.order==b.order && a.sign!=b.sign) return null;
        return a.order>=b.order ? a : b;
    }
}
