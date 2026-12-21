package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Fit (a+b*u+c*v)/(1+d*tree(u,v)+e*w) on fitting rows only. */
public final class RecursiveDenominatorCandidates implements EquationCandidateProvider {
    private static final long CAP = 4_000_000;
    @Override public String id() { return "recursive_denominator_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        var search = new Search(c,Math.min(CAP,units),deadline);
        search.run();
        return new Generation(search.out,Optional.of(new EquationGenerationEvidence(id(),"recursive-denominator/v1",
                search.status,EquationCandidateWorkBudget.GENERATION_UNIT,units,Math.min(CAP,units)-search.left,
                Map.of("cap",CAP,"rows",16L,"depth",2L),
                Map.of("fits",search.fits,"proposed",(long)search.out.size()),
                search.status.equals("COMPLETED") ? Set.of() : Set.of(search.status))));
    }

    private record Atom(int axis,ScientificFormula f,double[] x) {}

    private static final class Search {
        final double[][] x;
        final double[] y;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final List<Atom> atoms = new ArrayList<>();
        final List<ScientificFormula> out = new ArrayList<>();
        long left,fits;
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

        Atom atom(int j,ScientificFormula f) {
            if (!spend(16L*(1+2*f.operationCount()))) return null;
            double[] v=new double[16];
            for (int i=0;i<16;i++) {
                v[i]=f.applyAsDouble(x[i*y.length/16]);
                if (!Double.isFinite(v[i]) || Math.abs(v[i])>1e24) return null;
            }
            return new Atom(j,f,v);
        }

        void run() {
            if (!spend(0) || y.length<24 || budget.maxCandidates()==0) return;
            for (int j=0;j<x[0].length;j++) {
                var u=input(j);
                for (var f:List.of(u,u.log(),u.sqrt(),u.sin(),u.cos(),u.exp())) {
                    var a=atom(j,f);
                    if (a!=null) atoms.add(a);
                }
            }
            // Traverse by depth so that all shallow pairs can compete before deeper trees.
            for (int depth=0;depth<=2;depth++) {
                for (int i=0;i<atoms.size();i++) for (int j=0;j<i;j++) {
                    if (!spend(0)) return;
                    Atom u=atoms.get(i),v=atoms.get(j);
                    if (depth==0) visit(u,v,u.f.multiply(v.f));
                    else if (depth==1) {
                        visit(u,v,u.f.add(v.f).sin());
                        visit(u,v,u.f.add(v.f).cos());
                        visit(u,v,u.f.add(v.f).sqrt());
                    } else {
                        descend(u,v,v.f,2);
                        descend(v,u,u.f,2);
                    }
                }
            }
        }

        void descend(Atom u,Atom v,ScientificFormula child,int depth) {
            if (!spend(0)) return;
            var divisor=literal(1).add(child.multiply(child));
            visit(u,v,u.f.divide(divisor));
            if (depth>1) descend(u,v,v.f.divide(divisor),depth-1);
        }

        void visit(Atom u,Atom v,ScientificFormula tree) {
            var h=atom(-1,tree);
            if (h==null) return;
            for (var w:atoms) {
                if (x[0].length>=3 && (w.axis==u.axis || w.axis==v.axis)) continue;
                if (!spend(16L*20)) return;
                double[][] a=new double[5][16];
                double[] b=new double[16];
                for (int i=0;i<16;i++) {
                    b[i]=y[i*y.length/16];
                    a[0][i]=1;
                    a[1][i]=u.x[i];
                    a[2][i]=v.x[i];
                    a[3][i]=-b[i]*h.x[i];
                    a[4][i]=-b[i]*w.x[i];
                    if (!Double.isFinite(a[3][i]) || !Double.isFinite(a[4][i])) return;
                }
                fits++;
                var p=CenteredLeastSquares.solveUncenteredFullRank(a,b);
                if (p==null || !Arrays.stream(p).allMatch(Double::isFinite)) continue;
                boolean valid=true;
                for (int i=0;i<16;i++) {
                    double pred=(p[0]+p[1]*u.x[i]+p[2]*v.x[i])/(1+p[3]*h.x[i]+p[4]*w.x[i]);
                    if (!matches(pred,y[i*y.length/16])) { valid=false; break; }
                }
                if (!valid) continue;
                var top=literal(p[0]).add(literal(p[1]).multiply(u.f)).add(literal(p[2]).multiply(v.f));
                var bottom=literal(1).add(literal(p[3]).multiply(tree)).add(literal(p[4]).multiply(w.f));
                var f=top.divide(bottom);
                if (!ScientificFormulaFit.assessStructure(f,x[0].length,y.length,budget).eligible()
                        || !spend((2L*f.operationCount()+4)*y.length)) continue;
                for (int i=0;i<y.length;i++) {
                    if (!matches(f.applyAsDouble(x[i]),y[i])) { valid=false; break; }
                }
                if (!valid || !FormulaRangeProbe.accepts(f,x,y,this::spend)) continue;
                // The common fitter adds an affine wrapper (two levels). Hoist the deeper
                // summand and recheck binary64 evaluation before passing the proposal on.
                if (f.depth()+2>budget.maxDepth()) {
                    var reordered=literal(1).add(literal(p[4]).multiply(w.f)).add(literal(p[3]).multiply(tree));
                    f=top.divide(reordered);
                    if (f.depth()+2>budget.maxDepth() || !spend((2L*f.operationCount()+4)*y.length)) return;
                    for (int i=0;i<y.length;i++) if (!matches(f.applyAsDouble(x[i]),y[i])) return;
                    if (!FormulaRangeProbe.accepts(f,x,y,this::spend)) return;
                }
                out.add(f);
            }
        }

        static boolean matches(double v,double target) {
            return Double.isFinite(v) && Math.abs(v-target)<=1e-10+1e-8*Math.abs(target);
        }
    }
}
