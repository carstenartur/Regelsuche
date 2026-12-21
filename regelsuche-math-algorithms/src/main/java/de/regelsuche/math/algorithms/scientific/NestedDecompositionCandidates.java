package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleBinaryOperator;
import java.util.function.UnaryOperator;

/**
 * Fit-only search for reversible paths meeting multivariate expression blocks.
 * A path carries its inverse, so validation always sees the original response.
 * Principal trigonometric branches are hypotheses, never global identities.
 */
public final class NestedDecompositionCandidates implements EquationCandidateProvider {
    public record Limits(int depth, int beam, int states, boolean factors, boolean rational, boolean reserveUnary) {
        public Limits {
            if (depth < 0 || depth > 30 || beam < 1 || beam > 32 || states < 1 || states > 4096) {
                throw new IllegalArgumentException("Expected depth 0..30, beam 1..32 and states 1..4096");
            }
        }
        public static Limits standard() { return new Limits(8, 8, 1536, true, true, true); }
    }

    private final Limits limits;
    private final boolean chainsOnly;
    private final boolean probe;

    public static NestedDecompositionCandidates guarded() {
        return new NestedDecompositionCandidates(Limits.standard(),false,true);
    }

    /** Enumerate bounded principal inverse chains instead of using beam pruning. */
    public static NestedDecompositionCandidates chains(int depth) {
        return new NestedDecompositionCandidates(new Limits(depth,1,1,false,false,false),true,false);
    }

    public NestedDecompositionCandidates() { this(Limits.standard()); }
    public NestedDecompositionCandidates(Limits limits) { this(limits,false,false); }
    private NestedDecompositionCandidates(Limits limits, boolean chainsOnly, boolean probe) {
        this.probe = probe;
        this.limits = Objects.requireNonNull(limits);
        this.chainsOnly = chainsOnly;
    }
    @Override public String id() { return probe ? "guarded_decomposition_v1" : chainsOnly ? "nested_chains_v1" : "nested_decomposition_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c,c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c, long units) {
        return generate(c, units, EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c, long units, EquationSearchDeadline deadline) {
        // Preserve a separate beam for unary inversions within the original
        // state and generation ceilings. Unused generation work is returned.
        boolean split = limits.factors && limits.reserveUnary && limits.depth > 0 && limits.states >= 3;
        int reserved = split ? limits.states/3 : 0;
        var pure = new Run(c, new Limits(limits.depth,limits.beam,Math.max(1,reserved),
                false,limits.rational,false), units/3, deadline);
        pure.probe = probe;
        if (split) pure.execute();
        long used = units/3 - pure.remaining;
        var mixed = new Limits(limits.depth,limits.beam,limits.states-pure.visited,
                limits.factors,limits.rational,false);
        var run = new Run(c, mixed, units-used, deadline);
        run.probe = probe;
        if (chainsOnly) {
            run.n = Math.min(24,run.y.length);
            run.chains();
        } else run.execute();
        for (var hit : pure.hits) {
            if (run.hits.stream().noneMatch(h -> h.formula.tree().equals(hit.formula.tree()))) run.hits.add(hit);
        }
        var out = run.hits.stream().sorted(Comparator.comparingDouble(Hit::error)
                .thenComparingInt(h -> h.formula.operationCount()))
                .limit(Math.min(12,c.budget().maxCandidates())).map(Hit::formula).toList();
        return new Generation(out, Optional.of(new EquationGenerationEvidence(id(),"nested-split/v1",
                run.status, EquationCandidateWorkBudget.GENERATION_UNIT, units, units-run.remaining,
                Map.of("depth",(long)limits.depth, "beam",(long)limits.beam, "states",chainsOnly ? 65536L : (long)limits.states,
                        "factors",limits.factors ? 1L : 0L, "rational",limits.rational ? 1L : 0L,
                        "unaryReservation",(long)reserved),
                Map.of("rangeRejected",run.rejected+pure.rejected, "visited",(long)run.visited + pure.visited, "unaryVisited",(long)pure.visited,
                        "unaryLimited",pure.status.equals("COMPLETED") ? 0L : 1L,
                        "screened",run.screened + pure.screened, "proposed",(long)out.size()),
                run.status.equals("COMPLETED") ? Set.of() : Set.of(run.status))));
    }

    private record Hit(ScientificFormula formula, double error) {}
    private record Feature(ScientificFormula formula, double[] values) {}
    // Arrays belong to the invocation and are never mutated after insertion.
    private record Values(double[] data) {
        @Override public int hashCode() { return Arrays.hashCode(data); }
        @Override public boolean equals(Object other) {
            return other instanceof Values v && Arrays.equals(data, v.data);
        }
    }

    private record State(double[] values, UnaryOperator<ScientificFormula> inverse, double score) {}

    /** One small reusable QR per dictionary. Reorthogonalize twice, drop dependent
     * columns, keep the triangular change of basis to recover original coefficients. */
    private static final class Block {
        final List<Feature> terms = new ArrayList<>();
        final List<double[]> q = new ArrayList<>();
        final double[][] r = new double[48][48];

        void add(Feature f) {
            int k = q.size();
            if (k >= Math.min(48,f.values.length*2/3)) return;
            double[] v = f.values.clone();
            double norm = Math.sqrt(dot(v,v));
            if (!Double.isFinite(norm) || norm == 0) return;
            for (int i = 0; i < k; i++) r[i][k] = 0;
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < k; i++) {
                    double[] u = q.get(i);
                    double w = dot(u,v);
                    r[i][k] += w;
                    for (int j = 0; j < v.length; j++) v[j] -= w*u[j];
                }
            }
            double size = Math.sqrt(dot(v,v));
            if (!(size > 1e-10*norm) || !Double.isFinite(size)) return;
            r[k][k] = size;
            for (int i = 0; i < v.length; i++) v[i] /= size;
            q.add(v);
            terms.add(f);
        }

