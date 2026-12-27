package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Optional;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.StructureSearch.*;

/** Bounded, per-fit bank of shared sampled subexpressions. */
public final class ModularSearch {
    private record Term(ScientificFormula f,double[] values) {}
    private final ArrayList<Term> bank=new ArrayList<>();
    private final double[][] x;
    private final double[] y,lo,hi;
    private final EquationSearchDeadline deadline;

    private ModularSearch(double[][] x,double[] y,EquationSearchDeadline deadline) {
        this.x=x;
        this.y=y;
        this.deadline=deadline;
        lo=x[0].clone();
        hi=lo.clone();
        for (var row:x) for (int j=0;j<lo.length;j++) {
            lo[j]=Math.min(lo[j],row[j]);
            hi[j]=Math.max(hi[j],row[j]);
        }
    }

    /** Extend the previous selector without overriding its proposals. */
    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] prior,String text,
                                                     EquationSearchDeadline deadline) {
        var existing=StructureSearch.propose(x,y,prior,text,deadline);
        if (existing.isPresent()) return existing;
        var p=find(x,y,prior,text,deadline);
        return p==null ? Optional.empty() : Optional.of(p.formula());
    }

    static Proposal find(double[][] x,double[] y,double[] prior,String text,EquationSearchDeadline deadline) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (y.length<10 || y.length>512 || deadline.stopRequested()) return null;
        int d=x[0].length;
        if (d<1 || d>5) return null;
        boolean discrete=true,close=true,varies=false;
        for (int i=0;i<y.length;i++) {
            if (x[i].length!=d) throw new IllegalArgumentException("column count");
            if (!Double.isFinite(y[i]) || !Double.isFinite(prior[i])) return null;
            varies |= y[i]!=y[0];
            discrete &= y[i]==Math.rint(y[i]);
            close &= Math.abs(prior[i]-y[i])<=1e-5*(1+Math.abs(y[i]));
            if (!discrete && !close) return null;
            for (double v:x[i]) if (!Double.isFinite(v)) return null;
        }
        if (!varies) return null;
        return proposeStructure(x,y,text,deadline,d,discrete,close);
    }

    private Term store(ScientificFormula f) {
        double[] values=new double[y.length];
        for (int i=0;i<y.length;i++) values[i]=f.applyAsDouble(x[i]);
        var term=new Term(f,values);
        bank.add(term);
        return term;
    }

    private Term combine(Term a,Op op,Term b) {
        double[] values=new double[y.length];
        for (int i=0;i<values.length;i++) values[i]=op.evaluate(a.values[i],b==null ? 0 : b.values[i]);
        var term=new Term(b==null ? a.f.unary(op) : a.f.binary(op,b.f),values);
        bank.add(term);
        return term;
    }

    private boolean valid(ScientificFormula f) {
        if (deadline.stopRequested()) return false;
        for (int i=0;i<y.length;i++) {
            double v=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v) || Math.abs(v-y[i])>1e-12*Math.abs(y[i])+1e-280) return false;
        }
        return FormulaDomain.finiteOn(f,lo,hi) && !deadline.stopRequested();
    }

    // Successive first differences cancel the intercept. Require a fourth
    // distinct coordinate beyond the three used to estimate the base.
    private ScientificFormula geometric(Term t) {
        if (deadline.stopRequested()) return null;
        int a=-1,b=-1,c=-1,e=-1;
        for (int i=0;i<y.length;i++) {
            double v=t.values[i];
            if (a<0 || v<t.values[a]) { e=c; c=b; b=a; a=i; }
            else if (v>t.values[a]) {
                if (b<0 || v<t.values[b]) { e=c; c=b; b=i; }
                else if (v>t.values[b]) {
                    if (c<0 || v<t.values[c]) { e=c; c=i; }
                    else if (v>t.values[c]) e=i;
                }
            }
        }
        return geometricFit(t,a,b,c,e);
    }

    // Refine a scale and intercept on the same cached column. Omit a
    // unit factor and test a zero intercept before adjusting both.
    private ScientificFormula fit(Term t,int a,int b) {
        double u=t.values[a],v=t.values[b];
        if (!Double.isFinite(u+v) || u==v) return null;
        var m=rational((y[b]-y[a])/(v-u));
        if (m==null) return null;
        double slope=m.applyAsDouble(x[a]);
        if (slope==0) return null;
        var scaled=slope==1 ? t.f : m.multiply(t.f);
        if (valid(scaled)) return scaled;
        var offset=rational(Math.fma(-slope,u,y[a]));
        if (offset==null) return null;
        var f=scaled.add(offset);
        return valid(f) ? f : null;
    }

    // Probe the surrogate only. A gradient relation is a proposal, never
    // evidence of equality with the unknown target.
    private double derivative(ScientificFormula f,int i,int j) {
        var row=x[i].clone();
        double h=1e-5*Math.max(1,Math.abs(row[j]));
        row[j]=x[i][j]+h;
        double a=f.applyAsDouble(row);
        row[j]=x[i][j]-h;
        return (a-f.applyAsDouble(row))/(2*h);
    }

    private Proposal symmetry(ScientificFormula hint) {
        for (int j=0;j<lo.length;j++) for (int k=0;k<j;k++) {
            if (deadline.stopRequested()) return null;
            var z=symmetricTerm(hint,j,k);
            if (z==null) continue;
            int b=distinctRow(z);
            if (b==y.length) continue;
            var f=geometric(z);
            if (f!=null) return new Proposal(f,"symmetry");
            f=fit(z,0,b);
            if (f!=null) return new Proposal(f,"symmetry");
            Term exponent=z;
            for (int depth=1;depth<=2;depth++) {
                if (deadline.stopRequested()) return null;
                exponent=combine(exponent,Op.EXP,null);
                f=fit(exponent,0,b);
                if (f!=null) return new Proposal(f,"symmetry");
            }
            f=periodicOrSquare(z,b);
            if (f!=null) return new Proposal(f,"symmetry");
        }
        return null;
    }

    private static Proposal proposeStructure(double[][] x,double[] y,String text,
        EquationSearchDeadline deadline,int d,boolean discrete,boolean close) {
        boolean abs=text.contains("bs(");
        boolean inspect=text.length()<=320 && (abs || d>1 && (text.contains("exp(") || text.contains("sin(")));
        if (!discrete && !inspect) return null;
        var s=new ModularSearch(x,y,deadline);
        for (int j=0;j<d;j++) s.store(input(j));
        if (discrete) {
            for (int j=0;j<d;j++) {
                var f=s.geometric(s.bank.get(j));
                if (f!=null) return new Proposal(f,"geometric");
            }
        }
        if (!close || !inspect) return null;
        var hint=signedHint(x,y,text,deadline);
        if (hint==null) return null;
        if (abs && !hint.expression().contains("abs(") && s.valid(hint)) return new Proposal(hint,"signed");
        return s.symmetry(hint);
    }

    private ScientificFormula geometricFit(Term t,int a,int b,int c,int e) {
        if (e<0 || y[b]==y[a]) return null;
        double h=t.values[b]-t.values[a];
        if (h!=t.values[c]-t.values[b]) return null;
        double base=Math.pow((y[c]-y[b])/(y[b]-y[a]),1/h);
        if (!(base>0 && base<=1e6 && Math.abs(base-1)>1e-6)) return null;
        var q=rational(base);
        if (q==null) return null;
        return fit(combine(store(q),Op.POWER,t),a,b);
    }

    private Term symmetricTerm(ScientificFormula hint,int j,int k) {
        boolean sum=true,diff=true,product=true;
        for (int i=0;i<3;i++) {
            double a=derivative(hint,i,j),b=derivative(hint,i,k);
            if (!Double.isFinite(a+b) || a==0 || b==0) { sum=diff=product=false; break; }
            sum &= Math.abs(a-b)<1e-6*Math.abs(a);
            diff &= Math.abs(a+b)<1e-6*Math.abs(a);
            product &= Math.abs(x[i][j]*a-x[i][k]*b)<1e-6*Math.abs(x[i][j]*a);
        }
        if (!sum && !diff && !product) return null;
        return combine(bank.get(j),sum ? Op.ADD : diff ? Op.SUBTRACT : Op.MULTIPLY,bank.get(k));
    }

    private int distinctRow(Term z) {
        int b=1;
        while (b<y.length && z.values[b]==z.values[0]) b++;
        return b;
    }

    private ScientificFormula periodicOrSquare(Term z,int b) {
        var f=fit(combine(z,Op.SIN,null),0,b);
        if (f==null) f=fit(combine(z,Op.MULTIPLY,z),0,b);
        return f;
    }
}
