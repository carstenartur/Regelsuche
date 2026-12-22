package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;

/** Fit-only inverse composition. Every branch competes in the original response domain. */
public final class InverseCompositionCandidates implements EquationCandidateProvider {
    @Override public String id() { return "inverse_composition"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        if (units<0) throw new IllegalArgumentException("negative grant");
        var run=new Run(c,units,deadline);
        if (c.budget().maxCandidates()>0 && run.pay(8L*c.observationCount())) run.search(c);
        boolean stopped=deadline.stopRequested();
        String status=stopped?deadline.termination().name():run.work.exhausted?"WORK_LIMIT":"COMPLETED";
        var out=stopped || run.best==null ? List.<ScientificFormula>of() : List.of(run.best);
        return new Generation(out,Optional.of(new EquationGenerationEvidence(id(),"inverse/v1",status,
                EquationCandidateWorkBudget.GENERATION_UNIT,units,run.work.used,
                Map.of("cap",run.work.limit,"depth",(long)c.budget().maxDepth()),
                Map.of("phaseMadMicrorad",run.phaseMadMicrorad,"layers",run.layers,"branches",run.branches,"evolutions",run.evolutions,
                    "phase",run.phase,"pairs",run.pairs,"downweighted",run.downweighted,"added",(long)out.size()),
                status.equals("COMPLETED")?Set.of():Set.of(status))));
    }

    private record Inverse(DoubleUnaryOperator undo,UnaryOperator<ScientificFormula> wrap) {}
    private static final List<Inverse> INVERSES=List.of(
        new Inverse(Math::log,ScientificFormula::exp),
        new Inverse(v->Math.abs(v)<1 ? .5*(Math.log1p(v)-Math.log1p(-v)):Double.NaN,ScientificFormula::tanh),
        new Inverse(v->Math.abs(v)<Math.PI/2 ? Math.tan(v):Double.NaN,ScientificFormula::atan),
        new Inverse(v->v>=0?v*v:Double.NaN,ScientificFormula::sqrt),
        new Inverse(v->1/v,f->literal(1).divide(f)),
        new Inverse(Math::exp,ScientificFormula::log),
        new Inverse(Math::asin,ScientificFormula::sin));
    private record State(double[] target,UnaryOperator<ScientificFormula> wrap,double score) {}

    static final class Run {
        final double[][] x;
        final double[] y;
        final EquationCandidateBudget budget;
        final FrequencyModulationCandidates.Work work;
        final int n,d;
        final List<ScientificFormula> basis=new ArrayList<>();
        long phaseMadMicrorad,layers,branches,evolutions,phase,pairs,downweighted;
        double variance,loss=.025;
        ScientificFormula best;

        Run(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
            x=c.measurements(); y=c.targets(); n=y.length; d=x[0].length;
            budget=c.budget();
            work=new FrequencyModulationCandidates.Work(units,deadline);
        }
        boolean pay(long units) { return work.pay(units); }
        long left() { return work.limit-work.used; }
        void initialize() {
            double mean=Arrays.stream(y).average().orElseThrow();
            for (double v:y) variance+=(v-mean)*(v-mean);
            if (!(variance>0) || !Double.isFinite(variance)) return;
            for (int i=0;i<d;i++) basis.add(input(i));
            for (int i=0;i<d;i++) for (int j=i;j<d;j++) basis.add(input(i).multiply(input(j)));
        }
        void probeInverses() {
            initialize();
            if (!basis.isEmpty()) screenCompositions(20,0);
        }
        void search(EquationCandidateContext c) {
            initialize();
            if (basis.isEmpty()) return;
            for (int i=0;i<d;i++) {
                var a=input(i);
                basis.add(a.sin()); basis.add(a.cos()); basis.add(a.exp()); basis.add(a.tanh());
                basis.add(a.abs()); basis.add(a.multiply(a).add(literal(1)).log());
            }
            basis.addAll(c.seeds().stream().limit(8).toList());
            if (n>=48 && left()>260000 && Arrays.stream(y).min().orElseThrow()<0 && Arrays.stream(y).max().orElseThrow()>0) RecursivePhase.search(this);
            if (loss>1e-23 && d<=3 && left()>100000) screenCompositions(32,left()/2);
            if (loss>1e-23) invert(y,UnaryOperator.identity(),left());
        }

