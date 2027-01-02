package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Optional paired refinement on training observations only. */
public final class IntervalCoefficientSearch {
    public record Estimate(double center, double radius) {
        public Estimate {
            if (!Double.isFinite(center) || !Double.isFinite(radius) || radius<0)
                throw new IllegalArgumentException("Invalid coefficient interval");
        }

        /** First unambiguous low-denominator fraction. Keep short decimal literals intact. */
        public Optional<ScientificFormula> rational(int maxDenominator) {
            if (maxDenominator<1 || maxDenominator>4096) throw new IllegalArgumentException("Denominator");
            if (Math.abs(center)>1e8 || radius>.005) return Optional.empty();
            for(int q=1;q<=maxDenominator;q++) {
                double lo=Math.ceil(Math.nextDown((center-radius)*q));
                double hi=Math.floor(Math.nextUp((center+radius)*q));
                if (lo>hi) continue;
                if (lo<hi) return Optional.empty();
                if (lo==hi) {
                    double v=lo/q;
                    if (Math.abs(v-center)>radius+2*Math.ulp(center)) continue;
                    if (q==1 || Math.rint(v*1e6)==v*1e6) return Optional.of(literal(v));
                    return Optional.of(literal(lo).divide(literal(q)));
                }
            }
            return Optional.empty();
        }
    }

    public record Proposal(ScientificFormula formula, String source) {}
    private final ExactStructureSearch exact=new ExactStructureSearch();
    private final ValidationGuidedSearch rescue=new ValidationGuidedSearch();
    private static final ExactStructureSearch.Options LINEAR=new ExactStructureSearch.Options(true,true,false);

    private static boolean op(Expr node, Op o) {
        return node instanceof FunctionExpr t && !isLiteral(t) && operation(t)==o;
    }

    private static boolean constant(Expr e) {
        if (!(e instanceof FunctionExpr f)) return false;
        if (isLiteral(f)) return true;
        for(var child:f.arguments()) if(!constant(child))return false;
        return true;
    }

    // Treat coefficients as unknowns. Keep each nonlinear factor as a typed basis function.
    private static void collect(Expr node,int d,List<ScientificFormula> terms) {
        if (terms.size()>8 || constant(node))return;
        if (node instanceof FunctionExpr f) {
            if (op(node,Op.ADD) || op(node,Op.SUBTRACT)) {
                for (var child:f.arguments())collect(child,d,terms);
                return;
            }
            if (op(node,Op.MULTIPLY) || op(node,Op.DIVIDE)) {
                var a=f.argument();
                var b=f.arguments().get(1);
                if (constant(b)) {collect(a,d,terms);return;}
                if (constant(a) && op(node,Op.MULTIPLY)) {collect(b,d,terms);return;}
            }
        }
        for(var term:terms)if(term.tree().equals(node))return;
        terms.add(fromPortableTree(node,d));
    }

    private static double dot(double[] a,double[] b) {
        double s=0;
        for(int i=0;i<a.length;i++)s=Math.fma(a[i],b[i],s);
        return s;
    }

    /** Reorthogonalized QR. The radius combines fitting residuals and numerical precision.
     * It is a selection heuristic, not a calibrated coverage guarantee. */
    static Estimate[] solve(double[][] columns,double[] target) {
        int n=columns.length,m=target.length;
        if(n==0 || m<=n+2)return null;
        var q=new double[n][];
        var r=new double[n][n];
        var beta=new double[n];
        for(int j=0;j<n;j++) {
            q[j]=columns[j].clone();
            double norm=Math.sqrt(dot(q[j],q[j]));
            if(!(norm>0) || !Double.isFinite(norm))return null;
            for(int pass=0;pass<2;pass++) for(int k=0;k<j;k++) {
                double a=dot(q[j],q[k]);
                r[k][j]+=a;
                for(int i=0;i<m;i++)q[j][i]-=a*q[k][i];
            }
            r[j][j]=Math.sqrt(dot(q[j],q[j]));
            if(!(r[j][j]>1e-10*norm))return null;
            for(int i=0;i<m;i++)q[j][i]/=r[j][j];
            beta[j]=dot(q[j],target);
        }
        var inverse=backSubstitute(r,beta,n);
        if(inverse==null)return null;
        var residual=target.clone();
        for(int j=0;j<n;j++)for(int i=0;i<m;i++)residual[i]-=columns[j][i]*beta[j];
        double sigma=Math.sqrt(dot(residual,residual)/(m-n));
        double floor=32*Math.ulp(Math.sqrt(dot(target,target)/m));
        if(!Double.isFinite(sigma+floor))return null;
        var result=new Estimate[n];
        for(int j=0;j<n;j++) {
            double spread=Math.sqrt(dot(inverse[j],inverse[j]));
            double radius=4*Math.max(floor,sigma)*spread+16*Math.ulp(beta[j]);
            if(!Double.isFinite(radius))return null;
            result[j]=new Estimate(beta[j],radius);
        }
        return result;
    }

