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
 * Two nonlinear blocks with free scales, inner origins and a response offset.
 * All screening uses only the supplied fitting partition. The ordinary pipeline
 * independently refits the portable expressions and evaluates the holdouts.
 */
public final class ShiftedFactorCandidates implements EquationCandidateProvider {
    private static final int SAMPLE = 48;
    private static final int LIMIT = 160;
    private static final int KEEP = 3;
    private final boolean noisy;

    public ShiftedFactorCandidates() { this(true); }
    public ShiftedFactorCandidates(boolean noisy) { this.noisy = noisy; }

    @Override public String id() { return "shifted_factors_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        var search = new Search(c,units,deadline,noisy);
        search.execute();
        var out = search.hits.stream().sorted(Comparator.comparingDouble(Hit::error))
                .limit(Math.min(6,c.budget().maxCandidates())).map(Hit::formula).toList();
        return new Generation(out,Optional.of(new EquationGenerationEvidence(id(),"shifted-factors/v1",
                search.status,EquationCandidateWorkBudget.GENERATION_UNIT,units,units-search.left,
                Map.of("sample",(long)SAMPLE,"directions",(long)LIMIT,"noise",noisy ? 1L : 0L),
                Map.of("fits",search.fits,"weighted",search.weighted,"proposed",(long)out.size()),
                search.status.equals("COMPLETED") ? Set.of() : Set.of(search.status))));
    }

    private enum Link {
        SIN(Math::sin,Math::cos,ScientificFormula::sin),
        ATAN(Math::atan,t -> 1/(1+t*t),ScientificFormula::atan),
        TANH(Math::tanh,t -> 1-Math.pow(Math.tanh(t),2),ScientificFormula::tanh);
        final DoubleUnaryOperator fn, derivative;
        final UnaryOperator<ScientificFormula> formula;
        Link(DoubleUnaryOperator fn,DoubleUnaryOperator derivative,UnaryOperator<ScientificFormula> formula) {
            this.fn=fn;
            this.derivative=derivative;
            this.formula=formula;
        }
    }

    private record Direction(int axis,int j,int k,double weight,double[] values) {
        ScientificFormula expression(double a,double b,double shift) {
            var f=literal(a).multiply(input(axis)).add(literal(b).multiply(input(j).multiply(input(k))));
            return shift==0 ? f : f.add(literal(shift));
        }
    }
    private record Pair(Direction a,Direction b,boolean product,double u,double v,double offset,double error) {}
    private record Model(Pair pair,Link a,Link b,int nested) {}
    private record Hit(ScientificFormula formula,double error) {}
    private record Trial(Model model,double[] p,double score) {}

    private static double median(double[] sample) {
        Arrays.sort(sample);
        return (sample[(sample.length-1)/2]+sample[sample.length/2])*.5;
    }

    private static final class Search {
        final double[][] x;
        final double[] y;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final boolean noisy;
        final List<Direction> directions=new ArrayList<>();
        final List<Hit> hits=new ArrayList<>();
        final int d,n;
        final double[] target;
        long left,fits,weighted;
        String status="COMPLETED";
        double scale;
        Trial robustSeed;
        UnaryOperator<ScientificFormula> restore;

        Search(EquationCandidateContext c,long units,EquationSearchDeadline deadline,boolean noisy) {
            x=c.measurements();
            y=c.targets();
            budget=c.budget();
            this.deadline=deadline;
            left=units;
            this.noisy=noisy;
            d=x[0].length;
            n=Math.min(SAMPLE,3*y.length/4);
            target=new double[n];
        }

        boolean spend(long work) {
            if (!status.equals("COMPLETED")) return false;
            if (deadline.stopRequested()) status="CANCELLED";
            else if (work>left) status="GENERATION_LIMIT";
            else {
                left-=work;
                return true;
            }
            return false;
        }

        void execute() {
            if (!spend(0) || n<24 || budget.maxIterations()==0 || budget.maxCandidates()==0) return;
            scale=Arrays.stream(y).map(Math::abs).max().orElseThrow();
            if (!(scale>0) || scale>1e12) return;
            // Each direction combines one linear and one quadratic feature.
            for (double w:new double[]{1,-1,.45,-.45,2,-2}) {
                for (int a=0;a<d;a++) for (int j=0;j<d;j++) for (int k=j;k<d;k++) {
                    if (directions.size()>=LIMIT) break;
                    if (!spend(5L*n)) return;
                    double[] v=new double[n];
                    for (int i=0;i<n;i++) {
                        var r=x[i];
                        v[i]=Math.tanh(.75*(r[a]+w*r[j]*r[k]));
                    }
                    directions.add(new Direction(a,j,k,w,v));
                }
            }
            search(t -> t,f -> f);
            search(t -> .5*(Math.log1p(t)-Math.log1p(-t)),ScientificFormula::tanh);
            search(Math::asin,ScientificFormula::sin);
            search(Math::log,ScientificFormula::exp);
        }

