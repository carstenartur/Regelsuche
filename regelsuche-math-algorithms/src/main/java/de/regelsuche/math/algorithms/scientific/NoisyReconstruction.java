package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Optional multivariate recovery from noisy observations. The previous
 * selector sees all rows first. The reserve checks the additional search
 * only and is not an independent evaluation of the incumbent. */
public final class NoisyReconstruction {
    private static final Op[] JOINS={Op.ADD,Op.SUBTRACT,Op.MULTIPLY,Op.DIVIDE};
    private static final Op[] OUTER={Op.SQRT,Op.LOG,Op.SIN,Op.COS,Op.EXP};
    private record Term(int column,ScientificFormula formula,double[] values) {}
    private final ArrayList<Term> terms=new ArrayList<>();
    private final double[][] x;
    private final double[] y,prior;
    private final EquationSearchDeadline deadline;
    private final int fit;
    private final double scale;
    private double best,radius;

    private void bound(double value) {
        best=value;
        // A single uncapped error already rules out the full candidate.
        radius=best>=.25 ? Double.POSITIVE_INFINITY : Math.sqrt(best)*scale*1.00000001;
        if (radius<Double.MIN_NORMAL) radius=Double.POSITIVE_INFINITY;
    }
    private ScientificFormula winner;

    private NoisyReconstruction(double[][] x,double[] y,double[] prior,double scale,EquationSearchDeadline deadline) {
        this.x=x;
        this.y=y;
        this.prior=prior;
        this.scale=scale;
        this.deadline=deadline;
        fit=y.length-(y.length+2)/3;
        innerValues=new double[fit];
    }