    private static ScientificFormula regression(ScientificFormula f,double[][] x,double[] y,
                                                 EquationSearchDeadline deadline) {
        var terms=new ArrayList<ScientificFormula>();
        terms.add(literal(1));
        collect(f.tree(),x[0].length,terms);
        int n=terms.size(),m=y.length-y.length/5;
        if (n<2 || n>8 || m<3*n || deadline.stopRequested())return null;
        var columns=new double[n][m];
        var target=new double[m];
        for(int i=0,k=0;i<y.length;i++)if(i%5!=4) {
            target[k]=y[i];
            for(int j=0;j<n;j++)columns[j][k]=terms.get(j).applyAsDouble(x[i]);
            k++;
        }
        var estimates=solve(columns,target);
        if(estimates==null || deadline.stopRequested())return null;
        ScientificFormula sum=null;
        int snapped=0;
        for(int j=0;j<n;j++) {
            var e=estimates[j];
            var fraction=e.rational(256);
            ScientificFormula c;
            if(fraction.isPresent()) { c=fraction.get();snapped++; }
            else {
                double rounded=Math.rint(e.center*1e6)/1e6;
                c=Math.abs(rounded-e.center)<=e.radius ? literal(rounded) : ExactStructureSearch.recognize(e.center);
            }
            double v=c.applyAsDouble(x[0]);
            if(v==0)continue;
            var t=j==0?c:v==1?terms.get(j):c.multiply(terms.get(j));
            sum=sum==null?t:sum.add(t);
        }
        if(snapped==0 || sum==null || sum.boundedOperationCount()>f.boundedOperationCount()+3)return null;
        return sum;
    }

    private static double peak(ScientificFormula f,double[][] x,double[] y,int fold) {
        double max=0;
        for(int i=0;i<y.length;i++) if((i%5==4 ? 1:0)==fold) {
            double e=Math.abs(f.applyAsDouble(x[i])-y[i])/(1+Math.abs(y[i]));
            if(!Double.isFinite(e))return Double.POSITIVE_INFINITY;
            max=Math.max(max,e);
        }
        return max;
    }

    private static boolean sensitive(Expr e) {
        if(!(e instanceof FunctionExpr f))return false;
        if(isLiteral(f))return Math.abs(literalValue(f))>1e3;
        for(var child:f.arguments())if(sensitive(child))return true;
        return false;
    }

    // Only re-fit smooth nonlinear models with an actual, reproducible residual.
    private static boolean curved(Expr e) {
        if(!(e instanceof FunctionExpr f) || isLiteral(f))return false;
        if((op(e,Op.SIN)||op(e,Op.COS)||op(e,Op.TANH)||op(e,Op.EXP))
                && !constant(f.argument()) && f.argument() instanceof FunctionExpr)return true;
        for(var child:f.arguments())if(curved(child))return true;
        return false;
    }

    public Optional<Proposal> refine(double[][] x,double[] y,ScientificFormula incumbent,
                                     List<ScientificFormula> trees,EquationSearchDeadline clock) {
        EquationCandidateContext.checkObservations(x,y);
        if(y.length<10 || clock.stopRequested() || incumbent.portableTree().isEmpty())
            return Optional.empty();
        var tree=incumbent.tree();
        // Ill-conditioned exponents can hide large changes near underflow.
        // Never change their sign assumptions or rounded coefficients on tiny errors alone.
        if(op(tree,Op.EXP) && sensitive(tree) && incumbent.boundedOperationCount()>10) {
            if(incumbent.boundedOperationCount()>24)return Optional.empty();
            return rescue.refine(x,y,incumbent,trees,32,clock).proposal()
                    .map(f -> new Proposal(f,"validation"));
        }
        var previous=exact.refine(x,y,incumbent,trees,LINEAR,clock);
        if(previous.isPresent()) {
            var p=previous.get();
            return Optional.of(new Proposal(p.formula(),p.source()));
        }
        return refineCoefficients(x,y,incumbent,clock);
    }

    private static double[][] backSubstitute(double[][] r,double[] beta,int n) {
        var inverse=new double[n][n];
        for(int j=n-1;j>=0;j--) {
            inverse[j][j]=1;
            for(int k=j+1;k<n;k++) {
                beta[j]-=r[j][k]*beta[k];
                for(int h=k;h<n;h++)inverse[j][h]-=r[j][k]*inverse[k][h];
            }
            beta[j]/=r[j][j];
            for(int h=j;h<n;h++)inverse[j][h]/=r[j][j];
            if(!Double.isFinite(beta[j]))return null;
        }
        return inverse;
    }

    private Optional<Proposal> refineCoefficients(double[][] x,double[] y,ScientificFormula incumbent,
        EquationSearchDeadline clock) {
        var tree=incumbent.tree();
        if(y.length<15 || incumbent.boundedOperationCount()>42 || clock.stopRequested())return Optional.empty();
        double a=peak(incumbent,x,y,0),b=peak(incumbent,x,y,1);
        if(!Double.isFinite(a+b) || Math.max(a,b)<2e-15 || Math.max(a,b)>.1)return Optional.empty();
        if(x[0].length>=2 && Math.max(a,b)<1e-4) {
            var r=regression(incumbent,x,y,clock);
            if(r!=null && !clock.stopRequested()) {
                double fit=peak(r,x,y,0),check=peak(r,x,y,1);
                if(fit<=Math.min(1e-12,.2*a+1e-15) && check<=Math.min(1e-12,.2*b+1e-15)
                        && Math.max(fit,check)<.25*Math.max(a,b))
                    return Optional.of(new Proposal(r,"interval"));
            }
        }
        if (clock.stopRequested() || Math.min(a,b)<1e-8 || Math.max(a,b)>8*Math.min(a,b)
                || !curved(tree) || sensitive(tree) || incumbent.boundedOperationCount()>16 || y.length<30)
            return Optional.empty();
        var fitted=ExactStructureSearch.fit(incumbent,x,y,clock);
        if(clock.stopRequested())return Optional.empty();
        var f=ExactStructureSearch.rewrite(fitted.tree(),x[0].length,LINEAR);
        if(f.boundedOperationCount()<=incumbent.boundedOperationCount()+8 && peak(f,x,y,0)<1e-12 && peak(f,x,y,1)<1e-12)
            return Optional.of(new Proposal(f,"nonlinear"));
        return Optional.empty();
    }
}