        double check(ScientificFormula f) {
            if (!ScientificFormulaFit.assessStructure(f,d,n,budget).eligible()
                    || !pay((long)n*FormulaTreeOps.nodes(f.tree()))) return Double.POSITIVE_INFINITY;
            double error=0;
            for (int i=0;i<n;i++) {
                double r=f.applyAsDouble(x[i])-y[i];
                error+=r*r;
            }
            error/=variance;
            if (Double.isFinite(error) && error<loss) { best=f; loss=error; }
            return error;
        }

        // A complete quadratic span avoids greedy aliasing on correlated axes.
        ScientificFormula quadratic(double[] target) {
            int m=1+d+d*(d+1)/2;
            if (m>=n || m>budget.maxParameters() || !pay(5L*m*n)) return null;
            double[][] cols=new double[m][n];
            Arrays.fill(cols[0],1);
            for (int j=1;j<m;j++) for (int i=0;i<n;i++)
                cols[j][i]=basis.get(j-1).applyAsDouble(x[i]);
            double[] p=CenteredLeastSquares.solveUncenteredFullRank(cols,target.clone());
            if (p==null || !Arrays.stream(p).allMatch(Double::isFinite)) return null;
            var f=literal(p[0]);
            for (int j=1;j<m;j++) if (Math.abs(p[j])>1e-11)
                f=f.add(literal(p[j]).multiply(basis.get(j-1)));
            return f;
        }

        // Fit a sparse linear combination of multivariate atoms on the inner measurements.
        ScientificFormula project(double[] target) {
            var cols=new ArrayList<double[]>();
            var terms=new ArrayList<ScientificFormula>();
            for (var f:basis) {
                if (!pay((long)n*FormulaTreeOps.nodes(f.tree()))) break;
                double[] col=new double[n];
                boolean ok=true;
                for (int i=0;i<n;i++) {
                    col[i]=f.applyAsDouble(x[i]);
                    if (!Double.isFinite(col[i])) { ok=false; break; }
                }
                if (ok) { cols.add(col); terms.add(f); }
            }
            double[] one=new double[n];
            Arrays.fill(one,1);
            var active=new ArrayList<double[]>();
            active.add(one);
            var selected=new ArrayList<ScientificFormula>();
            double[] residual=target.clone();
            ScientificFormula result=null;
            for (int k=0;k<Math.min(n-2,Math.min(5,budget.maxParameters()-2)) && !cols.isEmpty();k++) {
                if (!pay((long)n*(6*cols.size()+2*active.size()+6))) break;
                double mean=Arrays.stream(residual).average().orElseThrow();
                int at=-1;
                double top=0;
                for (int j=0;j<cols.size();j++) {
                    var v=cols.get(j);
                    double center=Arrays.stream(v).average().orElseThrow(),dot=0,norm=0;
                    for (int i=0;i<n;i++) {
                        double u=v[i]-center;
                        dot+=u*(residual[i]-mean); norm+=u*u;
                    }
                    double score=Math.abs(dot)/Math.sqrt(norm);
                    if (score>top) { top=score; at=j; }
                }
                if (at<0) break;
                active.add(cols.remove(at)); selected.add(terms.remove(at));
                double[] p=CenteredLeastSquares.solveUncenteredFullRank(active.stream().map(double[]::clone).toArray(double[][]::new),target.clone());
                if (p==null || !Arrays.stream(p).allMatch(Double::isFinite)) break;
                result=literal(p[0]);
                for (int j=1;j<p.length;j++) result=result.add(literal(p[j]).multiply(selected.get(j-1)));
                double norm=0,total=0;
                for (int i=0;i<n;i++) {
                    residual[i]=target[i]-p[0];
                    for (int j=1;j<p.length;j++) residual[i]-=p[j]*active.get(j)[i];
                    norm+=residual[i]*residual[i]; total+=target[i]*target[i];
                }
                if (norm<=1e-24*total) break;
            }
            return result;
        }

        // Re-enter the general grammar on a transformed response, with a slice of this grant.
        void evolve(double[] target,UnaryOperator<ScientificFormula> wrap,List<ScientificFormula> seeds,long grant) {
            long cap=Math.min(left(),grant);
            if (cap<32L*n || work.deadline.stopRequested()) return;
            var inner=budget.allowance(Math.min(24,budget.maxCandidates()),cap);
            var valid=seeds.stream().filter(f->FormulaTreeOps.withinBounds(f,d,inner)).toList();
            var ledger=new FormulaSearchWork(inner.withGenerationEvaluations(0),work.deadline);
            var result=RecursiveFormulaSearch.search(new EquationCandidateContext(x,target,valid,inner),
                    ledger,new SearchDiagnostics(false));
            evolutions++;
            if (!pay(ledger.evaluations())) return;
            for (var model:result.models().stream().limit(3).toList())
                model.formula().ifPresent(f->check(wrap.apply(f)));
        }

