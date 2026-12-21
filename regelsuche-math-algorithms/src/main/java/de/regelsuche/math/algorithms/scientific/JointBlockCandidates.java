package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Fit A/B and A*B by eliminating two unknown affine blocks. All prediction checks are forward. */
public final class JointBlockCandidates implements EquationCandidateProvider {
    private static final long CAP=2_400_000;
    private static final int N=16;
    public enum Transform {
        RAW, SIN, COS, LOG, ROOT, EXP, SQUARE, RECIPROCAL, SIN_LOG;
        ScientificFormula apply(ScientificFormula x) {
            return switch (this) {
                case RAW -> x;
                case SIN -> x.sin();
                case COS -> x.cos();
                case LOG -> x.log();
                case ROOT -> x.sqrt();
                case EXP -> x.exp();
                case SQUARE -> x.multiply(x);
                case RECIPROCAL -> literal(1).divide(x);
                case SIN_LOG -> x.log().sin();
            };
        }
    }

    /** A production contains no fitted coefficients, axis identifiers or observations. */
    public record Rule(Transform u,Transform v,Transform s,Transform t) {
        public Rule {
            if (u.compareTo(v)>0 || s.compareTo(t)>0) throw new IllegalArgumentException("unordered pair");
        }
    }
    private static List<Rule> dictionary() {
        var rules=new ArrayList<Rule>();
        for (var u:Transform.values()) for (var v:Transform.values()) if (u.compareTo(v)<=0)
            for (var s:Transform.values()) for (var t:Transform.values()) if (s.compareTo(t)<=0)
                rules.add(new Rule(u,v,s,t));
        rules.sort(Comparator.comparingInt(r->r.u.ordinal()+r.v.ordinal()+r.s.ordinal()+r.t.ordinal()));
        return List.copyOf(rules);
    }
    private static final List<Rule> RULES=dictionary();
    private final List<Rule> order;
    private final long limit;

    private JointBlockCandidates(List<Rule> order,long limit) {
        this.order=order;
        this.limit=limit;
    }

    /** Give a learned prefix a smaller ceiling while leaving unused work to subsequent providers. */
    public JointBlockCandidates withGenerationLimit(long units) {
        if (units<0 || units>CAP) throw new IllegalArgumentException("generation limit");
        return new JointBlockCandidates(order,units);
    }

    public JointBlockCandidates() { this(Map.of()); }

    /** Count a production at most once per independent, successfully verified source. */
    public JointBlockCandidates(Map<String,Rule> sources) {
        var counts=new HashMap<Rule,Integer>();
        for (var entry:Map.copyOf(sources).entrySet()) {
            if (entry.getKey().isBlank()) throw new IllegalArgumentException("source");
            counts.merge(entry.getValue(),1,Integer::sum);
        }
        var sorted=new ArrayList<>(RULES);
        sorted.sort(Comparator.comparingInt(r->-Math.max(1,counts.getOrDefault(r,0))));
        order=List.copyOf(sorted);
        limit=CAP;
    }

    /** Learn solely from prior tasks. The caller must keep both partitions separate from evaluation tasks. */
    public Optional<Rule> learn(EquationCandidateContext fitting,EquationCandidateContext check) {
        if (fitting.featureCount()!=check.featureCount()) throw new IllegalArgumentException("width");
        var search=new Search(fitting,40_000_000,EquationSearchDeadline.unlimited());
        search.run();
        if (search.answer==null) return Optional.empty();
        var rows=check.measurements();
        var y=check.targets();
        for (int i=0;i<rows.length;i++) if (!matches(search.answer.applyAsDouble(rows[i]),y[i])) return Optional.empty();
        return Optional.of(search.rule);
    }

    @Override public String id() { return "joint_blocks_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        var s=new Search(c,Math.min(limit,units),deadline);
        s.run();
        var out=s.answer==null ? List.<ScientificFormula>of() : List.of(s.answer);
        return new Generation(out,Optional.of(new EquationGenerationEvidence(id(),"joint-blocks/v1",
                s.status,EquationCandidateWorkBudget.GENERATION_UNIT,units,Math.min(limit,units)-s.left,
                Map.of("cap",limit,"sample",(long)N,"rules",(long)order.size()),
                Map.of("proposed",(long)out.size(),"systems",s.systems,"products",s.products,"rejected",s.rejected),
                s.status.equals("COMPLETED") ? Set.of() : Set.of(s.status))));
    }

    private record Atom(int axis,ScientificFormula f,double[] values) {}

    private final class Search {
        final double[][] x;
        final double[] y;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final Map<Transform,List<Atom>> atoms=new HashMap<>();
        long left,systems,products,rejected;
        String status="COMPLETED";
        ScientificFormula answer;
        Rule rule;

