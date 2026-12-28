package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Bounded inverse search with branch recovery and fit-local sufficient statistics. */
public final class AdaptiveInverseCandidates implements EquationCandidateProvider {
    private static final long CAP = 3_000_000;
    @Override public String id() { return dual ? "adaptive_inverse_dual_v1" : "adaptive_inverse_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    private final boolean siblings, branches, robust, adaptive, dual;

    public AdaptiveInverseCandidates() { this(true,true,true,true); }

    AdaptiveInverseCandidates(boolean siblings,boolean branches,boolean robust,boolean adaptive) {
        this(siblings,branches,robust,adaptive,false);
    }

    /** Share the trigonometric branch allowance between wide and local anchors. */
    public static AdaptiveInverseCandidates dualAnchors() {
        return new AdaptiveInverseCandidates(true,true,true,true,true);
    }

    private AdaptiveInverseCandidates(boolean siblings,boolean branches,boolean robust,boolean adaptive,boolean dual) {
        this.dual=dual;
        this.siblings=siblings;
        this.branches=branches;
        this.robust=robust;
        this.adaptive=adaptive;
    }

    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        var s=new Search(c,Math.min(units,CAP),deadline);
        s.run();
        var out=s.best==null ? List.<ScientificFormula>of() : List.of(s.best);
        return new Generation(out,Optional.of(new EquationGenerationEvidence(id(),"adaptive-inverse/v1",
                s.status,EquationCandidateWorkBudget.GENERATION_UNIT,units,Math.min(units,CAP)-s.left,
                Map.of("cap",CAP,"sample",(long)N,"depth",2L),
                Map.of("proposed",(long)out.size(),"paths",s.paths,"pairs",s.pairs,"lifts",s.lifts,
                        "reused",s.reused,"refined",s.refined),
                s.status.equals("COMPLETED") ? Set.of() : Set.of(s.status))));
    }

    private static final int N=24;
    private record Atom(ScientificFormula f,double[] values,double mean,double norm) {}
    private record Path(double[] target,double[] derivative,
                        java.util.function.UnaryOperator<ScientificFormula> restore,int depth,boolean hasSibling) {}
    private record Pair(Atom u,Atom v,double[] coefficients,double error) {}

    private final class Search {
        final double[][] x;
        final double[] y;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final List<Atom> atoms=new ArrayList<>();
        final List<Path> queue=new ArrayList<>();
        double[][] gram;
        double scale,bestError=Double.POSITIVE_INFINITY;
        ScientificFormula best;
        long left,paths,pairs,lifts,reused,refined;
        String status="COMPLETED";

        Search(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
            x=c.measurements();
            y=c.targets();
            budget=c.budget();
            this.deadline=deadline;
            left=units;
        }

        boolean spend(long cost) {
            if (!status.equals("COMPLETED") || bestError==0) return false;
            if (deadline.stopRequested()) status="CANCELLED";
            else if (cost>left) status="GENERATION_LIMIT";
            else {
                left-=cost;
                return true;
            }
            return false;
        }

        int row(int i) { return (int)((long)i*y.length/N); }

        void run() {
            if (!spend(0) || y.length<N || budget.maxCandidates()==0 || !spend(3L*y.length)) return;
            double mean=Arrays.stream(y).average().orElseThrow();
            for (double t:y) scale=Math.hypot(scale,t-mean);
            if (!(scale>0 && Double.isFinite(scale))) return;
            int width=Math.min(6,x[0].length);
            if (branches) {
                for (int j=1;j<width;j++) for (int i=0;i<j;i++) {
                    if (!spend(0)) return;
                    lift(i,j);
                }
            }
            for (int j=0;j<width;j++) {
                var u=input(j);
                for (var f:List.of(u,u.sin(),u.cos(),u.log(),u.sqrt(),u.exp(),literal(1).divide(u),
                        literal(1).divide(u.sin()),u.multiply(u))) add(f);
            }
            gram=new double[atoms.size()][atoms.size()];
            double[] target=new double[N],d=new double[N];
            Arrays.fill(d,1);
            for (int i=0;i<N;i++) target[i]=y[row(i)];
            queue.add(new Path(target,d,f->f,0,false));
            for (int k=0;k<queue.size() && spend(0);k++) {
                var p=queue.get(k);
                paths++;
                Pair fit=screen(p);
                if (fit!=null && fit.error<.01) verify(p,fit);
                if (p.depth<2 && spend(0)) expand(p);
            }
        }