        // A promising inverse can fit poorly until the next inverse is applied.
        // Screen short paths without pruning by parent score. Verify hits on all rows.
        private void screenCompositions(int rows,long floor) {
            int m=1+d+d*(d+1)/2;
            int sample=Math.min(rows,n);
            if (sample<2*m || m>budget.maxParameters() || !pay(3L*m*sample)) return;
            double[][] cols=new double[m][sample];
            double[] values=new double[sample];
            Arrays.fill(cols[0],1);
            for (int i=0;i<sample;i++) {
                int row=i*n/sample;
                values[i]=y[row];
                for (int j=1;j<m;j++) cols[j][i]=basis.get(j-1).applyAsDouble(x[row]);
            }
            List<State> level=List.of(new State(values,UnaryOperator.identity(),0));

            for (int depth=1;depth<=Math.min(3,budget.maxDepth()) && !level.isEmpty();depth++) {
                var next=new ArrayList<State>();
                for (var parent:level) for (var op:INVERSES) {
                    if (left()<=floor || !pay((2L*m+3)*sample)) return;
                    var t=Arrays.stream(parent.target).map(op.undo).toArray();
                    if (!Arrays.stream(t).allMatch(Double::isFinite)) continue;
                    branches++;
                    layers=Math.max(layers,depth);
                    UnaryOperator<ScientificFormula> wrap=f->parent.wrap.apply(op.wrap.apply(f));
                    if (depth<3) next.add(new State(t,wrap,0));
                    var p=CenteredLeastSquares.solveUncenteredFullRank(
                        Arrays.stream(cols).map(double[]::clone).toArray(double[][]::new),t.clone());
                    if (p==null || !Arrays.stream(p).allMatch(Double::isFinite)) continue;
                    double error=0,norm=0;
                    for (int i=0;i<sample;i++) {
                        double e=t[i]-p[0];
                        for (int j=1;j<m;j++) e-=p[j]*cols[j][i];
                        error+=e*e;
                        norm+=t[i]*t[i];
                    }
                    if (!(error<1e-20*norm)) continue;
                    var f=literal(p[0]);
                    for (int j=1;j<m;j++) if (Math.abs(p[j])>1e-11)
                        f=f.add(literal(p[j]).multiply(basis.get(j-1)));
                    if (check(wrap.apply(f))<1e-23) return;
                }
                level=next;
            }
        }

        void invert(double[] target,UnaryOperator<ScientificFormula> wrap,long grant) {
            long floor=left()-Math.min(grant,left());
            List<State> frontier=List.of(new State(target,wrap,Double.POSITIVE_INFINITY));
            for (int depth=1;depth<budget.maxDepth() && left()>floor && loss>1e-23;depth++) {
                var next=new ArrayList<State>();
                for (var parent:frontier) for (var op:INVERSES) {
                    if (left()<=floor || !pay(n)) return;
                    double[] t=Arrays.stream(parent.target).map(op.undo).toArray();
                    if (!Arrays.stream(t).allMatch(Double::isFinite) || Arrays.equals(t,parent.target)) continue;
                    branches++;
                    layers=Math.max(layers,depth);
                    var f=quadratic(t);
                    if (f==null) f=project(t);
                    if (f==null) continue;
                    UnaryOperator<ScientificFormula> compose=a->parent.wrap.apply(op.wrap.apply(a));
                    double score=check(compose.apply(f));
                    if (score<parent.score || (depth<=2 && Double.isFinite(score))) next.add(new State(t,compose,score));
                    if (loss<=1e-23) return;
                }
                if (next.isEmpty()) break;
                layers=Math.max(layers,depth);
                frontier=next.stream().sorted(Comparator.comparingDouble(State::score)).limit(depth<=2?12:5).toList();
                var first=frontier.getFirst();
                evolve(first.target,first.wrap,List.of(),Math.min(80000,(left()-floor)/8));
            }
        }
    }
}
