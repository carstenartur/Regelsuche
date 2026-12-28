package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Profile two unknown branches with independent slopes and a shared offset.
 * Reserve every third row for a veto. Earlier proposals always take priority. */
public final class JointNoiseSearch {
    private record Branch(ScientificFormula f,double[] v,double[] centered,double mean,double norm,double cross) {}
    private record Model(Branch a,Branch b,double u,double v,double offset) {
        double prediction(int i) {
            return u*a.v[i]+v*b.v[i]+offset;
        }
        ScientificFormula formula() {
            var sum=literal(u).multiply(a.f).add(literal(v).multiply(b.f));
            return offset==0 ? sum : sum.add(literal(offset));
        }
    }

    private final double[][] x;
    private final double[] y;
    private final int n;
    private final int[] rows;
    private final double mean;
    private final ArrayList<Branch> branches=new ArrayList<>();
    private final EquationSearchDeadline deadline;

    private JointNoiseSearch(double[][] x,double[] y,int[] rows,double mean,EquationSearchDeadline deadline) {
        this.x=x;
        this.y=y;
        this.rows=rows;
        this.n=rows.length;
        this.mean=mean;
        this.deadline=deadline;
    }

    public static Optional<ScientificFormula> propose(double[][] x,double[] y,double[] prior,String text,
                                                      EquationSearchDeadline deadline) {
        var old=NoisyReconstruction.propose(x,y,prior,text,deadline);
        return old.isPresent() ? old : Optional.ofNullable(fit(x,y,prior,deadline));
    }

    static ScientificFormula fit(double[][] x,double[] y,double[] prior,EquationSearchDeadline deadline) {
        if (x.length!=y.length || y.length!=prior.length) throw new IllegalArgumentException("row count");
        if (y.length<18 || y.length>1024 || deadline.stopRequested()) return null;
        int d=x[0].length;
        if (d<1 || d>MAX_INPUTS) return null;
        double sum=0,squares=0,base=0,reserve=0;
        int n=0;
        for (int i=0;i<y.length;i++) {
            if (x[i].length!=d) throw new IllegalArgumentException("column count");
            if (!Double.isFinite(y[i]) || !Double.isFinite(prior[i])) return null;
            double e=y[i]-prior[i];
            if (i%3==0) reserve+=e*e;
            else {
                base+=e*e;
                sum+=y[i];
                squares+=y[i]*y[i];
                n++;
            }
        }
        if (!(squares>0 && base>1e-6*squares && Double.isFinite(base+reserve))) return null;
        if (squares-sum*sum/n<.002*squares) return null;
        int[] rows=new int[n];
        double[] errors=new double[n];
        for (int i=0,j=0;i<y.length;i++) if (i%3!=0) {
            rows[j]=i;
            errors[j++]=Math.abs(y[i]-prior[i]);
        }
        Arrays.sort(errors);
        if (errors[n/2]<.003*Math.sqrt(squares/n)) return null;
        return new JointNoiseSearch(x,y,rows,sum/n,deadline).search(base,reserve,squares,prior);
    }

    private void add(ScientificFormula f) {
        double[] v=new double[y.length];
        double avg=0;
        for (int i:rows) {
            v[i]=f.applyAsDouble(x[i]);
            if (!Double.isFinite(v[i])) return;
            avg+=v[i];
        }
        avg/=n;
        double[] centered=new double[n];
        int k=0;
        double norm=0,cross=0;
        for (int i:rows) {
            double a=v[i]-avg;
            centered[k++]=a;
            norm+=a*a;
            cross+=a*(y[i]-mean);
        }
        if (norm>0 && Double.isFinite(norm+Math.abs(cross))) branches.add(new Branch(f,v,centered,avg,norm,cross));
    }

    // Centering eliminates the intercept before solving the two normal equations.
    private Model solve(Branch a,Branch b,double cutoff) {
        double ab=0;
        for (int i=0;i<n;i++) ab+=a.centered[i]*b.centered[i];
        double det=a.norm*b.norm-ab*ab;
        if (!(det>1e-5*a.norm*b.norm)) return null;
        double u=(a.cross*b.norm-b.cross*ab)/det;
        double v=(b.cross*a.norm-a.cross*ab)/det;
        // The reduction in centered squared error is the scalar product
        // of the fitted slopes with the two response cross-products.
        if (u*a.cross+v*b.cross<cutoff) return null;
        return new Model(a,b,u,v,mean-u*a.mean-v*b.mean);
    }

    private double fitLoss;