        void add(ScientificFormula f) {
            if (!spend(N*(2L*f.operationCount()+2))) return;
            double[] a=new double[N];
            double mean=0,norm=0;
            for (int i=0;i<N;i++) {
                a[i]=f.applyAsDouble(x[row(i)]);
                if (!finite(a[i])) return;
                mean+=a[i]/N;
            }
            for (double t:a) norm=Math.hypot(norm,t-mean);
            if (norm>1e-14) atoms.add(new Atom(f,a,mean,norm));
        }

        void expand(Path p) {
            for (int op=0;op<4;op++) step(p,op,null);
            // Allow either ordering of an outer link and an unknown sibling subtree.
            if (siblings && !p.hasSibling) {
                for (var a:atoms) {
                    if (!spend(0)) return;
                    step(p,4,a);
                    step(p,5,a);
                }
            }
        }

        void step(Path p,int op,Atom a) {
            if (!spend(5L*N)) return;
            double[] t=new double[N],d=new double[N];
            for (int i=0;i<N;i++) {
                double z=p.target[i],s=p.derivative[i];
                switch (op) {
                    case 0 -> { t[i]=Math.log(z); d[i]=s/z; }
                    case 1 -> { t[i]=.5*(Math.log1p(z)-Math.log1p(-z)); d[i]=s/(1-z*z); }
                    case 2 -> {
                        if (Math.abs(z)>=Math.PI/2) return;
                        t[i]=Math.tan(z);
                        d[i]=s*(1+t[i]*t[i]);
                    }
                    case 3 -> { t[i]=Math.asin(z); d[i]=s/Math.sqrt(1-z*z); }
                    case 4 -> { t[i]=z-a.values[i]; d[i]=s; }
                    default -> {
                        if (Math.abs(a.values[i])<1e-12) return;
                        t[i]=z/a.values[i];
                        d[i]=s/a.values[i];
                    }
                }
                if (!finite(t[i]) || !finite(d[i]) || d[i]==0) return;
            }
            queue.add(new Path(t,d,f->p.restore.apply(switch(op) {
                case 0 -> f.exp();
                case 1 -> f.tanh();
                case 2 -> f.atan();
                case 3 -> f.sin();
                case 4 -> f.add(a.f);
                default -> f.multiply(a.f);
            }),p.depth+1,p.hasSibling || op>=4));
        }

        // Screen all two-coordinate affine fits using normalized, centered projections.
        Pair screen(Path p) {
            int m=atoms.size();
            if (!spend((long)N*(m+2))) return null;
            double mean=Arrays.stream(p.target).average().orElseThrow(),norm=0;
            for (double t:p.target) norm=Math.hypot(norm,t-mean);
            if (!(norm>0)) return null;
            double[] corr=new double[m];
            Integer[] order=new Integer[m];
            for (int i=0;i<m;i++) {
                order[i]=i;
                var u=atoms.get(i);
                corr[i]=dot(u,p.target,mean,norm);
            }
            if (adaptive) Arrays.sort(order,java.util.Comparator.comparingDouble(i->-Math.abs(corr[i])));
            Pair winner=null;
            for (int l=0;l<m;l++) for (int k=l+1;k<m;k++) {
                int i=order[l],j=order[k];
                Atom u=atoms.get(i),v=atoms.get(j);
                double g=gram[i][j];
                if (!spend(10)) return winner;
                if (g==0) {
                    if (!spend(N)) return winner;
                    g=dot(u,v.values,v.mean,v.norm);
                    if (adaptive) gram[i][j]=gram[j][i]=g;
                } else reused++;
                pairs++;
                double det=1-g*g;
                if (det<1e-10) continue;
                double b=(corr[i]-g*corr[j])/det,c=(corr[j]-g*corr[i])/det;
                double error=Math.max(0,1-b*corr[i]-c*corr[j]);
                if (winner==null || error<winner.error) {
                    b*=norm/u.norm;
                    c*=norm/v.norm;
                    winner=new Pair(u,v,new double[]{mean-b*u.mean-c*v.mean,b,c},error);
                    if (adaptive && error<1e-14) return winner;
                }
            }
            return winner;
        }

