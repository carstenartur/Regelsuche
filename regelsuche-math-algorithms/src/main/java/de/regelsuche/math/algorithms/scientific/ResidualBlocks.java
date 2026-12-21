package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Variable projection for two unknown additive blocks. All decisions use fitting rows only. */
public final class ResidualBlocks {
    public enum Op { SIN, COS, EXP, TANH, ATAN, RAW }
    public record Rule(Op first, Op second) implements Comparable<Rule> {
        public Rule {
            if (first.compareTo(second)>0) throw new IllegalArgumentException("noncanonical rule");
        }
        @Override public int compareTo(Rule r) {
            int c=first.compareTo(r.first);
            return c==0 ? second.compareTo(r.second) : c;
        }
    }
    private record Atom(Op op, int axis, double frequency) {
        ScientificFormula formula() {
            var v=input(axis).multiply(literal(frequency));
            return switch (op) {
                case SIN -> v.sin();
                case COS -> v.cos();
                case EXP -> v.exp();
                case TANH -> v.tanh();
                case ATAN -> v.atan();
                case RAW -> v;
            };
        }
        Atom shift(double d) { return new Atom(op,axis,frequency+d); }
    }
    private record Fit(Atom a, Atom b, ScientificFormula formula, double loss, double gain) {
        Rule rule() { return a.op.compareTo(b.op)<=0 ? new Rule(a.op,b.op) : new Rule(b.op,a.op); }
    }
    private final double[][] x;
    private final double[] y;
    private final EquationSearchDeadline deadline;
    private final Map<Rule,Integer> prior=new TreeMap<>();
    private final List<Fit> beam=new ArrayList<>();
    private final List<Atom> atoms=new ArrayList<>();
    private long used;
    private long ceiling;
    private int steps;
    private int improvements;
    private int screens;

    ResidualBlocks(EquationCandidateContext context, Map<String,Rule> sources, EquationSearchDeadline deadline) {
        this.deadline=deadline;
        x=context.measurements();
        y=context.targets();
        Map.copyOf(sources).forEach((key,rule)->{
            if (key.isBlank()) throw new IllegalArgumentException("source");
            prior.merge(rule,1,Integer::sum);
        });
        for (var op:Op.values()) for (int j=0;j<x[0].length;j++) atoms.add(new Atom(op,j,1));
    }

    /** Retain only structural productions verified on separate source rows. */
    public static java.util.Optional<Rule> learn(EquationCandidateContext train, EquationCandidateContext check) {
        if (train.featureCount()!=check.featureCount()) throw new IllegalArgumentException("width");
        var search=new ResidualBlocks(train,Map.of(),EquationSearchDeadline.unlimited());
        search.screen(4_000_000);
        search.deepen(4_000_000);
        var rows=check.measurements();
        var target=check.targets();
        for (var fit:search.beam) {
            boolean ok=true;
            for (int i=0;i<rows.length;i++) {
                double err=Math.abs(fit.formula.applyAsDouble(rows[i])-target[i]);
                if (!(err<=1e-8+1e-6*Math.abs(target[i]))) { ok=false; break; }
            }
            if (ok) return java.util.Optional.of(fit.rule());
        }
        return java.util.Optional.empty();
    }

    long used() { return used; }
    int steps() { return steps; }
    int improvements() { return improvements; }
    int screens() { return screens; }
    private boolean pay(long units) {
        if (deadline.stopRequested() || units>ceiling-used) return false;
        used+=units;
        return true;
    }

    // Reconstruct a missing term from the residual of each single-block solution.
    // Regress both terms jointly before comparing them. QR destroys its work arrays.
    void prefix(long grant) {
        ceiling=used+grant;
        var rules=new ArrayList<>(prior.keySet());
        rules.sort(Comparator.comparingInt((Rule r)->-prior.get(r)));
        for (var r:rules) for (int i=0;i<x[0].length;i++) for (int j=0;j<x[0].length;j++) {
            for (double d:new double[]{.5,1.5,-1}) {
                if (ceiling-used<32L*y.length || deadline.stopRequested()) return;
                var fit=project(new Atom(r.first,i,d),new Atom(r.second,j,d),Double.MAX_VALUE);
                if (fit!=null) keep(fit);
            }
        }
    }