    private Model select(double base,double squares) {
        int d=x[0].length;
        if (!populate(d)) return null;
        double best=Math.min(1.35*base,.016*squares);
        Model winner=null;
        for (int i=0;i<branches.size();i++) {
            if (deadline.stopRequested()) return null;
            for (int j=0;j<i;j++) {
                Model m=solve(branches.get(i),branches.get(j),squares-n*mean*mean-best-1e-9*squares);
                if (m==null) continue;
                double loss=0;
                for (int k:rows) {
                    if (loss>=best) break;
                    double e=m.prediction(k)-y[k];
                    loss+=e*e;
                }
                if (!(loss<best && loss>1e-10*squares)) continue;
                if (Math.min(m.u*m.u*m.a.norm,m.v*m.v*m.b.norm)<.6*loss) continue;
                best=loss;
                winner=m;
            }
        }
        if (winner==null || deadline.stopRequested()) return null;
        return simplifyWinner(winner,best);
    }

    private ScientificFormula search(double base,double reserve,double squares,double[] prior) {
        Model winner=select(base,squares);
        if (winner==null) return null;
        double best=fitLoss;
        int d=x[0].length;
        var f=winner.formula();
        double hold=0;
        double[] lo=x[0].clone(),hi=lo.clone();
        for (int i=0;i<y.length;i++) {
            for (int j=0;j<d;j++) {
                lo[j]=Math.min(lo[j],x[i][j]);
                hi[j]=Math.max(hi[j],x[i][j]);
            }
            if (i%3==0) {
                double e=f.applyAsDouble(x[i])-y[i];
                hold+=e*e;
            }
        }
        if (!(hold<1.1*reserve && hold<4*best*(y.length-n)/n && best+hold<base+reserve)) return null;
        if (!FormulaDomain.finiteOn(f,lo,hi) || deadline.stopRequested()) return null;
        if (!stable(winner,prior)) return null;
        // A modest extrapolation must not cross a pole or produce explosive growth.
        for (int j=0;j<d;j++) {
            double margin=.1*(hi[j]-lo[j]);
            lo[j]-=margin;
            hi[j]+=margin;
        }
        double limit=100*Math.sqrt(squares/n);
        return FormulaDomain.finiteOn(f,lo,hi,-limit,limit) && !deadline.stopRequested() ? f : null;
    }

    // Repeat the full dictionary competition. Never use the reserved rows
    // for refitting. Each fitting observation is omitted exactly once.
    private boolean stable(Model full,double[] prior) {
        int votes=0;
        for (int fold=0;fold<5;fold++) {
            if (deadline.stopRequested() || votes+5-fold<4) return false;
            int[] subset=new int[n-(n+4-fold)/5];
            double sum=0,squares=0,base=0;
            for (int j=0,k=0;j<n;j++) if (j%5!=fold) {
                int i=rows[j];
                subset[k++]=i;
                sum+=y[i];
                squares+=y[i]*y[i];
                double e=y[i]-prior[i];
                base+=e*e;
            }
            Model other=new JointNoiseSearch(x,y,subset,sum/subset.length,deadline).select(base,squares);
            if (other!=null && agrees(full.a,full.u,other.a,other.u)
                    && agrees(full.b,full.v,other.b,other.v)) votes++;
        }
        return votes>=4;
    }

    private static boolean agrees(Branch a,double u,Branch b,double v) {
        return a.f.expression().equals(b.f.expression()) && Math.abs(v-u)<=.25*Math.abs(u);
    }

    private static double snap(double a) {
        for (int d=1;d<=4;d++) {
            double v=Math.rint(a*d)/d;
            if (v!=0 && Math.abs(v-a)<.05*Math.abs(a)) return v;
        }
        return a;
    }

    private boolean populate(int d) {
        for (int i=0;i<d;i++) {
            if (deadline.stopRequested()) return false;
            var t=input(i);
            add(t);
            add(t.multiply(t));
            add(t.sqrt());
            add(t.log());
            add(t.sin());
            add(t.cos());
            add(t.exp());
            add(literal(1).divide(t));
            add(t.multiply(t).multiply(t));
        }
        for (int i=0;i<d;i++) for (int j=0;j<d && branches.size()<90;j++) {
            if (deadline.stopRequested()) return false;
            if (i==j) continue;
            var a=input(i);
            var b=input(j);
            if (i<j) add(a.multiply(b));
            add(a.divide(b));
            add(a.multiply(b.sqrt()));
            add(a.multiply(b.sin()));
        }
        return true;
    }

    private Model simplifyWinner(Model winner,double best) {
        // Prefer short coefficients only when the full fit supports rounding.
        double u=snap(winner.u),v=snap(winner.v);
        double c=mean-u*winner.a.mean-v*winner.b.mean;
        double sigma=Math.sqrt(best/n);
        c=Math.abs(c)<.5*sigma ? 0 : Math.abs(c-Math.rint(c))<.5*sigma ? Math.rint(c) : c;
        Model simple=new Model(winner.a,winner.b,u,v,c);
        double error=0;
        for (int i:rows) {
            double e=simple.prediction(i)-y[i];
            error+=e*e;
        }
        fitLoss=best;
        return error<=1.2*best ? simple : winner;
    }
}
