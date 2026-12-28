package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Optional;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.StructureSearch.*;

/** Bounded deterministic population. Validation always uses the original response. */
public final class PopulationSearch {
    private final double[][] x;
    private final double[] y,lo,hi;
    private final EquationSearchDeadline deadline;
    private record Member(ScientificFormula term,double loss) {}
    private final ArrayList<Member> pool=new ArrayList<>();
    private Proposal winner;

    private PopulationSearch(double[][] x,double[] y,EquationSearchDeadline deadline) {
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

    /** Prior proposals have priority. All passes share the caller's deadline. */
    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] prior,String text,
                                                     EquationSearchDeadline deadline) {
        var old=ModularSearch.propose(x,y,prior,text,deadline);
        if (old.isPresent()) return old;
        var p=find(x,y,prior,text,deadline);
        return p==null ? Optional.empty() : Optional.of(p.formula());
    }

    static Proposal find(double[][] x,double[] y,double[] prior,String text,EquationSearchDeadline deadline) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (y.length<10 || y.length>512 || deadline.stopRequested()) return null;
        int d=x[0].length;
        if (d<1 || d>6) return null;
        boolean integer=true,close=true,varies=false;
        for (int i=0;i<y.length;i++) {
            if (x[i].length!=d) throw new IllegalArgumentException("column count");
            for (double v:x[i]) if (!Double.isFinite(v)) return null;
            if (!Double.isFinite(y[i]) || !Double.isFinite(prior[i])) return null;
            varies |= y[i]!=y[0];
            integer &= y[i]==Math.rint(y[i]) && Math.abs(y[i])<0x1p52;
            close &= Math.abs(prior[i]-y[i])<=.01*(1+Math.abs(y[i]));
        }
        if (!varies) return null;
        var s=new PopulationSearch(x,y,deadline);
        return s.searchPopulation(text,d,integer,close);
    }

    private boolean valid(ScientificFormula f) {
        if (deadline.stopRequested()) return false;
        for (int i=0;i<y.length;i++) {
            double v=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v) || Math.abs(v-y[i])>1e-12*Math.abs(y[i])+1e-280) return false;
        }
        return FormulaDomain.finiteOn(f,lo,hi) && !deadline.stopRequested();
    }

    // Integer forward differences recover a common factorial denominator
    // without fitting ill-conditioned monomials. Require two spare abscissae.
    private ScientificFormula grid(int j) {
        if (hi[j]-lo[j]<3 || hi[j]-lo[j]>512 || Math.abs(lo[j])>1e6) return null;
        long[] a=new long[16];
        int mask=0;
        for (int i=0;i<x.length;i++) {
            double t=x[i][j]-lo[j];
            if (t!=Math.rint(t)) return null;
            if (t>=16) continue;
            int k=(int)t;
            if ((mask&(1<<k))!=0 && a[k]!=y[i]) return null;
            mask|=1<<k;
            a[k]=(long)y[i];
        }
        int n=Integer.numberOfTrailingZeros(~mask);
        if (n<4) return null;
        long denominator=1;
        int degree=0;
        try {
            for (int k=1;k<n;k++) {
                for (int i=n-1;i>=k;i--) a[i]=Math.subtractExact(a[i],a[i-1]);
                if (a[k]!=0) degree=k;
            }
            if (degree==0 || degree>n-3) return null;
            for (int k=2;k<=degree;k++) denominator*=k;
            // Expand in the original coordinate with exact checked arithmetic.
            long factor=denominator;
            for (int k=0;k<=degree;k++) {
                if (k>0) factor/=k;
                a[k]=Math.multiplyExact(factor,a[k]);
            }
            if (lo[j]!=Math.rint(lo[j])) return null;
            for (int k=degree-1;k>=0;k--) for (int i=k;i<degree;i++)
                a[i]=Math.subtractExact(a[i],Math.multiplyExact((long)lo[j]+k,a[i+1]));
        } catch (ArithmeticException overflow) { return null; }
        return gridPolynomial(j,a,degree,denominator);
    }

    // Weighted local linear regression on measurements, independent of the incumbent.
    private double[] gradient(int center) {
        int d=lo.length;
        double[][] columns=new double[d][y.length];
        double[] target=new double[y.length];
        for (int i=0;i<x.length;i++) {
            double dist=0;
            for (int j=0;j<d;j++) {
                double delta=(x[i][j]-x[center][j])/(hi[j]-lo[j]);
                dist+=delta*delta;
            }
            double w=1/(.02+dist);
            for (int j=0;j<d;j++) columns[j][i]=w*(x[i][j]-x[center][j]);
            target[i]=w*(y[i]-y[center]);
        }
        return CenteredLeastSquares.solveUncenteredFullRank(columns,target);
    }

    private void gradients() {
        for (int j=0;j<lo.length;j++) if (lo[j]==hi[j]) return;
        double[][] g=new double[3][];
        for (int i=0;i<3;i++) {
            if (deadline.stopRequested()) return;
            g[i]=gradient(i*y.length/3);
            if (g[i]==null) return;
        }
        for (int j=1;j<lo.length;j++) for (int k=0;k<j;k++) {
            double r=g[0][j]/g[0][k];
            if (!Double.isFinite(r) || Math.abs(r)<.01 || Math.abs(r)>100) continue;
            if (Math.abs(g[1][j]/g[1][k]-r)>.15*Math.abs(r)
                    || Math.abs(g[2][j]/g[2][k]-r)>.15*Math.abs(r)) continue;
            for (int q=1;q<=6;q++) {
                double p=Math.rint(q*r);
                if (p==0 || Math.abs(p/q-r)>.05*Math.abs(r)) continue;
                var z=literal(p).multiply(input(j)).add(literal(q).multiply(input(k)));
                offer(z,"gradient");
                offer(z.multiply(z),"gradient");
                offer(z.exp(),"gradient");
                offer(z.sin(),"gradient");
                break;
            }
        }
    }

    private void offer(ScientificFormula t,String stage) {
        if (winner!=null || deadline.stopRequested()) return;
        double[] v=new double[y.length];
        double u=0,b=0;
        for (int i=0;i<y.length;i++) {
            v[i]=t.applyAsDouble(x[i]);
            if (!Double.isFinite(v[i])) return;
            u+=v[i];
            b+=y[i];
        }
        u/=y.length;
        b/=y.length;
        double cov=0,var=0;
        for (int i=0;i<y.length;i++) {
            cov+=(v[i]-u)*(y[i]-b);
            var+=(v[i]-u)*(v[i]-u);
        }
        double slope=cov/var,offset=b-u*slope;
        if (!Double.isFinite(slope+offset) || slope==0) return;
        double loss=0;
        for (int i=0;i<y.length;i++) {
            double e=(slope*v[i]+offset-y[i])/(1+Math.abs(y[i]));
            loss+=Math.min(1,e*e);
        }
        if (!Double.isFinite(loss)) return;
        for (var m:pool) if (m.loss==loss) return;
        pool.add(new Member(t,loss));
        if (loss>1e-14*y.length) return;
        var a=rational(slope);
        if (a==null) return;
        var f=a.applyAsDouble(x[0])==1 ? t : a.multiply(t);
        if (!valid(f)) {
            var c=rational(offset);
            if (c==null || !valid(f=f.add(c))) return;
        }
        winner=new Proposal(f,stage);
    }

    private void evolve() {
        for (int j=0;j<lo.length;j++) {
            var t=input(j);
            offer(t,"population");
            offer(t.sin(),"population");
            offer(t.cos(),"population");
            offer(t.log(),"population");
            offer(t.multiply(t),"population");
        }
        for (int round=0;round<3 && winner==null;round++) {
            if (deadline.stopRequested()) return;
            pool.sort(Comparator.comparingDouble(Member::loss));
            if (pool.size()>6) pool.subList(6,pool.size()).clear();
            int size=pool.size();
            for (int i=0;i<size && winner==null;i++) {
                var a=pool.get(i).term;
                offer(a.exp(),"population");
                offer(a.sin(),"population");
                for (int j=0;j<i;j++) {
                    var b=pool.get(j).term;
                    offer(a.multiply(b),"population");
                    offer(a.add(b),"population");
                    offer(a.subtract(b),"population");
                    offer(a.divide(b),"population");
                }
            }
        }
    }

    private Proposal searchPopulation(String text,int d,boolean integer,boolean close) {
        if (integer) for (int j=0;j<d;j++) {
            if (deadline.stopRequested()) return null;
            var f=grid(j);
            if (f!=null && valid(f)) return new Proposal(f,"grid");
        }
        if (close && text.length()<=400 && text.indexOf('.')>=0) {
            var f=StructureSearch.jointHint(x,y,text,deadline);
            if (f!=null && valid(f)) return new Proposal(f,"joint");
        }
        if (d>=2 && y.length>=20 && !integer) gradients();
        if (winner==null && !close) evolve();
        return winner;
    }

    private ScientificFormula gridPolynomial(int j,long[] a,int degree,long denominator) {
        ScientificFormula f=null;
        for (int k=degree;k>=0;k--) {
            if (f!=null) f=f.multiply(input(j));
            if (a[k]==0) continue;
            if (Math.abs((double)a[k])>=0x1p53) return null;
            f=f==null ? literal(a[k]) : f.add(literal(a[k]));
        }
        return denominator==1 ? f : f.divide(literal(denominator));
    }
}