    void screen(long grant) {
        ceiling=used+grant;
        var ordered=new ArrayList<>(atoms);
        ordered.sort(Comparator.comparingInt((Atom a)->-support(a.op)));
        for (var a:ordered) {
            if (!pay(12L*y.length)) break;
            var u=values(a);
            var p=CenteredLeastSquares.solveUncenteredFullRank(new double[][]{ones(),u.clone()},y.clone());
            if (p==null || !Double.isFinite(p[1])) continue;
            double[] residual=new double[y.length];
            double base=0;
            for (int i=0;i<y.length;i++) {
                residual[i]=y[i]-p[0]-p[1]*u[i];
                base+=residual[i]*residual[i];
            }
            if (!Double.isFinite(base) || base==0) continue;
            var seconds=new ArrayList<>(ordered);
            seconds.sort(Comparator.comparingInt((Atom b)->-prior.getOrDefault(rule(a,b),0)));
            for (var b:seconds) {
                if (b.equals(a)) continue;
                if (!pay(12L*y.length)) return;
                var v=values(b);
                var slope=CenteredLeastSquares.solveFullRank(new double[][]{v},residual.clone());
                if (slope==null || !Double.isFinite(slope[0]) || slope[0]==0) continue;
                var fit=project(a,b,base);
                screens++;
                if (fit!=null && fit.gain>0) keep(fit);
            }
        }
    }
    private static Rule rule(Atom a,Atom b) {
        return a.op.compareTo(b.op)<=0 ? new Rule(a.op,b.op) : new Rule(b.op,a.op);
    }
    private int support(Op op) {
        return prior.entrySet().stream().filter(e->e.getKey().first==op || e.getKey().second==op)
                .mapToInt(Map.Entry::getValue).sum();
    }
    private double[] ones() {
        var col=new double[y.length];
        java.util.Arrays.fill(col,1);
        return col;
    }
    private double[] values(Atom a) {
        var f=a.formula();
        var col=new double[y.length];
        for (int i=0;i<y.length;i++) col[i]=f.applyAsDouble(x[i]);
        return col;
    }
    private Fit project(Atom a,Atom b,double previous) {
        if (!pay(32L*y.length)) return null;
        var u=values(a);
        var v=values(b);
        for (int i=0;i<y.length;i++) if (!Double.isFinite(u[i]) || !Double.isFinite(v[i])) return null;
        var p=CenteredLeastSquares.solveUncenteredFullRank(new double[][]{ones(),u.clone(),v.clone()},y.clone());
        if (p==null) return null;
        double loss=0;
        for (int i=0;i<y.length;i++) {
            double e=y[i]-p[0]-p[1]*u[i]-p[2]*v[i];
            loss+=e*e;
        }
        if (!Double.isFinite(loss)) return null;
        var f=literal(p[0]).add(literal(p[1]).multiply(a.formula())).add(literal(p[2]).multiply(b.formula()));
        return new Fit(a,b,f,loss,(previous-loss)/Math.max(previous,1e-300));
    }
    private static boolean same(Atom a,Atom b) { return a.op==b.op && a.axis==b.axis; }
    private void keep(Fit f) {
        for (int i=0;i<beam.size();i++) {
            var old=beam.get(i);
            if ((same(old.a,f.a) && same(old.b,f.b)) || (same(old.a,f.b) && same(old.b,f.a))) {
                if (old.loss<=f.loss) return;
                beam.remove(i);
                break;
            }
        }
        beam.add(f);
        beam.sort(Comparator.comparingDouble(Fit::loss));
        if (beam.size()>8) beam.removeLast();
    }

    // Successive halving. A large relative gain earns an additional local poll.
    void deepen(long grant) {
        ceiling=used+grant;
        int active=beam.size();
        for (double delta=.5;active>0 && delta>=1.0/1024;delta*=.5) {
            for (int k=0;k<active;k++) {
                if (!refine(k,delta)) return;
            }
            beam.sort(Comparator.comparingDouble(Fit::loss));
            active=(active+1)/2;
        }
    }

    private boolean refine(int index,double delta) {
        for (int repeat=0;repeat<3;repeat++) {
            var start=beam.get(index);
            var best=poll(start,delta);
            if (best==null) return false;
            if (best==start) break;
            improvements++;
            beam.set(index,best);
            if (best.gain<.05) break;
        }
        return true;
    }

    // An interrupted four-direction poll must not commit a partial improvement.
    private Fit poll(Fit start,double delta) {
        var best=start;
        for (int axis=0;axis<2;axis++) {
            for (double d:new double[]{-delta,delta}) {
                if (deadline.stopRequested() || ceiling-used<32L*y.length) return null;
                var trial=project(axis==0?start.a.shift(d):start.a,axis==1?start.b.shift(d):start.b,start.loss);
                steps++;
                if (trial!=null && trial.loss<best.loss) best=trial;
            }
        }
        return best;
    }

    List<ScientificFormula> proposals() { return beam.stream().map(Fit::formula).toList(); }
}
