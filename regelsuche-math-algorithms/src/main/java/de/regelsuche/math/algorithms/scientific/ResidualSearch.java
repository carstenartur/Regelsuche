package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Optional;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Optional algebraic reconstruction and bounded recursive residual search. */
public final class ResidualSearch {
    record Proposal(ScientificFormula formula,String stage) {}
    private record Atom(ScientificFormula f,double[] values) {}
    private final double[][] x;
    private final double[] y;
    private final EquationSearchDeadline deadline;
    private final ArrayList<Atom> atoms=new ArrayList<>();
    private int remaining=500;

    private ResidualSearch(double[][] x,double[] y,EquationSearchDeadline deadline) {
        this.x=x;
        this.y=y;
        this.deadline=deadline;
    }

    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] prior,String text,
                                                     EquationSearchDeadline deadline) {
        var old=JointNoiseSearch.propose(x,y,prior,text,deadline);
        if (old.isPresent()) return old;
        var p=find(x,y,prior,text,deadline);
        return p==null ? Optional.empty() : Optional.of(p.formula);
    }

    static Proposal find(double[][] x,double[] y,double[] prior,String text,EquationSearchDeadline deadline) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (y.length<10 || y.length>256 || deadline.stopRequested()) return null;
        int d=x[0].length;
        if (d<1 || d>MAX_INPUTS) return null;
        boolean integral=true,close=true;
        for (int i=0;i<y.length;i++) {
            if (x[i].length!=d) throw new IllegalArgumentException("column count");
            if (!Double.isFinite(y[i]) || !Double.isFinite(prior[i])) return null;
            integral &= y[i]==Math.rint(y[i]);
            close &= Math.abs(prior[i]-y[i])<=1e-4*Math.abs(y[i])+1e-9;
        }
        boolean exact=true;
        for (int i=0;i<y.length;i++) exact &= y[i]==prior[i];
        if (exact && !text.contains("abs(") && !text.contains("Abs(") && text.indexOf('.')<0) return null;
        return recover(x,y,prior,text,deadline,d,integral,close);
    }

    // Convert a Newton expansion to the monomial basis, collect like
    // powers, then reconstruct small rational coefficients before replay.
    private ScientificFormula polynomial(int column) {
        double[] z=new double[10],a=new double[10];
        int n=0;
        outer: for (int i=0;i<y.length && n<10;i++) {
            double t=x[i][column];
            if (!Double.isFinite(t)) return null;
            for (int j=0;j<n;j++) if (t==z[j]) continue outer;
            z[n]=t;
            a[n++]=y[i];
        }
        if (n<5) return null;
        for (int k=1;k<n;k++) for (int i=n-1;i>=k;i--)
            a[i]=(a[i]-a[i-1])/(z[i]-z[i-k]);
        for (int i=n-2;i>=0;i--) for (int k=i;k<n-1;k++) a[k]-=z[i]*a[k+1];
        return monomials(a,n,column);
    }

    private void add(ScientificFormula f) {
        double[] v=new double[3];
        for (int i=0;i<3;i++) {
            v[i]=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v[i])) return;
        }
        atoms.add(new Atom(f,v));
    }

    // A three-row match is only a proposal. Backtrack after a failed replay.
    private ScientificFormula decompose(double[] target,int depth) {
        if (--remaining<0 || deadline.stopRequested()) return null;
        for (Atom a:atoms) {
            if (matches(target,a.values)) return a.f;
        }
        if (depth==0) return null;
        double[] next=new double[3];
        for (Atom a:atoms) {
            for (int mode=0;mode<3;mode++) {
                if (remaining<=0 || deadline.stopRequested()) return null;
                if (!residual(target,a,mode,next)) continue;
                var b=decompose(next,depth-1);
                if (b==null) continue;
                var f=mode==0 ? a.f.add(b) : mode==1 ? a.f.multiply(b) : a.f.subtract(b);
                if (depth<2 || valid(f)) return f;
            }
        }
        return null;
    }

    private static boolean matches(double[] a,double[] b) {
        for (int i=0;i<3;i++) if (Math.abs(a[i]-b[i])>1e-9*(1+Math.abs(a[i]))) return false;
        return true;
    }

    private boolean valid(ScientificFormula f) {
        double[] lo=x[0].clone(),hi=lo.clone();
        for (int i=0;i<y.length;i++) {
            double v=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v) || Math.abs(v-y[i])>1e-12*Math.abs(y[i])+1e-280) return false;
            for (int j=0;j<lo.length;j++) {
                lo[j]=Math.min(lo[j],x[i][j]);
                hi[j]=Math.max(hi[j],x[i][j]);
            }
        }
        boolean varying=false;
        for (int i=1;i<y.length;i++) if (y[i]!=y[0]) varying=true;
        return varying && !deadline.stopRequested() && FormulaDomain.finiteOn(f,lo,hi)
                && ResolvedTerms.visible(f.tree(),x,n->!deadline.stopRequested());
    }

    private static Proposal recover(double[][] x,double[] y,double[] prior,String text,
        EquationSearchDeadline deadline,int d,boolean integral,boolean close) {
        var run=new ResidualSearch(x,y,deadline);
        if (integral || close && text.contains("**")) {
            for (int j=0;j<d;j++) {
                if (deadline.stopRequested()) return null;
                var f=run.polynomial(j);
                if (f!=null && run.valid(f)) return new Proposal(f,"normalized");
            }
        }
        if (d>5 || !(integral || close) || deadline.stopRequested()) return null;
        double worst=0;
        for (int i=0;i<y.length;i++) worst=Math.max(worst,Math.abs(y[i]-prior[i])/(Math.abs(y[i])+1e-280));
        if (worst<1e-11 && !text.contains("abs(") && !text.contains("Abs(")) return null;
        for (int j=0;j<d;j++) run.add(input(j));
        for (int j=0;j<d;j++) {
            var t=input(j);
            run.add(t.multiply(t));
            run.add(t.log());
            run.add(t.sqrt());
            run.add(t.sin());
            run.add(t.cos());
            run.add(t.exp());
            run.add(literal(1).divide(t));
        }
        var f=run.decompose(y,2);
        return f!=null && run.valid(f) ? new Proposal(f,"residual") : null;
    }

    private static ScientificFormula monomials(double[] a,int n,int column) {
        ScientificFormula f=null;
        var t=input(column);
        int degree=-1;
        for (int i=n-1;i>=0;i--) {
            if (Math.abs(a[i])<1e-7) continue;
            if (i>=n-2 || !Double.isFinite(a[i]) || Math.abs(a[i])>1e6) return null;
            int k=1;
            while (k<=120 && Math.abs(a[i]*k-Math.rint(a[i]*k))>1e-5*k) k++;
            if (k>120 || Math.rint(a[i]*k)==0) return null;
            var coefficient=literal(Math.rint(a[i]*k));
            if (k>1) coefficient=coefficient.divide(literal(k));
            var term=i==0 ? coefficient : coefficient.multiply(i==1 ? t : t.pow(literal(i)));
            f=f==null ? term : f.add(term);
            degree=Math.max(degree,i);
        }
        return degree>=2 ? f : null;
    }

    private static boolean residual(double[] target,Atom a,int mode,double[] next) {
        boolean ok=true;
        for (int i=0;i<3;i++) {
            double u=a.values[i];
            next[i]=mode==0 ? target[i]-u : mode==1 ? target[i]/u : u-target[i];
            ok &= Double.isFinite(next[i]);
        }
        return ok;
    }
}
