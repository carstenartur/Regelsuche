package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Bounded recursive coordinates and reversible response paths, with forward verification. */
public final class InverseTreeCandidates implements EquationCandidateProvider {
    private static final long CAP = 4_000_000;
    @Override public String id() { return "inverse_tree_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        var search = new Search(c,Math.min(CAP,units),deadline);
        search.run();
        return new Generation(search.out,Optional.of(new EquationGenerationEvidence(id(),"inverse-tree/v1",
                search.status,EquationCandidateWorkBudget.GENERATION_UNIT,units,Math.min(CAP,units)-search.left,
                Map.of("cap",CAP,"rows",16L,"depth",2L),
                Map.of("fits",search.fits,"paths",(long)search.paths.size(),"alternatives",search.alternatives,"steps",search.steps,"proposed",(long)search.out.size()),
                search.status.equals("COMPLETED") ? Set.of() : Set.of(search.status))));
    }

    private final boolean inverse;
    private final boolean rewrites;

    public InverseTreeCandidates() { this(true,true); }

    // Package-private controls for paired ablations.
    InverseTreeCandidates(boolean inverse,boolean rewrites) {
        this.inverse=inverse;
        this.rewrites=rewrites;
    }

    private record Atom(ScientificFormula f,double[] values) {}
    private record Path(double[] values,java.util.function.UnaryOperator<ScientificFormula> restore,int depth) {}

    private final class Search {
        final double[][] x;
        final double[] y;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final List<Atom> atoms=new ArrayList<>();
        final List<Path> paths=new ArrayList<>();
        final List<ScientificFormula> out=new ArrayList<>();
        long left,fits,alternatives,steps;
        String status="COMPLETED";

        Search(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
            x=c.measurements();
            y=c.targets();
            budget=c.budget();
            this.deadline=deadline;
            left=units;
        }

        boolean spend(long cost) {
            if (!out.isEmpty() || !status.equals("COMPLETED")) return false;
            if (deadline.stopRequested()) status="CANCELLED";
            else if (cost>left) status="GENERATION_LIMIT";
            else {
                left-=cost;
                return true;
            }
            return false;
        }

        void run() {
            if (!spend(0) || y.length<24 || budget.maxCandidates()==0) return;
            var target=new double[16];
            for (int i=0;i<16;i++) target[i]=y[i*y.length/16];
            descend(new Path(target,f->f,0));
            paths.sort(java.util.Comparator.comparingInt(Path::depth));
            for (int level=0;level<=2 && spend(0);level++) {
                int start=atoms.size();
                for (int j=0;j<Math.min(8,x[0].length);j++) grow(input(j),level);
                for (int i=Math.max(1,start);i<atoms.size();i++) {
                    for (int j=0;j<i;j++) {
                        if (!spend(0)) return;
                        visit(atoms.get(i),atoms.get(j));
                    }
                }
            }
        }

        void grow(ScientificFormula f,int remaining) {
            if (!spend(0)) return;
            if (remaining>0) {
                for (var child:List.of(f.log(),f.sqrt(),f.sin(),f.cos(),f.exp(),literal(1).divide(f))) {
                    grow(child,remaining-1);
                }
                return;
            }
            if (!spend(16L*(1+2*f.operationCount()))) return;
            double[] values=new double[16];
            for (int i=0;i<16;i++) {
                values[i]=f.applyAsDouble(x[i*y.length/16]);
                if (!finite(values[i])) return;
            }
            atoms.add(new Atom(f,values));
        }

        void descend(Path p) {
            paths.add(p);
            if (!inverse || p.depth==2 || !spend(0)) return;
            step(p,Math::log,ScientificFormula::exp);
            step(p,t->Math.abs(t)<1 ? .5*(Math.log1p(t)-Math.log1p(-t)) : Double.NaN,ScientificFormula::tanh);
            step(p,t->Math.abs(t)<Math.PI/2 ? Math.tan(t) : Double.NaN,ScientificFormula::atan);
            step(p,Math::asin,ScientificFormula::sin);
            if (p.depth!=0) return;
            for (int j=0;j<Math.min(8,x[0].length);j++) {
                var u=input(j);
                for (int mode=0;mode<3;mode++) {
                    if (!spend(48)) return;
                    double[] next=new double[16];
                    boolean ok=true;
                    for (int i=0;i<16;i++) {
                        double t=p.values[i],v=x[i*y.length/16][j];
                        next[i]=mode==0 ? t-v : (mode==1 ? t/v : t*v);
                        if (!finite(next[i]) || (mode!=0 && Math.abs(v)<1e-12)) ok=false;
                    }
                    if (ok) descend(new Path(next,switch (mode) {
                        case 0 -> f->f.add(u);
                        case 1 -> f->f.multiply(u);
                        default -> f->f.divide(u);
                    },1));
                }
            }
        }