        void search(DoubleUnaryOperator inverse,UnaryOperator<ScientificFormula> outer) {
            if (!spend(3L*n) || hits.stream().anyMatch(h -> h.error<1e-10)) return;
            restore=outer;
            robustSeed=null;
            double sum=0,square=0;
            for (int i=0;i<n;i++) {
                double v=inverse.applyAsDouble(y[i]);
                if (!Double.isFinite(v) || Math.abs(v)>1e12) return;
                target[i]=v;
                sum+=v;
                square+=v*v;
            }
            double mean=sum/n,variance=square-sum*mean;
            if (!(variance>1e-14*square)) return;
            var sums=new ArrayList<Pair>();
            var products=new ArrayList<Pair>();
            for (int i=0;i<directions.size();i++) for (int j=0;j<i;j++) {
                if (!spend(n)) return;
                var a=directions.get(i);
                var b=directions.get(j);
                double l=0,r=0,ll=0,rr=0,lr=0,ly=0,ry=0,pp=0,py=0;
                for (int t=0;t<n;t++) {
                    double u=a.values[t],v=b.values[t],p=u*v,z=target[t]-mean;
                    l+=u; r+=v; ll+=u*u; rr+=v*v; lr+=p;
                    ly+=u*z; ry+=v*z; pp+=p*p; py+=p*z;
                }
                pp-=lr*lr/n;
                if (pp>1e-12) {
                    double u=py/pp;
                    offer(products,new Pair(a,b,true,u,0,mean-u*lr/n,1-u*py/variance));
                }
                ll-=l*l/n;
                rr-=r*r/n;
                lr-=l*r/n;
                double det=ll*rr-lr*lr;
                if (!(ll>0 && rr>0 && det>1e-9*ll*rr)) continue;
                double u=(ly*rr-ry*lr)/det,v=(ry*ll-ly*lr)/det;
                offer(sums,new Pair(a,b,false,u,v,mean-(u*l+v*r)/n,1-(u*ly+v*ry)/variance));
            }
            var shortlist=new ArrayList<Trial>();
            for (var pool:List.of(products,sums)) for (var pair:pool) {
                if (pair.error>.55) continue;
                for (var a:Link.values()) for (var b:Link.values()) {
                    if (!spend(0)) return;
                    var m=new Model(pair,a,b,-1);
                    double[] p={.75,.75*pair.a.weight,0,.75,.75*pair.b.weight,0,pair.u,pair.v,pair.offset,0};
                    var fit=optimize(m,p,false);
                    if (fit==null || fit.score>.15) continue;
                    screen(fit);
                    if (!pair.product) shortlist.add(fit);
                }
            }
            shortlist.sort(Comparator.comparingDouble(Trial::score));
            for (var trial:shortlist.subList(0,Math.min(2,shortlist.size()))) {
                if (trial.score<1e-10) break;
                var m=trial.model;
                var v=m.pair;
                var reversed=new Pair(v.b,v.a,false,v.v,v.u,v.offset,v.error);
                var p=trial.p;
                double[] swap={p[3],p[4],p[5],p[0],p[1],p[2],p[7],p[6],p[8],0};
                for (int axis=0;axis<d;axis++) {
                    if (!spend(0)) return;
                    var fit=optimize(new Model(v,m.a,m.b,axis),p,false);
                    if (fit!=null) screen(fit);
                    fit=optimize(new Model(reversed,m.b,m.a,axis),swap,false);
                    if (fit!=null) screen(fit);
                }
            }
            if (robustSeed!=null && spend(0)) {
                var fit=optimize(robustSeed.model,robustSeed.p,true);
                if (fit!=null) consider(fit);
            }
        }

        static void offer(List<Pair> pool,Pair p) {
            if (!Double.isFinite(p.error) || pool.size()==KEEP && p.error>=pool.getLast().error) return;
            pool.add(p);
            pool.sort(Comparator.comparingDouble(Pair::error));
            if (pool.size()>KEEP) pool.removeLast();
        }

        // p[0..5] are two affine arguments, p[6..8] response coefficients,
        // p[9] is an optional additional input to the second nonlinearity.
        double evaluate(Model m,double[] p,double[] residual,double[][] jac,double[] weights) {
            if (!spend((jac==null ? 21L : 40L)*n)) return Double.POSITIVE_INFINITY;
            var a=m.pair.a;
            var b=m.pair.b;
            double ss=0;
            for (int i=0;i<n;i++) {
                var row=x[i];
                double l=row[a.j]*row[a.k],r=row[b.j]*row[b.k];
                double u=p[0]*row[a.axis]+p[1]*l+p[2],v=p[3]*row[b.axis]+p[4]*r+p[5];
                double s=m.a.fn.applyAsDouble(u), t=m.b.fn.applyAsDouble(v);
                double z=m.nested<0 ? t : Math.tanh(t+p[9]*row[m.nested]);
                boolean product=m.pair.product;
                double value=p[8]+(product ? p[6]*s*z : p[6]*s+p[7]*z);
                double diff=target[i]-value;
                if (residual!=null) residual[i]=diff;
                ss+=diff*diff*weights[i];
                if (jac==null) continue;
                double da=p[6]*(product ? z : 1)*m.a.derivative.applyAsDouble(u);
                double dz=(product ? p[6]*s : p[7])*(m.nested<0 ? 1 : 1-z*z);
                double db=dz*m.b.derivative.applyAsDouble(v);
                jac[0][i]=da*row[a.axis]; jac[1][i]=da*l; jac[2][i]=da;
                jac[3][i]=db*row[b.axis]; jac[4][i]=db*r; jac[5][i]=db;
                jac[6][i]=product ? s*z : s;
                jac[7][i]=product ? 0 : z;
                jac[8][i]=1;
                jac[9][i]=m.nested<0 ? 0 : dz*row[m.nested];
            }
            return Double.isFinite(ss) ? Math.sqrt(ss/n) : Double.POSITIVE_INFINITY;
        }

