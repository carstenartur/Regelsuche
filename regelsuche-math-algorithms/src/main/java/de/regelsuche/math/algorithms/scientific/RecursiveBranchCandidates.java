package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;

/**
 * Searches two nonlinear blocks and recursively adds functions of prior blocks.
 * A block is evaluated once per sample. Descendants contribute to the derivatives
 * of their ancestors. The exported ordinary tree can be refitted independently.
 */
public final class RecursiveBranchCandidates implements EquationCandidateProvider {
    private static final int SAMPLE = 48;
    private static final int WIDTH = 16;
    private static final int OUTPUT = 6;
    private final int extensions;

    public RecursiveBranchCandidates() { this(2); }

    /** Zero keeps joint coefficient estimation but suppresses child expansion. */
    public RecursiveBranchCandidates(int extensions) {
        if (extensions < 0 || extensions > 3) throw new IllegalArgumentException("Expected 0..3 extensions");
        this.extensions = extensions;
    }

    @Override public String id() { return "recursive_branches_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        return generateBranches(c,units,deadline,false);
    }

    Generation generateBranches(EquationCandidateContext c,long units,EquationSearchDeadline deadline,boolean adaptive) {
        var search = new Search(c,units,deadline);
        search.adaptive=adaptive;
        search.execute(extensions);
        var evidence = new EquationGenerationEvidence(id(),"recursive-branches/v1",search.status,
                EquationCandidateWorkBudget.GENERATION_UNIT,units,units-search.remaining,
                Map.of("extensions",(long)extensions,"sample",(long)SAMPLE,"beam",(long)WIDTH),
                search.adaptive
                    ? Map.of("fits",search.fits,"children",search.children,"deferred",search.deferred ? 1L : 0L,
                            "proposed",(long)search.out.size())
                    : Map.of("fits",search.fits,"children",search.children,"proposed",(long)search.out.size()),
                search.status.equals("COMPLETED") ? Set.of() : Set.of(search.status));
        return new Generation(search.out,Optional.of(evidence));
    }

    private enum Function {
        SIN(Math::sin,Math::cos,ScientificFormula::sin),
        ATAN(Math::atan,t -> 1/(1+t*t),ScientificFormula::atan),
        TANH(Math::tanh,t -> 1-Math.pow(Math.tanh(t),2),ScientificFormula::tanh),
        COS(Math::cos,t -> -Math.sin(t),ScientificFormula::cos);
        final DoubleUnaryOperator value, derivative;
        final UnaryOperator<ScientificFormula> apply;
        Function(DoubleUnaryOperator value, DoubleUnaryOperator derivative, UnaryOperator<ScientificFormula> apply) {
            this.value=value;
            this.derivative=derivative;
            this.apply=apply;
        }
    }

    private record Atom(ScientificFormula formula,double[] v) {}
    private record Block(Atom a,Atom b,Function fn) {}
    private record Child(int parent,Atom axis,Function fn) {}
    private record Target(double[] v, double norm, UnaryOperator<ScientificFormula> restore) {}
    private record Model(Target target,Block left,Block right,List<Child> extra) {}
    private record Fit(Model model,double[] p,double score) {}

    private static final class Search {
        final double[][] x;
        final double[] y;
        final int n,d;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final List<Atom> atoms = new ArrayList<>();
        final List<ScientificFormula> out = new ArrayList<>();
        final List<Fit> beam = new ArrayList<>();
        long remaining,fits,children;
        boolean adaptive, deferred;
        String status = "COMPLETED";
        double scale;

        Search(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
            x=c.measurements();
            y=c.targets();
            d=x[0].length;
            n=Math.min(SAMPLE,y.length);
            budget=c.budget();
            this.deadline=deadline;
            remaining=units;
        }

        boolean spend(long cost) {
            if (!status.equals("COMPLETED") || out.size()>=Math.min(OUTPUT,budget.maxCandidates())) return false;
            if (deadline.stopRequested()) status="CANCELLED";
            else if (cost>remaining) status="GENERATION_LIMIT";
            else {
                remaining-=cost;
                return true;
            }
            return false;
        }