        Search(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
            x=c.measurements();
            y=c.targets();
            budget=c.budget();
            this.deadline=deadline;
            left=units;
        }
        boolean spend(long cost) {
            if (answer!=null || !status.equals("COMPLETED")) return false;
            if (deadline.stopRequested()) status="CANCELLED";
            else if (cost>left) status="GENERATION_LIMIT";
            else {
                left-=cost;
                return true;
            }
            return false;
        }
        void run() {
            if (!spend(0) || budget.maxCandidates()==0 || y.length<24) return;
            int width=x[0].length;
            for (var op:Transform.values()) {
                var list=new ArrayList<Atom>();
                atoms.put(op,list);
                for (int j=0;j<width;j++) {
                    var f=op.apply(input(j));
                    if (!spend(N*(2L*f.operationCount()+2))) return;
                    double[] a=new double[N];
                    boolean ok=true;
                    for (int i=0;i<N;i++) {
                        a[i]=f.applyAsDouble(x[i*y.length/N]);
                        if (!Double.isFinite(a[i]) || Math.abs(a[i])>1e16) ok=false;
                    }
                    if (ok) list.add(new Atom(j,f,a));
                }
            }
            double[] z=new double[N],inv=new double[N];
            boolean link=true;
            for (int i=0;i<N;i++) {
                z[i]=y[i*y.length/N];
                if (Math.abs(z[i])>=1) link=false;
                else inv[i]=.5*(Math.log1p(z[i])-Math.log1p(-z[i]));
            }
            for (var r:order) {
                if (!spend(1)) return;
                rule=r;
                for (var u:atoms.get(r.u)) for (var v:atoms.get(r.v)) {
                    if (r.u==r.v && u.axis>=v.axis || width>=4 && u.axis==v.axis) continue;
                    for (var s:atoms.get(r.s)) for (var t:atoms.get(r.t)) {
                        if (r.s==r.t && s.axis>=t.axis) continue;
                        if (width>=4 && (s.axis==t.axis || s.axis==u.axis || s.axis==v.axis
                                || t.axis==u.axis || t.axis==v.axis)) continue;
                        if (!spend(0)) return;
                        solve(u,v,s,t,z,false,false);
                        solve(u,v,s,t,z,true,false);
                        if (link) solve(u,v,s,t,inv,false,true);
                    }
                }
            }
        }

        void solve(Atom u,Atom v,Atom s,Atom t,double[] target,boolean product,boolean link) {
            if (!spend(N*(product ? 26L : 16L))) return;
            systems++;
            if (product) products++;
            double[][] cols=new double[product ? 9 : 5][N];
            for (int i=0;i<N;i++) {
                double a=u.values[i],b=v.values[i],c=s.values[i],d=t.values[i];
                cols[0][i]=1;
                cols[1][i]=a;
                cols[2][i]=b;
                if (product) {
                    cols[3][i]=c;
                    cols[4][i]=d;
                    cols[5][i]=a*c;
                    cols[6][i]=a*d;
                    cols[7][i]=b*c;
                    cols[8][i]=b*d;
                } else {
                    cols[3][i]=-target[i]*c;
                    cols[4][i]=-target[i]*d;
                    if (!Double.isFinite(cols[3][i]) || !Double.isFinite(cols[4][i])) return;
                }
            }
            var p=CenteredLeastSquares.solveUncenteredFullRank(cols,target.clone());
            if (p==null || !Arrays.stream(p).allMatch(Double::isFinite)) return;
            if (product) {
                // In the expanded 3x3 matrix the last two columns must be multiples of the first.
                int pivot=0;
                for (int j=1;j<3;j++) if (Math.abs(p[j])>Math.abs(p[pivot])) pivot=j;
                if (p[pivot]==0) return;
                double d=p[3+2*pivot]/p[pivot],e=p[4+2*pivot]/p[pivot];
                for (int j=0;j<3;j++) if (!matches(p[j]*d,p[3+2*j]) || !matches(p[j]*e,p[4+2*j])) {
                    rejected++;
                    return;
                }
                p[3]=d;
                p[4]=e;
            }
            for (int i=0;i<N;i++) {
                double a=p[0]+p[1]*u.values[i]+p[2]*v.values[i],b=1+p[3]*s.values[i]+p[4]*t.values[i];
                if (!matches(product ? a*b : a/b,target[i])) return;
            }
            var a=literal(p[0]).add(literal(p[1]).multiply(u.f)).add(literal(p[2]).multiply(v.f));
            var b=literal(1).add(literal(p[3]).multiply(s.f)).add(literal(p[4]).multiply(t.f));
            var f=product ? a.multiply(b) : a.divide(b);
            if (link) f=f.tanh();
            if (f.depth()+2>budget.maxDepth()
                    || !ScientificFormulaFit.assessStructure(f,x[0].length,y.length,budget).eligible()
                    || !spend((2L*f.operationCount()+4)*y.length)) return;
            for (int i=0;i<y.length;i++) if (!matches(f.applyAsDouble(x[i]),y[i])) return;
            if (FormulaRangeProbe.accepts(f,x,y,this::spend)) answer=f;
        }
    }
    private static boolean matches(double value,double target) {
        return Double.isFinite(value) && Math.abs(value-target)<=1e-10+1e-8*Math.abs(target);
    }
}
