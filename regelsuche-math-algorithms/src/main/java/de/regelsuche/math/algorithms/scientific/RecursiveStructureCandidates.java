package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Bounded, fit-only searches on intermediate measurements. All outputs are
 * portable expressions in the original coordinates and response units.
 * Local derivatives on individual axes are hypotheses, not partial derivatives
 * conditional on the remaining columns. Every proposal is checked on all fit rows.
 */
public final class RecursiveStructureCandidates implements EquationCandidateProvider {
    public enum Method { CENTERS, COEFFICIENTS, DIFFERENTIAL, DECOMPOSITION, RECURSION, ALL }
    private final Method method;

    public RecursiveStructureCandidates() { this(Method.ALL); }
    public RecursiveStructureCandidates(Method method) { this.method = Objects.requireNonNull(method); }
    @Override public String id() { return "recursive_structure_" + method.name().toLowerCase(Locale.ROOT) + "_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
        return generate(context).proposals();
    }
    @Override public Generation generate(EquationCandidateContext context) {
        return generate(context, context.budget().maxEvaluations());
    }
    @Override public Generation generate(EquationCandidateContext context, long assigned) {
        return generate(context, assigned, EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext context, long assigned, EquationSearchDeadline deadline) {
        var run = new Run(context, method, assigned, deadline);
        run.search();
        var out = run.results.stream().sorted(Comparator.comparingDouble(Hit::error))
                .limit(Math.min(16, context.budget().maxCandidates())).map(Hit::formula).toList();
        return new Generation(out, Optional.of(new EquationGenerationEvidence(id(), "intermediate/v1",
                run.status, EquationCandidateWorkBudget.GENERATION_UNIT, assigned, assigned - run.left,
                Map.of("centers", 9L, "maxDepth", 2L, "columns", 48L, "proposals", 16L),
                Map.of("screened", run.screened, "proposed", (long) out.size()),
                run.status.equals("COMPLETED") ? Set.of() : Set.of(run.status))));
    }

    private record Hit(ScientificFormula formula, double error) {}
    private record Jet(double x, double y, double slope) {}

    private static final class Run {
        final double[][] x;
        final double[] y;
        final int d;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final Method method;
        final List<Hit> results = new ArrayList<>();
        long left;
        long screened;
        String status = "COMPLETED";

        Run(EquationCandidateContext context, Method method, long assigned, EquationSearchDeadline deadline) {
            x = context.measurements();
            y = context.targets();
            d = x[0].length;
            budget = context.budget();
            this.deadline = deadline;
            this.method = method;
            left = assigned;
        }

        boolean enabled(Method m) { return method == Method.ALL || method == m; }

        // Reserve transforms and formula evaluations per observation. Pivoted QR
        // is separately bounded by 1024 rows, 48 columns and the fixed dictionaries.
        boolean reserve(long units) {
            if (!status.equals("COMPLETED")) return false;
            if (deadline.stopRequested()) status = "CANCELLED";
            else if (units * y.length > left) status = "GENERATION_LIMIT";
            else {
                left -= units * y.length;
                return true;
            }
            return false;
        }

        void search() {
            if (!reserve(1) || y.length < 24 || budget.maxCandidates() == 0) return;
            // Do not infer a new scale from a response whose every square is
            // subnormal or zero. The ordinary providers still run unchanged.
            if (Arrays.stream(y).allMatch(v -> Math.abs(v) < Math.sqrt(Double.MIN_NORMAL))) {
                status = "SUBNORMAL_SQUARES";
                return;
            }
            for (int j = 0; j < d; j++) {
                if (!reserve(2)) return;
                int axis = j;
                var values = Arrays.stream(x).mapToDouble(r -> r[axis]).toArray();
                var v = input(axis);
                if (enabled(Method.COEFFICIENTS) && reserve(160)) {
                    LocalPowerSeries.fit(values, y, Math.min(18, y.length / 2))
                            .ifPresent(s -> coefficients(v, axis, s));
                }
                if (method == Method.DECOMPOSITION || method == Method.COEFFICIENTS) continue;
                var jets = jets(values);
                if (jets.size() < 6) continue;
                if (enabled(Method.CENTERS)) centers(v, jets);
                if (enabled(Method.DIFFERENTIAL)) differential(v, jets);
                if (enabled(Method.RECURSION)) derivative(v, jets);
            }
            if (enabled(Method.DECOMPOSITION)) decompose();
            if (enabled(Method.RECURSION)) recurse(y, 0, UnaryOperator.identity());
        }

        void screen(ScientificFormula f) {
            if (!reserve(2L * f.operationCount() + 4)
                    || !ScientificFormulaFit.assessStructure(f, d, y.length, budget).eligible()) return;
            screened++;
            double err = 0;
            for (int i = 0; i < y.length; i++) {
                double z = f.applyAsDouble(x[i]);
                if (!Double.isFinite(z)) return;
                err = Math.max(err, Math.abs(z - y[i]) / (1 + Math.abs(y[i])));
                if (err > 2e-5) return;
            }
            if (results.stream().noneMatch(r -> r.formula.tree().equals(f.tree()))) results.add(new Hit(f, err));
        }

        static double[] solve(double[][] columns, double[] target) {
            if (columns.length > 48 || columns.length >= target.length || !finite(target)) return null;
            for (var c : columns) if (!finite(c)) return null;
            var w = CenteredLeastSquares.solveUncenteredFullRank(columns, target.clone());
            return w != null && finite(w) ? w : null;
        }

        static boolean finite(double[] a) { return Arrays.stream(a).allMatch(Double::isFinite); }

        // An intercept and a small dictionary, with explicit domain checks before QR.
        void fit(double[] target, List<ScientificFormula> basis, UnaryOperator<ScientificFormula> inverse) {
            if (basis.size() + 2 >= y.length || basis.size() >= 48 || !finite(target)) return;
            if (!reserve(2 + basis.stream().mapToLong(f -> 2L * f.operationCount() + 2).sum())) return;
            var cols = new double[1 + basis.size()][y.length];
            Arrays.fill(cols[0], 1);
            for (int j = 0; j < basis.size(); j++) {
                for (int i = 0; i < y.length; i++) cols[j + 1][i] = basis.get(j).applyAsDouble(x[i]);
            }
            double[] w = solve(cols, target);
            if (w == null) return;
            var formula = literal(w[0]);
            for (int j = 0; j < basis.size(); j++) {
                if (Math.abs(w[j + 1]) > 1e-10) formula = formula.add(literal(w[j + 1]).multiply(basis.get(j)));
            }
            screen(inverse.apply(formula));
        }

        List<Jet> jets(double[] values) {
            var out = new ArrayList<Jet>();
            if (!reserve(32)) return out;
            Integer[] order = new Integer[values.length];
            for (int i = 0; i < order.length; i++) order[i] = i;
            Arrays.sort(order, Comparator.comparingDouble(i -> values[i]));
            int size = Math.min(40, values.length / 2);
            for (int k = 0; k < 9 && reserve(100); k++) {
                int start = k * (order.length - size) / 8;
                double[] u = new double[size], z = new double[size];
                for (int j = 0; j < size; j++) {
                    int i = order[start + j];
                    u[j] = values[i];
                    z[j] = y[i];
                }
                LocalPowerSeries.fit(u, z, Math.min(12, size - 3)).ifPresent(s -> {
                    double[] c = s.coefficients();
                    double slope = c[1] / s.radius();
                    if (Double.isFinite(slope)) out.add(new Jet(s.center(), c[0], slope));
                });
            }
            return out;
        }

        // Hermite constraints on a single rational function at all local centers.
        // P - y(Q-1) = y and P' - y'(Q-1) - yQ' = y', with Q(0)=1.
        void centers(ScientificFormula v, List<Jet> jets) {
            for (int m = 0; m <= 3; m++) {
                for (int n = 1; n <= 3; n++) {
                    if (!reserve(40)) return;
                    double[][] cols = new double[m + 1 + n][2 * jets.size()];
                    double[] rhs = new double[2 * jets.size()];
                    for (int j = 0; j < jets.size(); j++) {
                        Jet t = jets.get(j);
                        rhs[2*j] = t.y;
                        rhs[2*j+1] = t.slope;
                        cols[0][2*j] = 1;
                        for (int k = 1; k <= Math.max(m,n); k++) {
                            double p = Math.pow(t.x,k), dp = k * Math.pow(t.x,k-1);
                            if (k <= m) {
                                cols[k][2*j] = p;
                                cols[k][2*j+1] = dp;
                            }
                            if (k <= n) {
                                cols[m+k][2*j] = -t.y*p;
                                cols[m+k][2*j+1] = -t.slope*p-t.y*dp;
                            }
                        }
                    }
                    var w = solve(cols, rhs);
                    if (w == null) continue;
                    double[] q = Arrays.copyOfRange(w, m, w.length);
                    q[0] = 1;
                    screen(ScientificFormula.horner(v, Arrays.copyOf(w,m+1)).divide(ScientificFormula.horner(v,q)));
                }
            }
        }

        // Search (k+1)c[k+1] = (a+b*k)c[k] and the stride-two factorial law.
        // Skip k=0 so an unknown additive offset does not bias the recurrence.
        void coefficients(ScientificFormula v, int axis, LocalPowerSeries s) {
            if (!reserve(60)) return;
            double[] c = s.coefficients();
            var t = ScientificFormula.normalizedInput(axis, s.center(), s.radius());
            double[][] cols = new double[2][6];
            double[] rhs = new double[6];
            for (int k = 1; k <= 6; k++) {
                cols[0][k-1] = c[k];
                cols[1][k-1] = k*c[k];
                rhs[k-1] = (k+1)*c[k+1];
            }
            double[] law = solve(new double[][]{cols[0].clone(), cols[1]}, rhs);
            if (law != null) {
                double a = law[0], b = law[1];
                var base = literal(1).subtract(literal(b).multiply(t));
                if (Math.abs(b) < 1e-6) fit(y,List.of(literal(a).multiply(t).exp()),UnaryOperator.identity());
                else if (Math.abs(a) < 1e-6) fit(y,List.of(base.log()),UnaryOperator.identity());
                else if (Double.isFinite(a/b)) fit(y,List.of(base.pow(literal(-a/b))),UnaryOperator.identity());
            }
            for (int k = 1; k <= 6; k++) rhs[k-1] = (k+2)*(k+1)*c[k+2];
            var two = solve(new double[][]{cols[0]}, rhs);
            if (two == null) return;
            var phase = literal(Math.sqrt(Math.abs(two[0]))).multiply(t);
            if (two[0] < 0) fit(y, List.of(phase.sin(),phase.cos()), UnaryOperator.identity());
            else fit(y, List.of(phase.exp(),literal(-1).multiply(phase).exp()), UnaryOperator.identity());
        }

        void differential(ScientificFormula v, List<Jet> jets) {
            if (!reserve(60)) return;
            int n = jets.size();
            var z = jets.stream().mapToDouble(Jet::y).toArray();
            var slope = jets.stream().mapToDouble(Jet::slope).toArray();
            var square = Arrays.stream(z).map(a -> a*a).toArray();
            var one = new double[n];
            Arrays.fill(one, 1);
            // Riccati subfamilies with known closed-form inverses.
            var law = solve(new double[][]{one, square.clone()}, slope);
            if (law != null && law[0] * law[1] < 0) {
                double amp = Math.sqrt(-law[0]/law[1]);
                double rate = law[0]/amp;
                if (Double.isFinite(amp) && Double.isFinite(rate)) {
                    double shift = 0;
                    boolean valid = true;
                    for (Jet t : jets) {
                        if (Math.abs(t.y) >= amp) { valid = false; break; }
                        shift += .5 * Math.log((amp+t.y)/(amp-t.y)) - rate*t.x;
                    }
                    if (valid && Double.isFinite(shift)) {
                        screen(literal(amp).multiply(literal(rate).multiply(v).add(literal(shift/n)).tanh()));
                    }
                }
            }
            law = solve(new double[][]{z.clone(),square}, slope);
            if (law != null && law[0] != 0) {
                double b = law[1]/law[0], c = 0;
                for (Jet t : jets) c += (1/t.y+b)*Math.exp(law[0]*t.x);
                if (Double.isFinite(c) && Double.isFinite(b)) {
                    screen(literal(1).divide(literal(c/n).multiply(literal(-law[0]).multiply(v).exp())
                            .subtract(literal(b))));
                }
            }
            // y'=(a+b*x+c*x^2)y. Integrate the fitted variable coefficient.
            double[] first = new double[n], second = new double[n];
            for (int i = 0; i < n; i++) {
                first[i] = jets.get(i).x*z[i];
                second[i] = jets.get(i).x*first[i];
            }
            law = solve(new double[][]{z,first,second}, slope);
            if (law == null) return;
            var exponent = ScientificFormula.horner(v, new double[]{0,law[0],law[1]/2,law[2]/3});
            fit(y,List.of(exponent.exp()),UnaryOperator.identity());
        }

        // Regress the derived observations against a small integrable dictionary
        // and estimate the missing integration constant on the original samples.
        void derivative(ScientificFormula v, List<Jet> jets) {
            if (!reserve(40)) return;
            var slope = jets.stream().mapToDouble(Jet::slope).toArray();
            double[] ones = new double[jets.size()];
            Arrays.fill(ones, 1);
            var bell = jets.stream().mapToDouble(t -> 1/(1+t.x*t.x)).toArray();
            var w = solve(new double[][]{ones,bell}, slope);
            if (w == null) return;
            var primitive = literal(w[0]).multiply(v).add(literal(w[1]).multiply(v.atan()));
            fit(y,List.of(primitive),UnaryOperator.identity());
        }

        List<ScientificFormula> quadratic() {
            List<ScientificFormula> basis = new ArrayList<>();
            for (int i = 0; i < d; i++) {
                basis.add(input(i));
                for (int j = i; j < d; j++) basis.add(input(i).multiply(input(j)));
            }
            return basis;
        }

        // Strip an invertible outer operation, solve the inner expression and
        // rebuild the original tree. Square roots require one consistent sign.
        void decompose() {
            if (!reserve(12)) return;
            var basis = quadratic();
            double[] exponentiated = Arrays.stream(y).map(Math::exp).toArray();
            fit(exponentiated, basis, ScientificFormula::log);
            if (Arrays.stream(y).allMatch(z -> z >= 0) || Arrays.stream(y).allMatch(z -> z <= 0)) {
                boolean negative = Arrays.stream(y).anyMatch(z -> z < 0);
                fit(Arrays.stream(y).map(z -> z*z).toArray(), basis,
                        f -> negative ? literal(-1).multiply(f.sqrt()) : f.sqrt());
            }
            for (int i = 0; i < d; i++) {
                var more = new ArrayList<>(basis);
                var v = input(i);
                more.add(v.sin());
                more.add(v.cos());
                fit(exponentiated, more, ScientificFormula::log);
                fit(y, more, UnaryOperator.identity());
            }
        }

        // The inverse stack maps a solution of a child problem back to y.
        // Quotients are tried only at the root. This bounds the tree to O(d).
        void recurse(double[] target, int depth, UnaryOperator<ScientificFormula> inverse) {
            if (!reserve(8) || !finite(target)) return;
            if (depth > 0) {
                fit(target, quadratic(), inverse);
                var affine = new ArrayList<ScientificFormula>();
                for (int j = 0; j < d; j++) affine.add(input(j));
                fit(target, affine, inverse);
            }
            if (depth == 2) return;
            if (Arrays.stream(target).allMatch(z -> z > 0) || Arrays.stream(target).allMatch(z -> z < 0)) {
                boolean negative = target[0] < 0;
                recurse(Arrays.stream(target).map(z -> Math.log(Math.abs(z))).toArray(), depth+1,
                        f -> inverse.apply(negative ? literal(-1).multiply(f.exp()) : f.exp()));
            }
            if (depth != 0) return;
            if (Arrays.stream(target).allMatch(z -> z != 0)) {
                recurse(Arrays.stream(target).map(z -> 1/z).toArray(), 1, f -> literal(1).divide(f));
            }
            for (int j = 0; j < d && reserve(4); j++) {
                var v = input(j);
                double[] divided = new double[y.length], product = new double[y.length];
                for (int i = 0; i < y.length; i++) {
                    divided[i] = target[i]/x[i][j];
                    product[i] = target[i]*x[i][j];
                }
                recurse(divided, 1, f -> v.multiply(f));
                recurse(product, 1, f -> f.divide(v));
            }
        }
    }
}