        void execute(int extensions) {
            if (n<24 || budget.maxIterations()==0 || !spend(y.length)) return;
            scale=Arrays.stream(y).map(Math::abs).max().orElseThrow();
            for (int j=0;j<d;j++) atom(input(j));
            for (int j=0;j<d;j++) for (int k=j;k<d;k++) atom(input(j).multiply(input(k)));
            if (atoms.size()!=d+d*(d+1)/2) return;
            if (d==1) atom(input(0).multiply(input(0)).multiply(input(0)));
            if (atoms.size()<3) return;
            seed(t -> t,f -> f);
            seed(t -> .5*(Math.log1p(t)-Math.log1p(-t)),ScientificFormula::tanh);
            seed(Math::asin,ScientificFormula::sin);
            seed(Math::log,ScientificFormula::exp);
            // Do not expand poorly fitting parents when a competing search can use the remainder.
            if (adaptive && out.isEmpty() && (beam.isEmpty() || beam.getFirst().score > .10)) {
                deferred=true;
                return;
            }
            var roots=List.copyOf(beam);
            if (out.isEmpty()) expand(extensions);
            if (extensions>=2 && out.isEmpty()) lookAhead(roots);
        }

        void atom(ScientificFormula f) {
            if (!spend(n*(2L*f.operationCount()+1))) return;
            var v=new double[n];
            for (int i=0;i<n;i++) {
                v[i]=f.applyAsDouble(x[i*y.length/n]);
                if (!Double.isFinite(v[i]) || Math.abs(v[i])>1e12) return;
            }
            atoms.add(new Atom(f,v));
        }

        // Rank first- and second-order coordinates by their contribution to the local linear fit.
        void seed(DoubleUnaryOperator inverse,UnaryOperator<ScientificFormula> restore) {
            if (!spend(3L*n)) return;
            double[] v=new double[n];
            double norm=0;
            for (int i=0;i<n;i++) {
                v[i]=inverse.applyAsDouble(y[i*y.length/n]);
                if (!Double.isFinite(v[i]) || Math.abs(v[i])>1e12) return;
                norm=Math.hypot(norm,v[i]);
            }
            if (!(norm>1e-14)) return;
            var target=new Target(v,norm,restore);
            var cols=atoms.stream().map(a -> a.v.clone()).toArray(double[][]::new);
            var w=CenteredLeastSquares.solve(cols,v.clone());
            var order=new ArrayList<Integer>();
            for (int j=0;j<w.length;j++) if (Double.isFinite(w[j])) order.add(j);
            order.sort(Comparator.comparingDouble((Integer j) -> -Math.abs(w[j])*spread(atoms.get(j).v)));
            if (order.size()<3) return;
            for (int k=1;k<=3;k++) {
                if (order.size()>=4) {
                    int r=k==1 ? 2 : 1;
                    pair(target,w,order.get(0),order.get(k),order.get(r),order.get(6-k-r));
                }
                int shared=k-1;
                pair(target,w,order.get(shared),order.get(k%3),order.get(shared),order.get((k+1)%3));
            }
        }

        static double spread(double[] v) {
            double mean=0,sum=0;
            for (double t:v) mean+=t/v.length;
            for (double t:v) sum+=(t-mean)*(t-mean);
            return Math.sqrt(sum);
        }

        void pair(Target t,double[] w,int a,int b,int c,int d2) {
            double u=Math.max(1e-10,Math.max(Math.abs(w[a]),Math.abs(w[b])));
            double v=Math.max(1e-10,Math.max(Math.abs(w[c]),Math.abs(w[d2])));
            var links=List.of(Function.SIN,Function.ATAN,Function.TANH);
            for (var left:links) for (var right:links) {
                if (!spend(0)) return;
                var m=new Model(t,new Block(atoms.get(a),atoms.get(b),left),
                        new Block(atoms.get(c),atoms.get(d2),right),List.of());
                double[] p={w[a]/u,w[b]/u,w[c]/v,w[d2]/v,u,v,0};
                if (a==c) {
                    p[0]=.5*Math.signum(w[b]);
                    p[2]=.5*Math.signum(w[d2]);
                }
                fit(m,p);
            }
        }