        static double dot(double[] a, double[] b) {
            double sum = 0;
            for (int i = 0; i < a.length; i++) sum += a[i]*b[i];
            return sum;
        }

        double error(double[] y, double variance) {
            double[] residual = y.clone();
            for (var u : q) {
                double w = dot(residual,u);
                for (int j = 0; j < y.length; j++) residual[j] -= w*u[j];
            }
            return dot(residual,residual)/variance;
        }

        ScientificFormula recover(double[] y) {
            double[] w = new double[q.size()];
            for (int i = w.length-1; i >= 0; i--) {
                double z = dot(y,q.get(i));
                for (int j = i+1; j < w.length; j++) z -= r[i][j]*w[j];
                w[i] = z/r[i][i];
                if (!Double.isFinite(w[i])) return null;
            }
            return expression(terms,w,0);
        }
    }

    private static ScientificFormula expression(List<Feature> terms, double[] w, int offset) {
        ScientificFormula sum = null;
        for (int i = 0; i < terms.size(); i++) {
            double a = w[i+offset];
            if (Math.abs(a) < 1e-9) continue;
            var f = terms.get(i).formula;
            var term = offset == 0 && i == 0 ? literal(a)
                    : Math.abs(a-1) < 1e-10 ? f : literal(a).multiply(f);
            sum = sum == null ? term : sum.add(term);
        }
        return sum;
    }

    private static final class Run {
        final double[][] x;
        final double[] y;
        final int d;
        int n;
        final Limits limits;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final List<Block> blocks = new ArrayList<>();
        final List<Feature> factors = new ArrayList<>();
        final List<Feature> simple = new ArrayList<>();
        final List<Hit> hits = new ArrayList<>();
        final Set<Values> seen = new HashSet<>();
        double floor;
        long remaining;
        long screened;
        int visited;
        String status = "COMPLETED";

        Run(EquationCandidateContext c, Limits limits, long units, EquationSearchDeadline deadline) {
            x = c.measurements();
            y = c.targets();
            d = x[0].length;
            n = Math.min(96,y.length);
            this.limits = limits;
            this.deadline = deadline;
            budget = c.budget();
            remaining = units;
        }

        // Generation units count tree evaluations and scalar transformations.
        // QR and projections have separate finite row, column and state limits.
        boolean spend(long units) {
            if (!status.equals("COMPLETED")) return false;
            if (deadline.stopRequested()) status = "CANCELLED";
            else if (units > remaining) status = "GENERATION_LIMIT";
            else {
                remaining -= units;
                return true;
            }
            return false;
        }

        Feature feature(ScientificFormula f) {
            if (!spend(n*(2L*f.operationCount()+1))) return null;
            double[] values = new double[n];
            for (int i = 0; i < n; i++) {
                values[i] = f.applyAsDouble(x[i*y.length/n]);
                if (!Double.isFinite(values[i])) return null;
            }
            return new Feature(f,values);
        }

        void dictionary() {
            boolean[] tiny = new boolean[d];
            if (probe) {
                for (int j = 0; j < d; j++) tiny[j] = FormulaRangeProbe.tinyExponential(x,j);
            }
            Block polynomial = new Block(), elementary = new Block(), mixed = new Block();
            blocks.add(polynomial);
            blocks.add(elementary);
            blocks.add(mixed);
            for (int j = -1; j < d; j++) {
                var f = feature(j < 0 ? literal(1) : input(j));
                if (f == null) return;
                simple.add(f);
                if (j >= 0) factors.add(f);
                for (var b : blocks) b.add(f);
            }
            for (int j = 0; j < d; j++) {
                var v = input(j);
                for (int k = j; k < d; k++) {
                    var p = v.multiply(input(k));
                    var f = feature(p);
                    if (f == null) continue;
                    polynomial.add(f);
                    mixed.add(f);
                    if (j < k) {
                        simple.add(f);
                        var sum = feature(v.add(input(k)));
                        if (sum != null) factors.add(sum);
                    }
                }
            }
            for (int j = 0; j < d; j++) {
                var v = input(j);
                var exp = v.exp();
                for (var term : List.of(v.sin(),v.cos(),exp,v.abs().log(),v.abs().sqrt(),
                        literal(1).divide(v),v.abs().log().divide(v),v.sin().divide(v))) {
                    if (tiny[j] && term == exp) continue;
                    var f = feature(term);
                    if (f == null) continue;
                    elementary.add(f);
                    mixed.add(f);
                    factors.add(f);
                }
                for (int k = j+1; k < d; k++) {
                    var u = input(k);
                    var leftExp = u.sin().multiply(exp);
                    var rightExp = v.sin().multiply(u.exp());
                    for (var term : List.of(v.multiply(u).sin(),v.multiply(u).cos(),
                            v.sin().multiply(u.cos()),rightExp,leftExp)) {
                        if ((tiny[j] && term == leftExp) || (tiny[k] && term == rightExp)) continue;
                        var f = feature(term);
                        if (f != null) mixed.add(f);
                    }
                    for (int l = k+1; l < d; l++) {
                        var f = feature(v.multiply(u).multiply(input(l)));
                        if (f != null) polynomial.add(f);
                    }
                }
            }
        }

        // A separate probe enumerates inverse words without a beam score. An
        // orthogonal contrast rejects incompatible leaves cheaply. Only leaves
        // use the test. A poor intermediate fit never suppresses a descendant.
        void chains() {
            if (y.length < 24 || budget.maxCandidates() == 0 || !spend(y.length)) return;
            floor = Math.min(1, Arrays.stream(y).map(Math::abs).max().orElseThrow());
            if (floor < Math.sqrt(Double.MIN_NORMAL)) return;
            var basis = new Block();
            for (int j = -1; j < d; j++) {
                Feature f = feature(j < 0 ? literal(1) : input(j));
                if (f != null) basis.add(f);
            }
            for (int j = 0; j < d; j++) {
                for (int k = j+1; k < d; k++) {
                    var f = feature(input(j).multiply(input(k)));
                    if (f != null) basis.add(f);
                }
            }
            for (int j = 0; j < d; j++) {
                for (int k = j+1; k < d; k++) {
                    var f = feature(input(j).sin().multiply(input(k).cos()));
                    if (f != null) basis.add(f);
                }
            }
            int depth = Math.min(limits.depth,budget.maxDepth()-1);
            double[][] rows = new double[depth+1][n];
            for (int i = 0; i < n; i++) rows[0][i] = y[i*y.length/n];
            double[] contrast = new double[n];
            contrast[n-1] = 1;
            for (var q : basis.q) {
                for (int i = 0; i < n; i++) contrast[i] -= q[n-1]*q[i];
            }
            visit(basis,contrast,rows,new int[depth],0);
        }

        void visit(Block basis, double[] contrast, double[][] rows, int[] path, int depth) {
            if (!spend(0)) return;
            if (visited >= 65536) { status = "STATE_LIMIT"; return; }
            visited++;
            double[] v = rows[depth];
            double norm = Block.dot(v,v);
            double delta = Block.dot(v,contrast);
            if (norm > Double.MIN_NORMAL && Double.isFinite(norm) && delta*delta <= 1e-14*norm) {
                double variation = 0;
                for (double z : v) variation += (z-v[0])*(z-v[0]);
                if (variation > 1e-20*norm && basis.error(v,variation) < 1e-14) {
                    var leaf = basis.recover(v);
                    if (leaf != null && leaf.operationCount() < budget.maxNodes()) {
                        for (int j = depth-1; j >= 0; j--) leaf = switch (path[j]) {
                            case 0 -> leaf.sin();
                            case 1 -> leaf.tanh();
                            case 2 -> leaf.atan();
                            case 3 -> leaf.exp();
                            case 4 -> leaf.log();
                            case 5 -> leaf.cos();
                            default -> leaf.sqrt();
                        };
                        screen(leaf);
                    }
                }
            }
            if (depth == path.length) return;
            double[] next = rows[depth+1];
            for (int op = 0; op < 7; op++) {
                if (depth > 0 && ((op == 3 && path[depth-1] == 4) || (op == 4 && path[depth-1] == 3))) continue;
                if (!spend(4L*n)) return;
                boolean valid = true;
                for (int j = 0; j < n; j++) {
                    double a = v[j];
                    next[j] = switch (op) {
                        case 0 -> Math.asin(a);
                        case 1 -> .5*(Math.log1p(a)-Math.log1p(-a));
                        case 2 -> Math.abs(a) < Math.PI/2 ? Math.tan(a) : Double.NaN;
                        case 3 -> Math.log(a);
                        case 4 -> Math.exp(a);
                        case 5 -> Math.acos(a);
                        default -> a >= 0 ? a*a : Double.NaN;
                    };
                    if (!Double.isFinite(next[j])) { valid = false; break; }
                }
                if (!valid) continue;
                path[depth] = op;
                visit(basis,contrast,rows,path,depth+1);
            }
        }

        void execute() {
            if (y.length < 24 || budget.maxCandidates() == 0 || !spend(y.length)) return;
            floor = Math.min(1, Arrays.stream(y).map(Math::abs).max().orElseThrow());
            if (floor < Math.sqrt(Double.MIN_NORMAL)) return;
            dictionary();
            if (!spend(0)) return;
            double[] sample = new double[n];
            for (int i = 0; i < n; i++) sample[i] = y[i*y.length/n];
            List<State> frontier = new ArrayList<>();
            evaluate(sample, UnaryOperator.identity(), frontier);
            int depth = Math.min(limits.depth,budget.maxDepth()-1);
            for (int i = 0; i <= depth && !frontier.isEmpty(); i++) {
                frontier.sort(Comparator.comparingDouble(State::score));
                List<State> next = new ArrayList<>();
                for (int j = 0; j < Math.min(frontier.size(),limits.beam); j++) {
                    if (!spend(0)) return;
                    var state = frontier.get(j);
                    if (limits.rational && j < 3) rational(state);
                    if (i == depth) continue;
                    unary(state,next);
                    if (limits.factors && j < 2) {
                        int count = Math.min(factors.size(), i == 0 ? 48 : d+4);
                        for (int k = 0; k < count && spend(0); k++) {
                            var f = factors.get(k);
                            extend(state,next,f,(a,b) -> a-b,f.formula::add);
                            extend(state,next,f,(a,b) -> a+b,z -> z.subtract(f.formula));
                            extend(state,next,f,(a,b) -> a/b,f.formula::multiply);
                            extend(state,next,f,(a,b) -> a*b,z -> z.divide(f.formula));
                        }
                    }
                }
                frontier = next;
            }
        }

        void unary(State s, List<State> next) {
            extend(s,next,null,(v,b) -> Math.asin(v),ScientificFormula::sin);
            extend(s,next,null,(v,b) -> Math.acos(v),ScientificFormula::cos);
            extend(s,next,null,(v,b) -> Math.abs(v) < Math.PI/2 ? Math.tan(v) : Double.NaN,ScientificFormula::atan);
            extend(s,next,null,(v,b) -> .5*(Math.log1p(v)-Math.log1p(-v)),ScientificFormula::tanh);
            extend(s,next,null,(v,b) -> Math.log(v),ScientificFormula::exp);
            extend(s,next,null,(v,b) -> Math.exp(v),ScientificFormula::log);
            extend(s,next,null,(v,b) -> 1/v,z -> literal(1).divide(z));
            extend(s,next,null,(v,b) -> v >= 0 ? v*v : Double.NaN,ScientificFormula::sqrt);
            extend(s,next,null,(v,b) -> Math.sqrt(v),z -> z.pow(literal(2)));
        }

        void extend(State s, List<State> next, Feature feature, DoubleBinaryOperator op,
                    UnaryOperator<ScientificFormula> reverse) {
            if (!spend(4L*n)) return;
            double[] a = new double[n];
            for (int j = 0; j < n; j++) {
                a[j] = op.applyAsDouble(s.values[j],feature == null ? 0 : feature.values[j]);
                if (!Double.isFinite(a[j])) return;
            }
            evaluate(a, z -> s.inverse.apply(reverse.apply(z)), next);
        }

        void evaluate(double[] a, UnaryOperator<ScientificFormula> inverse, List<State> next) {
            if (visited >= limits.states) { status = "STATE_LIMIT"; return; }
            if (!spend(4L*n)) return;
            double mean = Arrays.stream(a).average().orElseThrow(), variance = 0;
            for (double v : a) variance += (v-mean)*(v-mean);
            if (!(variance > Double.MIN_NORMAL) || !Double.isFinite(variance)) return;
            if (!seen.add(new Values(a))) return;
            visited++;
            double score = Double.POSITIVE_INFINITY;
            for (var b : blocks) {
                double err = b.error(a,variance);
                if (!Double.isFinite(err)) continue;
                score = Math.min(score,err);
                if (err < 1e-14) {
                    var f = b.recover(a);
                    if (f != null && f.operationCount() < budget.maxNodes()) screen(inverse.apply(f));
                }
            }
            if (Double.isFinite(score)) next.add(new State(a,inverse,score));
        }

        // Joint numerator/denominator recovery on the best response coordinates.
        void rational(State state) {
            int width = Math.min(simple.size(),Math.min(16,n/4));
            if (!spend((long)n*width)) return;
            var cols = new double[2*width-1][n];
            for (int i = 0; i < width; i++) {
                cols[i] = simple.get(i).values.clone();
                if (i == 0) continue;
                for (int j = 0; j < n; j++) {
                    double v = -state.values[j]*cols[i][j];
                    if (!Double.isFinite(v)) return;
                    cols[width+i-1][j] = v;
                }
            }
            var w = CenteredLeastSquares.solveUncenteredFullRank(cols,state.values.clone());
            if (w == null || !Arrays.stream(w).allMatch(Double::isFinite)) return;
            var p = expression(simple.subList(0,width),w,0);
            var q = expression(simple.subList(1,width),w,width);
            if (p != null && q != null) screen(state.inverse.apply(p.divide(literal(1).add(q))));
        }

        boolean probe;
        long rejected;

        void screen(ScientificFormula f) {
            if (!spend(0) || f.operationCount() >= budget.maxNodes()
                    || !ScientificFormulaFit.assessStructure(f,d,y.length,budget).eligible()
                    || !spend((2L*f.operationCount()+4)*y.length)) return;
            screened++;
            double error = 0;
            for (int i = 0; i < y.length; i++) {
                double v = f.applyAsDouble(x[i]);
                if (!Double.isFinite(v)) return;
                error = Math.max(error,Math.abs(v-y[i])/(floor+Math.abs(y[i])));
                if (error > 1e-6) return;
            }
            if (probe && !FormulaRangeProbe.accepts(f,x,y,this::spend)) {
                rejected++;
                return;
            }
            if (hits.stream().noneMatch(h -> h.formula.tree().equals(f.tree()))) hits.add(new Hit(f,error));
        }
    }
}