        Trial optimize(Model m,double[] initial,boolean robust) {
            fits++;
            if (robust) weighted++;
            int k=initial.length;
            var jac=new double[k][n+k];
            var residual=new double[n+k];
            var weights=new double[n];
            Arrays.fill(weights,1);
            double[] p=initial;
            double damping=1e-4,score=Double.POSITIVE_INFINITY;
            for (int iter=0;iter<Math.min(20,budget.maxIterations());iter++) {
                if (!spend(0)) return null;
                score=evaluate(m,p,residual,jac,weights);
                if (!Double.isFinite(score)) return null;
                if (score<1e-13) break;
                if (robust) {
                    double[] abs=new double[n];
                    for (int i=0;i<n;i++) abs[i]=Math.abs(residual[i]);
                    double limit=Math.max(1e-14,2*median(abs));
                    double s=0;
                    for (int i=0;i<n;i++) {
                        weights[i]=Math.min(1,limit/Math.max(1e-30,Math.abs(residual[i])));
                        s+=weights[i]*residual[i]*residual[i];
                        residual[i]*=Math.sqrt(weights[i]);
                    }
                    score=Math.sqrt(s/n);
                }
                Arrays.fill(residual,n,n+k,0);
                for (int j=0;j<k;j++) {
                    double norm=0;
                    for (int i=0;i<n;i++) {
                        jac[j][i]*=Math.sqrt(weights[i]);
                        norm=Math.hypot(norm,jac[j][i]);
                    }
                    Arrays.fill(jac[j],n,n+k,0);
                    jac[j][n+j]=Math.sqrt(damping)*Math.max(norm,1e-10);
                }
                var delta=CenteredLeastSquares.solveUncenteredFullRank(jac,residual);
                if (delta==null) break;
                double[] next=p.clone();
                for (int j=0;j<k;j++) next[j]+=delta[j];
                if (!Arrays.stream(next).allMatch(Double::isFinite)) break;
                double error=evaluate(m,next,null,null,weights);
                if (error<score) {
                    p=next;
                    score=error;
                    damping=Math.max(1e-14,damping*.25);
                } else if ((damping*=8)>1e6) break;
            }
            return Double.isFinite(score) ? new Trial(m,p,score) : null;
        }

        static ScientificFormula argument(Direction a,double[] p,int i) {
            return a.expression(p[i],p[i+1],Math.abs(p[i+2])<1e-11 ? 0 : p[i+2]);
        }

        void screen(Trial trial) {
            if (!spend(0)) return;
            if (noisy && trial.score>1e-8 && trial.score<.08
                    && (robustSeed==null || trial.score<robustSeed.score)) robustSeed=trial;
            consider(trial);
        }

        void consider(Trial trial) {
            if (!spend(0)) return;
            var m=trial.model;
            var p=trial.p;
            var a=m.a.formula.apply(argument(m.pair.a,p,0));
            var b=m.b.formula.apply(argument(m.pair.b,p,3));
            if (m.nested>=0) b=b.add(literal(p[9]).multiply(input(m.nested))).tanh();
            var value=m.pair.product ? literal(p[6]).multiply(a.multiply(b))
                    : literal(p[6]).multiply(a).add(literal(p[7]).multiply(b));
            if (Math.abs(p[8])>1e-11) value=value.add(literal(p[8]));
            var f=restore.apply(value);
            if (!ScientificFormulaFit.assessStructure(f,d,y.length,budget).eligible()
                    || !spend((2L*f.operationCount()+4)*y.length)) return;
            double[] errors=new double[y.length-n];
            double[] baseline=new double[errors.length];
            double center=median(Arrays.copyOf(y,n));
            double worst=0;
            for (int i=0;i<y.length;i++) {
                double error=Math.abs(f.applyAsDouble(x[i])-y[i]);
                if (!Double.isFinite(error)) return;
                worst=Math.max(worst,error/(Math.min(1,scale)+Math.abs(y[i])));
                if (i>=n) {
                    errors[i-n]=error;
                    baseline[i-n]=Math.abs(y[i]-center);
                }
            }
            double typical=median(errors);
            if (worst>1e-7 && (!noisy || typical>.12*median(baseline) || worst>1
                    || median(baseline)==0)) return;
            if (hits.stream().anyMatch(h -> h.formula.tree().equals(f.tree()))) return;
            if (!FormulaRangeProbe.accepts(f,x,y,this::spend)) return;
            hits.add(new Hit(f,typical/scale+.001*worst));
        }
    }
}