        void step(Path p,java.util.function.DoubleUnaryOperator op,
                  java.util.function.UnaryOperator<ScientificFormula> undo) {
            if (!spend(64)) return;
            double[] next=new double[16];
            for (int i=0;i<16;i++) {
                next[i]=op.applyAsDouble(p.values[i]);
                if (!finite(next[i])) return;
            }
            descend(new Path(next,f->p.restore.apply(undo.apply(f)),p.depth+1));
        }

        void visit(Atom u,Atom v) {
            for (Path path:paths) {
                if (!spend(16L*24)) return;
                double[][] a=new double[6][16];
                for (int i=0;i<16;i++) {
                    double s=u.values[i],t=v.values[i];
                    a[0][i]=1;
                    a[1][i]=s;
                    a[2][i]=t;
                    a[3][i]=s*t;
                    a[4][i]=s*s;
                    a[5][i]=t*t;
                }
                fits++;
                var p=CenteredLeastSquares.solveUncenteredFullRank(a,path.values.clone());
                if (p==null || !Arrays.stream(p).allMatch(Double::isFinite)) continue;
                if (!close(p,u,v,path)) continue;
                // Try sparse support first. The original coefficients remain a fallback.
                var sparse=p.clone();
                for (int i=0;i<p.length;i++) if (Math.abs(p[i])<1e-11) sparse[i]=0;
                check(sparse,u.f,v.f,path);
                if (!Arrays.equals(sparse,p) && spend(0)) check(p,u.f,v.f,path);
            }
        }

        boolean close(double[] p,Atom u,Atom v,Path path) {
            for (int i=0;i<16;i++) {
                double s=u.values[i],t=v.values[i];
                if (!matches(p[0]+s*(p[1]+p[3]*t+p[4]*s)+t*(p[2]+p[5]*t),path.values[i])) return false;
            }
            return true;
        }

        void check(double[] p,ScientificFormula u,ScientificFormula v,Path path) {
            var forms=new ArrayList<ScientificFormula>();
            var terms=new ArrayList<ScientificFormula>();
            var basis=List.of(literal(1),u,v,u.multiply(v),u.multiply(u),v.multiply(v));
            for (int i=0;i<p.length;i++) if (p[i]!=0) {
                terms.add(i==0 ? literal(p[i]) : literal(p[i]).multiply(basis.get(i)));
            }
            if (terms.isEmpty()) return;
            forms.add(terms.stream().reduce(ScientificFormula::add).orElseThrow());
            if (rewrites) {
                forms.add(sum(terms,0,terms.size()));
                forms.add(horner(u,v,p[0],p[1],p[2],p[3],p[4],p[5]));
                forms.add(horner(v,u,p[0],p[2],p[1],p[3],p[5],p[4]));
            }
            forms.sort(java.util.Comparator.comparingInt(ScientificFormula::depth)
                    .thenComparingInt(ScientificFormula::operationCount));
            for (var form:forms) {
                var f=path.restore.apply(form);
                alternatives++;
                if (f.depth()+2>budget.maxDepth()
                        || !ScientificFormulaFit.assessStructure(f,x[0].length,y.length,budget).eligible()) continue;
                if (!spend((2L*f.operationCount()+4)*y.length)) return;
                boolean valid=true;
                for (int i=0;i<y.length;i++) {
                    if (!matches(f.applyAsDouble(x[i]),y[i])) { valid=false; break; }
                }
                if (valid && FormulaRangeProbe.accepts(f,x,y,this::spend)) {
                    steps=path.depth;
                    out.add(f);
                    return;
                }
            }
        }
    }

    private static ScientificFormula sum(List<ScientificFormula> terms,int from,int to) {
        if (to-from==1) return terms.get(from);
        int mid=(from+to)/2;
        return sum(terms,from,mid).add(sum(terms,mid,to));
    }

    private static ScientificFormula horner(ScientificFormula u,ScientificFormula v,
            double a,double b,double c,double d,double e,double f) {
        var left=literal(b);
        if (d!=0) left=left.add(literal(d).multiply(v));
        if (e!=0) left=left.add(literal(e).multiply(u));
        var right=literal(c);
        if (f!=0) right=right.add(literal(f).multiply(v));
        var result=literal(a);
        if (c!=0 || f!=0) result=result.add(v.multiply(right));
        if (b!=0 || d!=0 || e!=0) result=result.add(u.multiply(left));
        return result;
    }

    private static boolean finite(double t) { return Double.isFinite(t) && Math.abs(t)<1e24; }

    private static boolean matches(double v,double target) {
        return Double.isFinite(v) && Math.abs(v-target)<=1e-10+1e-8*Math.abs(target);
    }
}