    /** Preserve earlier proposals and use one deadline throughout. */
    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] incumbent,String expression,
                                                      EquationSearchDeadline deadline) {
        var existing=MultivariateReconstruction.propose(x,y,incumbent,expression,deadline);
        if (existing.isPresent()) return existing;
        return Optional.ofNullable(search(x,y,incumbent,deadline));
    }

    static ScientificFormula search(double[][] x,double[] y,double[] prior,EquationSearchDeadline deadline) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (y.length<18 || y.length>1024 || deadline.stopRequested()) return null;
        int d=x[0].length;
        if (d<2 || d>MAX_INPUTS) return null;
        double scale=0;
        int n=0;
        for (int i=0;i<y.length;i++) {
            if (x[i].length!=d) throw new IllegalArgumentException("column count");
            if (!Double.isFinite(y[i]) || !Double.isFinite(prior[i])) return null;
            for (double v:x[i]) if (!Double.isFinite(v)) return null;
            if (i%3!=0) {
                scale=Math.hypot(scale,y[i]);
                n++;
            }
        }
        if (!(scale>0 && Double.isFinite(scale))) return null;
        return new NoisyReconstruction(x,y,prior,scale/Math.sqrt(n),deadline).run();
    }

    private void add(int j,ScientificFormula f) {
        double[] v=new double[fit];
        int k=0;
        for (int i=0;i<y.length;i++) if (i%3!=0) {
            double value=f.applyAsDouble(x[i]);
            if (!Double.isFinite(value)) return;
            v[k++]=value;
        }
        terms.add(new Term(j,f,v));
    }

    // Only materialise improving expressions. The capped loss limits the
    // influence of outliers while allowing early rejection of poor shapes.
    // All prefix joins of one pair use the same inner values. Populate only
    // the prefix actually reached before the monotone loss bound fires.
    private final double[] innerValues;
    private int computed;

    private void trial(Term a,Term b,Op op,Op outer,Term prefix,Op join) {
        double loss=0;
        for (int k=0;k<fit;k++) {
            int i=k+1+k/2;
            if (k==computed) innerValues[computed++]=op.evaluate(a.values[k],b.values[k]);
            double v=innerValues[k];
            if (outer!=null) v=outer.evaluate(v,0);
            if (join!=null) v=join.evaluate(prefix.values[k],v);
            if (!Double.isFinite(v)) return;
            double e=(v-y[i])/scale;
            loss+=Math.min(.25,e*e);
            if (loss>=best) return;
        }
        var f=a.formula.binary(op,b.formula);
        if (outer!=null) f=f.unary(outer);
        if (join!=null) f=prefix.formula.binary(join,f);
        bound(loss);
        winner=f;
    }

    private ScientificFormula run() {
        double[] residuals=new double[fit];
        double base=0;
        for (int k=0;k<fit;k++) {
            int i=k+1+k/2;
            double v=Math.abs(y[i]-prior[i])/scale;
            residuals[k]=v;
            base+=Math.min(.25,v*v);
        }
        Arrays.sort(residuals);
        if (residuals[fit/2]<1e-9) return null;
        bound(Math.min(.015*fit,2.4*base));
        int d=x[0].length;
        for (int j=0;j<d;j++) add(j,input(j));
        for (int j=0;j<d;j++) {
            var t=input(j);
            for (var op:OUTER) add(j,t.unary(op));
            add(j,t.multiply(t));
            add(j,literal(1).divide(t));
            add(j,literal(-1).multiply(t).exp());
        }
        for (int j=0;j<d;j++) {
            var t=input(j);
            add(j,t.add(t));
            add(j,t.sqrt().multiply(literal(2)));
            add(j,literal(1).add(t));
            add(j,literal(1).subtract(t));
            add(j,literal(1).divide(t.sqrt()));
        }
        int budget=32000;
        for (int i=0;i<terms.size() && budget>0;i++) {
            Term a=terms.get(i);
            for (int j=0;j<terms.size() && budget>0;j++) {
                if (deadline.stopRequested()) return null;
                Term b=terms.get(j);
                budget-=joinTerms(i,j,d,a,b);
            }
        }
        return validateWinner(d,base);
    }

    private ScientificFormula validateWinner(int d,double base) {
        if (winner==null || deadline.stopRequested()) return null;
        double hold=0,previous=0;
        double[] low=x[0].clone(),high=x[0].clone();
        for (int i=0;i<y.length;i++) {
            for (int j=0;j<d;j++) {
                low[j]=Math.min(low[j],x[i][j]);
                high[j]=Math.max(high[j],x[i][j]);
            }
            if (i%3!=0) continue;
            double e=(winner.applyAsDouble(x[i])-y[i])/scale;
            double p=(prior[i]-y[i])/scale;
            if (!Double.isFinite(e)) return null;
            hold+=Math.min(.25,e*e);
            previous+=Math.min(.25,p*p);
        }
        if (!(hold<2.6*previous && hold<(y.length-fit)*Math.min(.024,6*best/fit+1e-20))) return null;
        // When the residual is large, comparable fits are ambiguous.
        // Require independent improvement on each partition.
        if (best+hold>.0004*y.length && !(best<.7*base && hold<.7*previous)) return null;
        double signed=0,sum=0,peak=0,change=0;
        for (int i=0;i<y.length;i++) {
            double v=winner.applyAsDouble(x[i]);
            double e=(v-y[i])/scale;
            signed+=e;
            sum+=e*e;
            peak=Math.max(peak,e*e);
            change=Math.max(change,Math.abs((v-prior[i])/scale));
        }
        if (!(sum>1e-20 && sum<.016*y.length && peak<.5*sum && signed*signed<5*sum
                && change>1e-10 && best+hold<1.85*(base+previous))) return null;
        if (!FormulaDomain.finiteOn(winner,low,high) || SubtreeJoin.riskyLog(winner.tree())
                || !ResolvedTerms.visible(winner.tree(),x,n->!deadline.stopRequested())) return null;
        return verifyDependence(d);
    }

    private ScientificFormula verifyDependence(int d) {
        // Repeated variables can cancel. Verify dependence on at least two
        // coordinates by perturbing one input at a time within its range.
        int active=0;
        for (int j=0;j<d;j++) {
            if (deadline.stopRequested()) return null;
            for (int i=0;i<Math.min(12,y.length);i++) {
                double[] probe=x[i].clone();
                probe[j]=x[(i+1)%x.length][j];
                double delta=winner.applyAsDouble(probe)-winner.applyAsDouble(x[i]);
                if (Double.isFinite(delta) && Math.abs(delta)>1e-9*scale) {
                    if (++active==2) return winner;
                    break;
                }
            }
        }
        return null;
    }

    private int joinTerms(int i,int j,int d,Term a,Term b) {
        int cost=0;
        boolean mixed=a.column!=b.column;
        for (var op:JOINS) {
            if (i>j && (op==Op.ADD || op==Op.MULTIPLY)) continue;
            computed=0;
            if (mixed) trial(a,b,op,null,null,null);
            cost++;
            if (i>=d && j>=d || !mixed && i==j) continue;
            if (mixed) for (var outer:OUTER) trial(a,b,op,outer,null,null);
            cost+=OUTER.length;
            int width=i<d && j<d ? terms.size() : Math.min(terms.size(),7*d);
            double inner=op.evaluate(a.values[0],b.values[0]);
            if (!Double.isFinite(inner)) continue;
            cost+=joinThirdTerm(a,b,op,mixed,width,inner);
        }
        return cost;
    }

    private int joinThirdTerm(Term a,Term b,Op op,boolean mixed,int width,double inner) {
        int cost=0;
        for (int k=0;k<width;k++) {
            Term h=terms.get(k);
            if (!mixed && h.column==a.column) continue;
            double v=h.values[0];
            if (Math.abs(v+inner-y[1])<=radius) trial(a,b,op,null,h,Op.ADD);
            if (Math.abs(v*inner-y[1])<=radius) trial(a,b,op,null,h,Op.MULTIPLY);
            if (Math.abs(v/inner-y[1])<=radius) trial(a,b,op,null,h,Op.DIVIDE);
            if (Math.abs(v-inner-y[1])<=radius) trial(a,b,op,null,h,Op.SUBTRACT);
            cost+=4;
        }
        return cost;
    }
}