        void verify(Path p,Pair fit) {
            var u=fit.u;
            var v=fit.v;
            var c=fit.coefficients;
            if (robust && fit.error>1e-14) {
                for (int round=0;round<4;round++) {
                    if (!spend(20L*N)) return;
                    double[] r=new double[N];
                    for (int i=0;i<N;i++) r[i]=Math.abs((p.target[i]-c[0]-c[1]*u.values[i]-c[2]*v.values[i])/p.derivative[i]);
                    var sorted=r.clone();
                    Arrays.sort(sorted);
                    double cutoff=Math.max(1e-14,2*sorted[N/2]);
                    double[][] a=new double[3][N];
                    double[] b=new double[N];
                    for (int i=0;i<N;i++) {
                        double w=Math.sqrt(cutoff/Math.max(cutoff,r[i]))/Math.max(1e-12,Math.abs(p.derivative[i]));
                        a[0][i]=w;
                        a[1][i]=w*u.values[i];
                        a[2][i]=w*v.values[i];
                        b[i]=w*p.target[i];
                    }
                    c=CenteredLeastSquares.solveUncenteredFullRank(a,b);
                    refined++;
                    if (c==null) return;
                }
            }
            if (!Arrays.stream(c).allMatch(AdaptiveInverseCandidates::finite)) return;
            accept(p.restore.apply(affine(c,u.f,v.f)));
        }

        void accept(ScientificFormula f) {
            if (f.depth()+2>budget.maxDepth()
                    || !ScientificFormulaFit.assessStructure(f,x[0].length,y.length,budget).eligible()
                    || !spend((2L*f.operationCount()+4)*y.length)) return;
            double err=0;
            boolean exact=true;
            for (int i=0;i<y.length;i++) {
                double r=Math.abs(f.applyAsDouble(x[i])-y[i]);
                if (!Double.isFinite(r)) return;
                if (r>1e-10+1e-8*Math.abs(y[i])) exact=false;
                err=Math.hypot(err,r);
            }
            double score=exact ? 0 : err/scale;
            if (score<bestError && score<.05 && FormulaRangeProbe.accepts(f,x,y,this::spend)) {
                best=f;
                bestError=score;
            }
        }

        // Three non-collinear anchors determine an affine phase once their branches are fixed.
        void lift(int j,int k) {
            if (!spend(5L*N*N)) return;
            double[] a=new double[N],b=new double[N];
            for (int i=1;i<N;i++) {
                a[i]=x[row(i)][j]-x[0][j];
                b[i]=x[row(i)][k]-x[0][k];
            }
            Anchor wide=widest(a,b);
            if (wide==null) return;
            Anchor near=null;
            if (dual) {
                if (!spend(5L*N*N)) return;
                near=nearest(a,b,Math.abs(wide.det)/16);
            }
            for (int op=0;op<3;op++) {
                double origin=principal(op,y[0]);
                if (!Double.isFinite(origin)) continue;
                if (op==2) {
                    enumerate(j,k,op,origin,wide,0,2,2);
                } else if (near==null || near.equals(wide)) {
                    enumerate(j,k,op,origin,wide,0,14,14);
                } else {
                    // Same 196 branch pairs per operator: 8*8 + 11*12.
                    enumerate(j,k,op,origin,wide,3,11,11);
                    enumerate(j,k,op,origin,near,1,12,13);
                }
                if (!spend(0)) return;
            }
        }