        // p[0..3] are inner weights, p[4..5] are branch amplitudes, p[6] is the intercept.
        // Each added child has one amplitude. The same parent can feed multiple children.
        double evaluate(Model m,double[] p,double[] residual,double[][] jac) {
            if (!spend((long)n*(jac==null ? 14+5*m.extra.size() : 24+10*m.extra.size()))) return Double.POSITIVE_INFINITY;
            double ss=0;
            var values=new double[2+m.extra.size()];
            var adjoint=new double[values.length];
            for (int i=0;i<n;i++) {
                double a=p[0]*m.left.a.v[i]+p[1]*m.left.b.v[i];
                double b=p[2]*m.right.a.v[i]+p[3]*m.right.b.v[i];
                values[0]=m.left.fn.value.applyAsDouble(a);
                values[1]=m.right.fn.value.applyAsDouble(b);
                adjoint[0]=p[4];
                adjoint[1]=p[5];
                double value=p[6]+p[4]*values[0]+p[5]*values[1];
                for (int j=0;j<m.extra.size();j++) {
                    var child=m.extra.get(j);
                    values[j+2]=child.fn.value.applyAsDouble(values[child.parent]*child.axis.v[i]);
                    adjoint[j+2]=p[j+7];
                    value+=p[j+7]*values[j+2];
                }
                double r=m.target.v[i]-value;
                ss+=r*r;
                if (jac==null) continue;
                residual[i]=r;
                for (int j=m.extra.size()-1;j>=0;j--) {
                    var child=m.extra.get(j);
                    double axis=child.axis.v[i];
                    adjoint[child.parent]+=adjoint[j+2]*axis*child.fn.derivative.applyAsDouble(values[child.parent]*axis);
                    jac[j+7][i]=values[j+2];
                }
                double l=adjoint[0]*m.left.fn.derivative.applyAsDouble(a);
                double h=adjoint[1]*m.right.fn.derivative.applyAsDouble(b);
                jac[0][i]=l*m.left.a.v[i];
                jac[1][i]=l*m.left.b.v[i];
                jac[2][i]=h*m.right.a.v[i];
                jac[3][i]=h*m.right.b.v[i];
                jac[4][i]=values[0];
                jac[5][i]=values[1];
                jac[6][i]=1;
            }
            return Double.isFinite(ss) ? Math.sqrt(ss)/m.target.norm : Double.POSITIVE_INFINITY;
        }

        void fit(Model m,double[] start) {
            fits++;
            double[] p=start;
            double score=Double.POSITIVE_INFINITY, damping=1e-4;
            int k=p.length;
            double[][] jac=new double[k][n+k];
            double[] residual=new double[n+k];
            for (int step=0;step<Math.min(20,budget.maxIterations());step++) {
                if (!spend(0)) return;
                score=evaluate(m,p,residual,jac);
                if (!Double.isFinite(score) || score<1e-13) break;
                Arrays.fill(residual,n,n+k,0);
                for (int j=0;j<k;j++) {
                    Arrays.fill(jac[j],n,n+k,0);
                    double norm=0;
                    for (int i=0;i<n;i++) norm=Math.hypot(norm,jac[j][i]);
                    jac[j][n+j]=Math.sqrt(damping)*Math.max(1e-10,norm);
                }
                var delta=CenteredLeastSquares.solveUncenteredFullRank(jac,residual);
                if (delta==null) break;
                var trial=p.clone();
                for (int j=0;j<k;j++) trial[j]+=delta[j];
                double next=evaluate(m,trial,null,null);
                if (next<score) {
                    p=trial;
                    score=next;
                    damping=Math.max(1e-14,damping*.2);
                } else if ((damping*=8)>1e5) break;
            }
            if (!Double.isFinite(score) || !spend(0)) return;
            if (score<1e-8) screen(m,p);
            if (beam.size()<WIDTH || score<beam.getLast().score) {
                beam.add(new Fit(m,p,score));
                beam.sort(Comparator.comparingDouble(Fit::score));
                if (beam.size()>WIDTH) beam.removeLast();
            }
        }

