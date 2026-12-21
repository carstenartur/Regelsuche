package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;

/**
 * Joins two independently transformed subtrees, allowing shared axes.
 * Scaled two-column projection finds the relative weights under an outer link.
 * Only fitting rows are inspected. Inverse branches are hypotheses.
 */
public final class CoupledSubtreeCandidates implements EquationCandidateProvider {
    private static final int WIDTH = 192;
    private static final int SAMPLE = 24;
    private static final int OUTPUT = 12;

    @Override public String id() { return "coupled_subtrees_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c, long units) {
        return generate(c,units,EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c, long units, EquationSearchDeadline deadline) {
        var run = new Search(c,units,deadline);
        run.execute();
        var evidence = new EquationGenerationEvidence(id(),"subtree-join/v1",run.status,
                EquationCandidateWorkBudget.GENERATION_UNIT,units,units-run.remaining,
                Map.of("width",(long)WIDTH,"sample",(long)SAMPLE,"output",(long)OUTPUT),
                Map.of("branches",(long)run.branches.size(),"pairs",run.pairs,"rangeRejected",run.rejected,
                        "proposed",(long)run.out.size()),
                run.status.equals("COMPLETED") ? Set.of() : Set.of(run.status));
        return new Generation(run.out,Optional.of(evidence));
    }

    private record Column(ScientificFormula formula, double[] values, double scale) {}
    private record Target(double[] values, double scale, UnaryOperator<ScientificFormula> restore) {}

    private static double normalize(double[] v) {
        double norm = 0;
        for (double t : v) norm = Math.hypot(norm,t);
        if (!Double.isFinite(norm) || norm == 0) return 0;
        for (int i=0; i<v.length; i++) v[i] /= norm;
        return norm;
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i=0; i<a.length; i++) sum += a[i]*b[i];
        return sum;
    }

    private static final class Search {
        final double[][] x;
        final double[] y;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final List<Column> branches = new ArrayList<>();
        final List<Target> targets = new ArrayList<>();
        final List<ScientificFormula> out = new ArrayList<>();
        final double[] product = new double[SAMPLE];
        long remaining, pairs, rejected;
        double scale;
        String status = "COMPLETED";

        Search(EquationCandidateContext c, long units, EquationSearchDeadline deadline) {
            x = c.measurements();
            y = c.targets();
            budget = c.budget();
            this.deadline = deadline;
            remaining = units;
        }

        boolean spend(long cost) {
            if (!status.equals("COMPLETED") || out.size() >= Math.min(OUTPUT,budget.maxCandidates())) return false;
            if (deadline.stopRequested()) status = "CANCELLED";
            else if (cost > remaining) status = "GENERATION_LIMIT";
            else {
                remaining -= cost;
                return true;
            }
            return false;
        }

        void branch(ScientificFormula f) {
            if (branches.size() >= WIDTH || !spend(SAMPLE*(2L*f.operationCount()+1))) return;
            var v = new double[SAMPLE];
            for (int i=0; i<SAMPLE; i++) v[i] = f.applyAsDouble(x[i*y.length/SAMPLE]);
            double norm = normalize(v);
            if (norm > 0) branches.add(new Column(f,v,norm));
        }

        void target(DoubleUnaryOperator inverse, UnaryOperator<ScientificFormula> restore) {
            if (!spend(2L*SAMPLE)) return;
            var v = new double[SAMPLE];
            for (int i=0; i<SAMPLE; i++) v[i] = inverse.applyAsDouble(y[i*y.length/SAMPLE]);
            double norm = normalize(v);
            if (norm > 0) targets.add(new Target(v,norm,restore));
        }

        void execute() {
            int d = x[0].length;
            if (d > 8 || y.length < SAMPLE || y.length > 1024 || !spend(y.length)) return;
            scale = Arrays.stream(y).map(Math::abs).max().orElseThrow();
            target(t -> t,f -> f);
            target(Math::asin,ScientificFormula::sin);
            target(t -> .5*(Math.log1p(t)-Math.log1p(-t)),ScientificFormula::tanh);
            target(Math::log,ScientificFormula::exp);
            target(Math::tan,ScientificFormula::atan);
            for (int j=0; j<d; j++) {
                var a = input(j);
                for (var f : List.of(a,a.sin(),a.cos(),a.exp(),a.abs().log(),a.atan(),a.tanh())) branch(f);
            }
            for (int op=0; op<4; op++) {
                for (int j=0; j<d; j++) for (int k=j; k<d; k++) {
                    if (!spend(0)) return;
                    if (j == k && op != 0) continue;
                    var a = input(j);
                    var b = input(k);
                    var inner = switch (op) {
                        case 0 -> a.multiply(b);
                        case 1 -> a.add(b);
                        case 2 -> a.subtract(b);
                        default -> a.divide(b);
                    };
                    for (var f : List.of(inner.sin(),inner.cos(),inner.tanh(),inner.atan(),
                            inner.exp(),inner.abs().log(),inner.abs().sqrt())) branch(f);
                }
            }
            for (int i=0; i<branches.size(); i++) {
                for (int j=i+1; j<branches.size(); j++) {
                    if (!spend(SAMPLE)) return;
                    join(branches.get(i),branches.get(j));
                }
            }
        }

        // All small linear systems operate on unit columns. Reject nearly collinear pairs.
        void join(Column a, Column b) {
            pairs++;
            double cross = dot(a.values,b.values);
            double det = (1-cross)*(1+cross);
            for (int i=0; i<SAMPLE; i++) product[i] = a.values[i]*b.values[i];
            double norm = normalize(product);
            for (Target t : targets) {
                if (det > 1e-10) {
                    double u = dot(a.values,t.values), v = dot(b.values,t.values);
                    double p = (u-cross*v)/det, q = (v-cross*u)/det;
                    if (Math.abs(1-p*u-q*v) < 1e-10 && Math.min(Math.abs(p),Math.abs(q)) > 1e-9) {
                        double left = p*t.scale/a.scale, right = q*t.scale/b.scale;
                        if (Double.isFinite(left) && Double.isFinite(right)) {
                            screen(t.restore.apply(literal(left).multiply(a.formula)
                                    .add(literal(right).multiply(b.formula))));
                        }
                    }
                }
                if (norm == 0) continue;
                double weight = dot(product,t.values);
                if (Math.abs(1-Math.abs(weight)) < 1e-10) {
                    double c = weight*t.scale/norm/a.scale/b.scale;
                    if (Double.isFinite(c)) screen(t.restore.apply(literal(c).multiply(a.formula.multiply(b.formula))));
                }
            }
        }

        void screen(ScientificFormula f) {
            if (!spend(0) || !ScientificFormulaFit.assessStructure(f,x[0].length,y.length,budget).eligible()
                    || !spend((2L*f.operationCount()+4)*y.length)) return;
            for (int i=0; i<y.length; i++) {
                double v = f.applyAsDouble(x[i]);
                if (!Double.isFinite(v) || Math.abs(v-y[i]) > 1e-7*(Math.min(1,scale)+Math.abs(y[i]))) return;
            }
            if (FormulaRangeProbe.accepts(f,x,y,this::spend)) out.add(f);
            else rejected++;
        }
    }
}