        void enumerate(int j,int k,int op,double origin,Anchor anchor,int from,int endM,int endN) {
            for (int m=from;m<endM;m++) for (int n=from;n<endN;n++) {
                if (!spend(24)) return;
                int s=anchor.s,t=anchor.t;
                double p=branch(op,y[row(s)],m)-origin,q=branch(op,y[row(t)],n)-origin;
                double u=(p*anchor.b[t]-q*anchor.b[s])/anchor.det;
                double v=(q*anchor.a[s]-p*anchor.a[t])/anchor.det;
                if (!finite(u) || !finite(v)) continue;
                lifts++;
                if (!matchesPhase(anchor,op,origin,u,v)) continue;
                double offset=origin-u*x[0][j]-v*x[0][k];
                if (!finite(offset)) continue;
                var h=affine(new double[]{offset,u,v},input(j),input(k));
                accept(op==0 ? h.sin() : op==1 ? h.cos() : h.multiply(h));
            }
        }

        boolean matchesPhase(Anchor anchor,int op,double origin,double u,double v) {
            for (int i=1;i<N;i++) {
                if (!spend(6)) return false;
                double z=origin+u*anchor.a[i]+v*anchor.b[i];
                double value=op==0 ? Math.sin(z) : op==1 ? Math.cos(z) : z*z;
                if (!(Math.abs(value-y[row(i)])<=1e-9+1e-8*Math.abs(y[row(i)]))) return false;
            }
            return true;
        }
    }

    private record Anchor(double[] a,double[] b,int s,int t,double det) {}

    private static Anchor widest(double[] a,double[] b) {
        double det=0;
        int s=0,t=0;
        for (int i=1;i<N;i++) for (int l=1;l<i;l++) {
            double d=a[l]*b[i]-a[i]*b[l];
            if (Math.abs(d)>Math.abs(det)) { det=d; s=l; t=i; }
        }
        return det==0 || !Double.isFinite(det) ? null : new Anchor(a,b,s,t,det);
    }

    private static Anchor nearest(double[] a,double[] b,double minimum) {
        double[] radius=new double[N];
        for (int i=1;i<N;i++) radius[i]=a[i]*a[i]+b[i]*b[i];
        double best=Double.POSITIVE_INFINITY;
        Anchor result=null;
        for (int i=1;i<N;i++) for (int l=1;l<i;l++) {
            double d=a[l]*b[i]-a[i]*b[l];
            double r=Math.max(radius[l],radius[i]);
            if (d!=0 && Double.isFinite(d) && Math.abs(d)>=minimum && r<best) {
                result=new Anchor(a,b,l,i,d);
                best=r;
            }
        }
        return result;
    }

    private static double principal(int op,double z) {
        return op==0 ? Math.asin(z) : op==1 ? Math.acos(z) : Math.sqrt(z);
    }

    private static double branch(int op,double z,int index) {
        double base=principal(op,z);
        if (index%2==1) base=op==0 ? Math.PI-base : -base;
        return op==2 ? base : base+2*Math.PI*(index/2-3);
    }

    private static ScientificFormula affine(double[] c,ScientificFormula u,ScientificFormula v) {
        return literal(c[0]).add(literal(c[1]).multiply(u)).add(literal(c[2]).multiply(v));
    }

    private static double dot(Atom u,double[] values,double mean,double norm) {
        double sum=0;
        for (int i=0;i<N;i++) sum+=(u.values[i]-u.mean)*(values[i]-mean);
        return sum/(u.norm*norm);
    }

    private static boolean finite(double t) { return Double.isFinite(t) && Math.abs(t)<1e24; }
}