        // Rank candidate children against the residual of each parent fit.
        // Profiling a free intercept makes nearly constant cosine columns usable.
        record Extension(Model model,double[] p,double score) {}

        Extension trial(Fit fit,Child child) {
            var m=fit.model;
            if (!spend((long)n*(22+5*m.extra.size()))) return null;
            var p=Arrays.copyOf(fit.p,fit.p.length+1);
            double[] values=new double[2+m.extra.size()];
            double sum=0,squares=0,inner=0,error=0;
            for (int i=0;i<n;i++) {
                values[0]=m.left.fn.value.applyAsDouble(p[0]*m.left.a.v[i]+p[1]*m.left.b.v[i]);
                values[1]=m.right.fn.value.applyAsDouble(p[2]*m.right.a.v[i]+p[3]*m.right.b.v[i]);
                double r=m.target.v[i]-p[6]-p[4]*values[0]-p[5]*values[1];
                for (int j=0;j<m.extra.size();j++) {
                    var previous=m.extra.get(j);
                    values[j+2]=previous.fn.value.applyAsDouble(values[previous.parent]*previous.axis.v[i]);
                    r-=p[7+j]*values[j+2];
                }
                double z=child.fn.value.applyAsDouble(values[child.parent]*child.axis.v[i]);
                sum+=z;
                squares+=z*z;
                inner+=z*r;
                error+=r;
            }
            double variance=squares-sum*sum/n;
            if (!(variance>1e-14)) return null;
            inner-=sum*error/n;
            double amplitude=inner/variance;
            p[p.length-1]=amplitude;
            p[6]+=(error-amplitude*sum)/n;
            var extra=new ArrayList<>(m.extra);
            extra.add(child);
            var model=new Model(m.target,m.left,m.right,List.copyOf(extra));
            return new Extension(model,p,inner*amplitude);
        }

        void expand(int depth) {
            if (depth==0 || beam.isEmpty() || !spend(0)) return;
            var parents=List.copyOf(beam);
            beam.clear();
            for (var parent:parents) {
                var m=parent.model;
                var trials=new ArrayList<Extension>();
                for (int j=0;j<m.extra.size()+2;j++) {
                    for (int axis=0;axis<Math.min(d,atoms.size());axis++) for (var link:Function.values()) {
                        var trial=trial(parent,new Child(j,atoms.get(axis),link));
                        if (trial!=null) trials.add(trial);
                    }
                }
                trials.sort(Comparator.comparingDouble(Extension::score).reversed());
                for (var extension:trials.subList(0,Math.min(5,trials.size()))) {
                    if (!spend(0)) return;
                    children++;
                    fit(extension.model,extension.p);
                }
            }
            if (out.isEmpty()) expand(depth-1);
        }

