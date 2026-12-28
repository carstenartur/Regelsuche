package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.function.LongPredicate;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** An additive operand invisible throughout fitting cannot justify extrapolation.
 * Applied only to new proposals. A rejection terminates this optional stage. */
final class ResolvedTerms {
    private ResolvedTerms() {}

    static boolean visible(Expr node,double[][] x,LongPredicate charge) {
        if (!(node instanceof FunctionExpr f) || isLiteral(f)) return true;
        if (!charge.test(8)) return false;
        for (var child:f.arguments()) if (!visible(child,x,charge)) return false;
        if (operation(f)!=Op.ADD && operation(f)!=Op.SUBTRACT) return true;
        for (var child:f.arguments()) {
            if (child instanceof FunctionExpr value && isLiteral(value) && literalValue(value)==0) return true;
        }
        int nodes=FormulaTreeOps.nodes(node);
        if (!charge.test(16L*nodes)) return false;
        var a=fromPortableTree(f.argument(),x[0].length);
        var b=fromPortableTree(f.arguments().get(1),x[0].length);
        for (var row:x) {
            if (!charge.test(nodes+8)) return false;
            double left=Math.abs(a.applyAsDouble(row));
            double right=Math.abs(b.applyAsDouble(row));
            if (Math.min(left,right)>1e-10*Math.max(left,right)) return true;
        }
        return false;
    }

    // Reject a persistent one-sided error beyond a rounding unit on every row.
    static boolean balanced(ScientificFormula f,double[][] x,double[] y,LongPredicate charge) {
        int work=FormulaTreeOps.nodes(f.tree())+6;
        int direction=0;
        for (int i=0;i<y.length;i++) {
            if (!charge.test(work)) return false;
            double error=f.applyAsDouble(x[i])-y[i];
            if (Math.abs(error)<=Math.ulp(y[i])) return true;
            int sign=error>0 ? 1 : -1;
            if (direction==-sign) return true;
            direction=sign;
        }
        return false;
    }
}
