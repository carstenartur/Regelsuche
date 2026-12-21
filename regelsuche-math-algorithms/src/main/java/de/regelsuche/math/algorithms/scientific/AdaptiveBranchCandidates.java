package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Fitting-only arbitration between recursive, transformed-pair and shifted factor proposals. */
public final class AdaptiveBranchCandidates implements EquationCandidateProvider {
    private final boolean pairs;

    public AdaptiveBranchCandidates() { this(true); }
    public AdaptiveBranchCandidates(boolean pairs) { this.pairs = pairs; }

    @Override public String id() { return "adaptive_branches_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c,long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }

    @Override public Generation generate(EquationCandidateContext c,long units,EquationSearchDeadline deadline) {
        long pairLimit = pairs ? Math.min(1_600_000L,units/3) : 0;
        var search = new PairSearch(c,deadline,pairLimit);
        List<ScientificFormula> out = List.of();
        if (pairLimit>0 && c.budget().maxCandidates()>0 && !deadline.stopRequested()) {
            out = search.solve();
        }
        long used = pairLimit-search.left;
        long spent = 0;
        long deferred = 0;
        String status = "COMPLETED";
        if (out.isEmpty() && !deadline.stopRequested()) {
            var branches = new RecursiveBranchCandidates().generateBranches(c,units-used,deadline,true);
            var evidence = branches.evidence().orElseThrow();
            spent = evidence.consumedUnits();
            deferred = evidence.counters().get("deferred");
            out = branches.proposals();
            status = evidence.status();
        }
        long remaining = units-spent-used;
        long shifted = 0;
        if (out.isEmpty() && remaining>0 && !deadline.stopRequested()) {
            var next = new ShiftedFactorCandidates().generate(c,remaining,deadline);
            shifted = next.evidence().orElseThrow().consumedUnits();
            status = next.evidence().orElseThrow().status();
            out = next.proposals();
        }
        if (deadline.stopRequested()) status = "CANCELLED";
        return new Generation(out,Optional.of(new EquationGenerationEvidence(id(),"adaptive-branches/v1",status,
                EquationCandidateWorkBudget.GENERATION_UNIT,units,spent+used+shifted,
                Map.of("pairLimit",pairLimit,"thresholdPercent",10L),
                Map.of("branches",spent,"deferred",deferred,"pairs",used,
                        "shifted",shifted,"pairHit",search.hit ? 1L : 0L,"proposed",(long)out.size()),
                status.equals("COMPLETED") ? Set.of() : Set.of(status))));
    }

    private record Atom(ScientificFormula f,double[] values) {}

    /** QR on a small fitting subset. Cross-multiplication is only a hypothesis generator. */
    private static final class PairSearch {
        final EquationCandidateContext context;
        final EquationSearchDeadline deadline;
        final double[][] x;
        final double[] y;
        final int n;
        long left;
        boolean hit;

        PairSearch(EquationCandidateContext context,EquationSearchDeadline deadline,long limit) {
            this.context=context;
            this.deadline=deadline;
            left=limit;
            x=context.measurements();
            y=context.targets();
            n=Math.min(24,y.length);
        }

        boolean spend(long cost) {
            if (deadline.stopRequested() || cost>left) return false;
            left-=cost;
            return true;
        }

        List<ScientificFormula> solve() {
            if (n<16) return List.of();
            var atoms=new ArrayList<Atom>();
            for (int j=0;j<x[0].length;j++) {
                var u=input(j);
                for (var f:List.of(u,u.log(),u.sqrt(),u.sin(),u.cos(),u.exp(),u.sqrt().sqrt(),
                        u.log().log(),u.sqrt().cos(),u.exp().exp(),literal(1).divide(u))) {
                    if (!spend(n*(2L*f.operationCount()+1))) return List.of();
                    double[] v=new double[n];
                    for (int i=0;i<n;i++) v[i]=f.applyAsDouble(x[i]);
                    if (Arrays.stream(v).allMatch(t -> Double.isFinite(t) && Math.abs(t)<1e20)) atoms.add(new Atom(f,v));
                }
            }
            for (int j=1;j<atoms.size();j++) for (int k=0;k<j;k++) {
                for (boolean ratio:new boolean[]{true,false}) {
                    if (!spend(24L*n)) return List.of();
                    var f=fit(atoms.get(j),atoms.get(k),ratio);
                    if (f!=null && check(f)) {
                        hit=true;
                        return List.of(f);
                    }
                }
            }
            return List.of();
        }

        ScientificFormula fit(Atom a,Atom b,boolean ratio) {
            double[][] cols=new double[ratio ? 5 : 6][n];
            for (int i=0;i<n;i++) {
                double u=a.values[i],v=b.values[i];
                cols[0][i]=1;
                cols[1][i]=u;
                cols[2][i]=v;
                cols[3][i]=ratio ? -u*y[i] : u*u;
                cols[4][i]=ratio ? -v*y[i] : v*v;
                if (!ratio) cols[5][i]=u*v;
                if (!Double.isFinite(cols[3][i]) || !Double.isFinite(cols[4][i])) return null;
            }
            var p=CenteredLeastSquares.solveUncenteredFullRank(cols,Arrays.copyOf(y,n));
            if (p==null || !Arrays.stream(p).allMatch(Double::isFinite)) return null;
            for (int i=0;i<n;i++) {
                double u=a.values[i],v=b.values[i];
                double value=p[0]+p[1]*u+p[2]*v;
                value=ratio ? value/(1+p[3]*u+p[4]*v) : value+p[3]*u*u+p[4]*v*v+p[5]*u*v;
                if (!(Math.abs(value-y[i])<=1e-10+1e-8*Math.abs(y[i]))) return null;
            }
            var f=literal(p[0]);
            f=add(add(f,p[1],a.f),p[2],b.f);
            if (ratio) return f.divide(add(add(literal(1),p[3],a.f),p[4],b.f));
            f=add(add(f,p[3],a.f.multiply(a.f)),p[4],b.f.multiply(b.f));
            return add(f,p[5],a.f.multiply(b.f));
        }

        static ScientificFormula add(ScientificFormula f,double coefficient,ScientificFormula term) {
            return Math.abs(coefficient)<1e-12 ? f : f.add(literal(coefficient).multiply(term));
        }

        boolean check(ScientificFormula f) {
            if (!ScientificFormulaFit.assessStructure(f,x[0].length,y.length,context.budget()).eligible()
                    || !spend((2L*f.operationCount()+4)*y.length)) return false;
            for (int i=0;i<y.length;i++) {
                if (!(Math.abs(f.applyAsDouble(x[i])-y[i])<=1e-10+1e-8*Math.abs(y[i]))) return false;
            }
            return FormulaRangeProbe.accepts(f,x,y,this::spend);
        }
    }
}
