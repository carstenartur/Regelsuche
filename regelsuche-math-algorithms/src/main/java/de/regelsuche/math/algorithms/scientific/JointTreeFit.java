package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Joint nonlinear least squares on literal occurrences. Power exponents that
 * are already small integers are structural and stay fixed. */
public final class JointTreeFit {
    private JointTreeFit() {}
    private static ScientificFormula build(Expr node,int d,double[] p,int[] cursor,List<Double> seed,boolean fixed) {
        if(!(node instanceof FunctionExpr f))return fromPortableTree(node,d);
        if(isLiteral(f)) {
            double v=literalValue(f);
            if(fixed && v==Math.rint(v) && Math.abs(v)<=64)return literal(v);
            if(p==null){seed.add(v);return literal(v);}
            return literal(p[cursor[0]++]);
        }
        var a=build(f.argument(),d,p,cursor,seed,false);
        if(f.arguments().size()==1)return a.unary(operation(f));
        return a.binary(operation(f),build(f.arguments().get(1),d,p,cursor,seed,operation(f)==Op.POWER));
    }
    private static double error(ScientificFormula f,double[][] x,double[] y,int fold) {
        double value=0;
        for(int i=0;i<y.length;i++)if((i%5==4?1:0)==fold){
            double e=(f.applyAsDouble(x[i])-y[i])/(1+Math.abs(y[i]));
            value+=e*e;
        }
        return Double.isFinite(value)?value:Double.POSITIVE_INFINITY;
    }

    /** Levenberg-Marquardt with central differences and QR on the augmented Jacobian. */
    public static ScientificFormula fit(ScientificFormula f,double[][] x,double[] y,EquationSearchDeadline clock) {
        if(f.portableTree().isEmpty() || f.boundedOperationCount()>34 || y.length<12)return f;
        int d=x[0].length;
        var params=new ArrayList<Double>();
        build(f.tree(),d,null,null,params,false);
        int n=params.size();
        if(n==0||n>10||n*2>=y.length)return f;
        double[] p=params.stream().mapToDouble(Double::doubleValue).toArray();
        double lambda=1e-6,loss=error(f,x,y,0);
        var best=f;
        var current=f;
        double holdout=error(f,x,y,1);
        for(int pass=0;pass<15 && !clock.stopRequested() && loss>1e-30;pass++) {
            double[][] cols=new double[n][y.length+n];
            double[] target=new double[y.length+n];
            for(int i=0;i<y.length;i++)if(i%5!=4)
                target[i]=(y[i]-current.applyAsDouble(x[i]))/(1+Math.abs(y[i]));
            if(!differentiate(f,x,y,p,cols,lambda,clock))return best;
            var update=IntervalCoefficientSearch.solve(cols,target);
            if(update==null)return best;
            var q=p.clone();
            for(int j=0;j<n;j++) {
                q[j]+=update[j].center();
                if(!Double.isFinite(q[j]))return best;
            }
            var trial=build(f.tree(),d,q,new int[1],null,false);
            double newLoss=error(trial,x,y,0);
            if(newLoss<loss) {
                current=trial;p=q;loss=newLoss;lambda*=.15;
                double check=error(trial,x,y,1);
                if(check<=holdout){best=trial;holdout=check;}
            } else lambda*=10;
        }
        return best;
    }

    private static boolean differentiate(ScientificFormula f,double[][] x,double[] y,double[] p,
        double[][] cols,double lambda,EquationSearchDeadline clock) {
        int n=p.length,d=x[0].length;
        for(int j=0;j<n;j++) {
            if(clock.stopRequested())return false;
            double before=p[j],h=5e-6*(1+Math.abs(before));
            if(!Double.isFinite(before+h))return false;
            p[j]=before+h;
            var plus=build(f.tree(),d,p,new int[1],null,false);
            p[j]=before-h;
            var minus=build(f.tree(),d,p,new int[1],null,false);
            p[j]=before;
            double norm=0;
            for(int i=0;i<y.length;i++)if(i%5!=4) {
                double v=(plus.applyAsDouble(x[i])-minus.applyAsDouble(x[i]))/(2*h*(1+Math.abs(y[i])));
                cols[j][i]=v;norm+=v*v;
            }
            cols[j][y.length+j]=Math.sqrt(lambda*(1+norm));
        }
        return true;
    }
}