        // A child may have little direct correlation while its descendant
        // explains the residual. Profile both coefficients before pruning.
        void lookAhead(List<Fit> roots) {
            for (var root:roots) {
                if (!spend(0)) return;
                var m=root.model;
                var p=root.p;
                double[] residual=new double[n];
                double[] a=new double[n], b=new double[n];
                if (!spend(16L*n)) return;
                double mean=0;
                for (int i=0;i<n;i++) {
                    a[i]=m.left.fn.value.applyAsDouble(p[0]*m.left.a.v[i]+p[1]*m.left.b.v[i]);
                    b[i]=m.right.fn.value.applyAsDouble(p[2]*m.right.a.v[i]+p[3]*m.right.b.v[i]);
                    residual[i]=m.target.v[i]-p[4]*a[i]-p[5]*b[i];
                    mean+=residual[i]/n;
                }
                var best=new ArrayList<Extension>();
                double[] column=new double[n];
                for (int j=0;j<2;j++) for (int axis=0;axis<d;axis++) for (var link:Function.values()) {
                    if (!spend(2L*n)) return;
                    double u=0,uu=0,ur=0;
                    for (int i=0;i<n;i++) {
                        double z=link.value.applyAsDouble((j==0 ? a[i]:b[i])*atoms.get(axis).v[i]);
                        column[i]=z;
                        u+=z/n;
                        uu+=z*z;
                        ur+=z*(residual[i]-mean);
                    }
                    uu-=u*u*n;
                    if (!(uu>1e-12)) continue;
                    for (int k=0;k<d;k++) for (var outer:Function.values()) {
                        if (!spend(2L*n)) return;
                        double v=0,vv=0,vr=0,uv=0;
                        for (int i=0;i<n;i++) {
                            double z=outer.value.applyAsDouble(column[i]*atoms.get(k).v[i]);
                            v+=z/n;
                            vv+=z*z;
                            uv+=z*(column[i]-u);
                            vr+=z*(residual[i]-mean);
                        }
                        vv-=v*v*n;
                        double det=uu*vv-uv*uv;
                        if (!(det>1e-9*uu*vv && vv>1e-12)) continue;
                        double w=(ur*vv-vr*uv)/det, h=(vr*uu-ur*uv)/det;
                        double score=w*ur+h*vr;
                        if (best.size()==4 && score<=best.getLast().score) continue;
                        var start=Arrays.copyOf(p,9);
                        start[6]=mean-u*w-v*h;
                        start[7]=w;
                        start[8]=h;
                        var extra=List.of(new Child(j,atoms.get(axis),link),new Child(2,atoms.get(k),outer));
                        best.add(new Extension(new Model(m.target,m.left,m.right,extra),start,score));
                        best.sort(Comparator.comparingDouble(Extension::score).reversed());
                        if (best.size()>4) best.removeLast();
                    }
                }
                for (var trial:best) {
                    children++;
                    fit(trial.model,trial.p);
                }
            }
        }

        static ScientificFormula weighted(double coefficient,ScientificFormula f) {
            return Math.abs(coefficient-1)<1e-10 ? f : literal(coefficient).multiply(f);
        }

        static ScientificFormula term(Block block,double a,double b) {
            return block.fn.apply.apply(weighted(a,block.a.formula).add(weighted(b,block.b.formula)));
        }

        void screen(Model m,double[] p) {
            if (!Arrays.stream(p).allMatch(Double::isFinite)) return;
            var values=new ArrayList<ScientificFormula>();
            values.add(term(m.left,p[0],p[1]));
            values.add(term(m.right,p[2],p[3]));
            var f=literal(p[4]).multiply(values.get(0)).add(literal(p[5]).multiply(values.get(1)));
            if (Math.abs(p[6])>1e-13) f=f.add(literal(p[6]));
            for (int j=0;j<m.extra.size();j++) {
                var child=m.extra.get(j);
                var value=child.fn.apply.apply(values.get(child.parent).multiply(child.axis.formula));
                values.add(value);
                f=f.add(literal(p[j+7]).multiply(value));
            }
            f=m.target.restore.apply(f);
            if (!ScientificFormulaFit.assessStructure(f,d,y.length,budget).eligible()
                    || !spend((2L*f.operationCount()+4)*y.length)) return;
            for (int i=0;i<y.length;i++) {
                double pred=f.applyAsDouble(x[i]);
                if (!Double.isFinite(pred) || Math.abs(pred-y[i])>1e-7*(Math.min(1,scale)+Math.abs(y[i]))) return;
            }
            if (FormulaRangeProbe.accepts(f,x,y,this::spend)) out.add(f);
        }
    }
}
