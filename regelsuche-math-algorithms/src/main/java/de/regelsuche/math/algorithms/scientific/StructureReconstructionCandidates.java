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

/**
 * Opt-in fitting-only reconstruction. Proposals compete in the existing fitter and
 * both validation folds. No target identifiers, external observations or reference
 * expressions are consulted. One invocation represents one response surface.
 */
public final class StructureReconstructionCandidates implements EquationCandidateProvider {
    @Override public String id() { return "structure_reconstruction_v1"; }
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

    @Override public Generation generate(EquationCandidateContext context, long assigned,
                                          EquationSearchDeadline deadline) {
        var search = new Search(context, assigned, deadline);
        search.run();
        var proposals = search.best.stream().sorted(Comparator.comparingDouble(Proposal::error))
                .limit(Math.min(16, context.budget().maxCandidates())).map(Proposal::formula).toList();
        var evidence = new EquationGenerationEvidence(id(), "local-series/v1", search.status,
                EquationCandidateWorkBudget.GENERATION_UNIT, assigned, assigned - search.remaining,
                Map.of("maxProposals", 16L, "maxDegree", 18L, "maxColumns", 48L),
                Map.of("screened", search.screened, "proposed", (long) proposals.size()),
                search.status.equals("COMPLETED") ? Set.of() : Set.of(search.status));
        return new Generation(proposals, Optional.of(evidence));
    }

    private record Proposal(ScientificFormula formula, double error) {}

    /** Conservative reservations for formula nodes and scalar transforms. QR is separately
     * bounded by at most 48 columns, 1024 rows and the finite dictionaries below. */
    private static final class Search {
        final double[][] x;
        final double[] y;
        final EquationCandidateBudget budget;
        final EquationSearchDeadline deadline;
        final List<Proposal> best = new ArrayList<>();
        long remaining;
        long screened;
        String status = "COMPLETED";

        Search(EquationCandidateContext context, long assigned, EquationSearchDeadline deadline) {
            x = context.measurements();
            y = context.targets();
            budget = context.budget();
            this.deadline = deadline;
            remaining = assigned;
        }

        boolean reserve(long perRow) {
            if (!status.equals("COMPLETED")) return false;
            if (deadline.stopRequested()) status = "CANCELLED";
            else if (remaining < perRow * y.length) status = "GENERATION_LIMIT";
            else {
                remaining -= perRow * y.length;
                return true;
            }
            return false;
        }

        void run() {
            if (deadline.stopRequested()) {
                status = "CANCELLED";
                return;
            }
            if (y.length < 16 || budget.maxCandidates() == 0 || budget.maxEvaluations() == 0) return;
            for (int j = 0; j < x[0].length; j++) {
                if (!reserve(128)) return;
                int axis = j;
                double[] values = Arrays.stream(x).mapToDouble(row -> row[axis]).toArray();
                var series = LocalPowerSeries.fit(values, y, Math.min(18, y.length / 2));
                if (series.isPresent()) scalar(j, series.orElseThrow());
                polynomial(j, Arrays.stream(values).distinct().limit(14).count());
                lattice(j, values);
            }
            if (!reserve(4)) return;
            surface(y, Transform.PLAIN);
            if (Arrays.stream(y).allMatch(v -> v > 0) || Arrays.stream(y).allMatch(v -> v < 0)) {
                surface(Arrays.stream(y).map(v -> Math.log(Math.abs(v))).toArray(), Transform.LOG);
                double[] squared = Arrays.stream(y).map(v -> v * v).toArray();
                if (finite(squared)) surface(squared, Transform.SQUARE);
            }
            if (x[0].length > 1) {
                rationalSurface();
                cubicProducts();
                additive();
            }
        }

        void screen(ScientificFormula formula) {
            if (!ScientificFormulaFit.assessStructure(formula, x[0].length, y.length, budget).eligible()
                    || !reserve(2L * formula.operationCount() + 6)) return;
            screened++;
            double error = 0;
            for (int i = 0; i < y.length; i++) {
                double v = formula.applyAsDouble(x[i]);
                if (!Double.isFinite(v)) return;
                error = Math.max(error, Math.abs(v - y[i]) / (1 + Math.abs(y[i])));
                if (error > 1e-5) return;
            }
            if (best.stream().noneMatch(p -> p.formula.tree().equals(formula.tree()))) {
                best.add(new Proposal(formula, error));
            }
        }

        double[] solve(List<ScientificFormula> terms, double[] target) {
            if (terms.size() > 48 || terms.size() + 2 >= y.length) return null;
            long charge = terms.stream().mapToLong(t -> 2L * t.operationCount() + 1).sum();
            if (!reserve(charge)) return null;
            double[][] cols = new double[terms.size()][y.length];
            for (int j = 0; j < terms.size(); j++) {
                for (int i = 0; i < y.length; i++) cols[j][i] = terms.get(j).applyAsDouble(x[i]);
                if (!finite(cols[j])) return null;
            }
            double[] w = CenteredLeastSquares.solveUncenteredFullRank(cols, target.clone());
            return w != null && finite(w) ? w : null;
        }

        static boolean finite(double[] a) { return Arrays.stream(a).allMatch(Double::isFinite); }

        static ScientificFormula sum(List<ScientificFormula> terms, double[] w) {
            ScientificFormula result = null;
            for (int j = 0; j < terms.size(); j++) {
                // Screen the pruned expression itself, including the original domain.
                if (Math.abs(w[j]) < 1e-11) continue;
                var term = j == 0 ? literal(w[j]) : literal(w[j]).multiply(terms.get(j));
                result = result == null ? term : result.add(term);
            }
            return result == null ? literal(0) : result;
        }

        void linear(List<ScientificFormula> terms) {
            double[] weights = solve(terms, y);
            if (weights != null) screen(sum(terms, weights));
        }

        void polynomial(int axis, long distinct) {
            var terms = new ArrayList<>(List.of(literal(1), input(axis)));
            for (int k = 2; k <= 10 && k + 2 < distinct; k++) {
                terms.add(input(axis).pow(literal(k)));
                if (k >= 3) linear(terms);
            }
        }

        void scalar(int axis, LocalPowerSeries series) {
            var v = input(axis);
            var t = ScientificFormula.normalizedInput(axis, series.center(), series.radius());
            for (int n = 1; n <= 2; n++) {
                for (int m = 0; m <= 3; m++) {
                    if (!reserve(4)) return;
                    var estimate = series.pade(m, n);
                    if (estimate.isEmpty() || estimate.get().denominatorZeroInUnitInterval()) continue;
                    var p = estimate.orElseThrow();
                    screen(ScientificFormula.horner(t, p.numerator()).divide(ScientificFormula.horner(t, p.denominator())));
                    var basis = new ArrayList<>(List.of(literal(1)));
                    for (int j = 1; j <= m; j++) basis.add(j == 1 ? v : v.pow(literal(j)));
                    rational(basis, n == 1 ? List.of(v) : List.of(v, v.multiply(v)), series);
                }
            }
            var c = series.coefficients();
            if (c[2] != 0) {
                // For log and square-root branches, two successive Taylor coefficients
                // determine the distance from the center to the candidate branch point.
                for (int divisor : new int[]{2, 4}) {
                    double distance = -series.radius() * c[1] / (divisor * c[2]);
                    double branch = series.center() - distance;
                    if (!Double.isFinite(branch) || Math.abs(distance) <= series.radius()) continue;
                    var shifted = distance > 0 ? v.subtract(literal(branch)) : literal(branch).subtract(v);
                    linear(List.of(literal(1), divisor == 2 ? shifted.log() : shifted.sqrt()));
                }
            }
            series.derivativeLaw().ifPresent(law -> {
                double a = law.a() / 2;
                double disc = a * a + law.b();
                double b = Math.sqrt(Math.abs(disc));
                if (!Double.isFinite(b) || b == 0 || Math.abs(a) + b > 24) return;
                double rate = a / series.radius();
                double freq = b / series.radius();
                if (!Double.isFinite(rate) || !Double.isFinite(freq)) return;
                if (disc < 0) {
                    var envelope = v.multiply(literal(rate)).exp();
                    var phase = v.multiply(literal(freq));
                    linear(List.of(literal(1), envelope.multiply(phase.sin()), envelope.multiply(phase.cos())));
                } else if (Double.isFinite(rate + freq) && Double.isFinite(rate - freq)) {
                    linear(List.of(literal(1), v.multiply(literal(rate + freq)).exp(),
                            v.multiply(literal(rate - freq)).exp()));
                }
            });
        }

        // Refine P/Q against the observations via P - y(Q-1) = y.
        void rational(List<ScientificFormula> p, List<ScientificFormula> q, LocalPowerSeries domain) {
            int n = p.size() + q.size();
            if (n > 48 || n + 2 >= y.length || !reserve(5L * n)) return;
            double[][] cols = new double[n][y.length];
            for (int i = 0; i < y.length; i++) {
                for (int j = 0; j < p.size(); j++) cols[j][i] = p.get(j).applyAsDouble(x[i]);
                for (int j = 0; j < q.size(); j++) cols[p.size() + j][i] = -y[i] * q.get(j).applyAsDouble(x[i]);
            }
            for (var col : cols) if (!finite(col)) return;
            double[] w = CenteredLeastSquares.solveUncenteredFullRank(cols, y.clone());
            if (w == null || !finite(w)) return;
            var denominator = literal(1);
            for (int j = 0; j < q.size(); j++) {
                double factor = w[p.size() + j];
                if (Math.abs(factor) > 1e-11) denominator = denominator.add(literal(factor).multiply(q.get(j)));
            }
            if (domain != null) {
                double a = q.size() == 2 ? w[p.size() + 1] : 0;
                double b = w[p.size()];
                double h = domain.center(), r = domain.radius();
                double constant = 1 + h * (b + a * h);
                double first = r * (b + 2 * h * a) / constant;
                double second = r * r * a / constant;
                if (!Double.isFinite(first) || !Double.isFinite(second)
                        || new LocalPowerSeries.Pade(new double[]{1}, new double[]{1, first, second})
                            .denominatorZeroInUnitInterval()) return;
            }
            screen(sum(p, w).divide(denominator));
        }

        enum Transform { PLAIN, LOG, SQUARE }

        void surface(double[] target, Transform transform) {
            var terms = new ArrayList<>(List.of(literal(1)));
            int d = x[0].length;
            for (int j = 0; j < d; j++) terms.add(input(j));
            for (int j = 0; j < d; j++) {
                for (int k = j; k < d; k++) terms.add(input(j).multiply(input(k)));
            }
            // Quadratic Taylor form: diagonal coefficients are Hjj/2, cross terms Hjk.
            // In log space the gradient is the logarithmic derivative. Integrating a
            // power law adds log|x|; mixed terms permit nonseparable surfaces.
            transformed(terms, target, transform);
            if (transform == Transform.LOG) {
                var logs = new ArrayList<>(terms.subList(0, d + 1));
                for (int j = 0; j < d; j++) {
                    int axis = j;
                    if (Arrays.stream(x).allMatch(row -> row[axis] != 0)) logs.add(input(j).abs().log());
                }
                transformed(logs, target, transform);
                terms.addAll(logs.subList(d + 1, logs.size()));
                transformed(terms, target, transform);
            }
        }

        void transformed(List<ScientificFormula> terms, double[] target, Transform transform) {
            double[] w = solve(terms, target);
            if (w == null) return;
            var formula = sum(terms, w);
            switch (transform) {
                case PLAIN -> screen(formula);
                case LOG -> screen(literal(Math.signum(y[0])).multiply(formula.exp()));
                case SQUARE -> screen(literal(Math.signum(y[0])).multiply(formula.sqrt()));
            }
        }

        void rationalSurface() {
            var basis = new ArrayList<>(List.of(literal(1)));
            var q = new ArrayList<ScientificFormula>();
            for (int i = 0; i < x[0].length; i++) {
                basis.add(input(i));
                for (int j = i; j < x[0].length; j++) q.add(input(i).multiply(input(j)));
            }
            rational(basis, q, null);
        }

        // The second difference of an affine trend vanishes. A geometric
        // tail on a consecutive integer lattice is therefore directly observable.
        void lattice(int axis, double[] values) {
            if (!reserve(16)) return;
            var samples = new java.util.TreeMap<Integer, Double>();
            for (int i = 0; i < values.length; i++) {
                if (values[i] != Math.rint(values[i]) || Math.abs(values[i]) > 1_000_000) return;
                var old = samples.put((int) values[i], y[i]);
                if (old != null && old.doubleValue() != y[i]) return;
            }
            if (samples.size() < 6) return;
            var v = input(axis);
            var parity = literal(-1).pow(v);
            linear(List.of(literal(1), v, parity, v.multiply(parity)));
            if (samples.lastKey() - samples.firstKey() + 1 != samples.size()) return;
            double[] diff = samples.values().stream().mapToDouble(Double::doubleValue).toArray();
            for (int k = 1; k <= 3; k++) {
                for (int i = 0; i < diff.length - k; i++) diff[i] = diff[i + 1] - diff[i];
            }
            double ratio = diff[1] / diff[0];
            if (!Double.isFinite(ratio) || ratio == 0 || ratio == 1) return;
            linear(List.of(literal(1), v, v.multiply(v), literal(ratio).pow(v)));
        }

        // Probe additive separation only when the local mixed curvature is small.
        // Confirm on all fit observations; the independent folds remain untouched.
        void additive() {
            int d = x[0].length;
            if (!reserve(10L * d + 4L * d * d)) return;
            double[] center = new double[d];
            double[] width = new double[d];
            for (int j = 0; j < d; j++) {
                int axis = j;
                var range = Arrays.stream(x).mapToDouble(row -> row[axis]).summaryStatistics();
                center[j] = range.getMin() / 2 + range.getMax() / 2;
                width[j] = range.getMax() / 2 - range.getMin() / 2;
                if (!(width[j] > 0)) return;
            }
            var local = LocalQuadratic.fit(x, y, center, width, 1e-10);
            if (local.isEmpty()) return;
            double diagonal = 0;
            double mixed = 0;
            for (int i = 0; i < d; i++) {
                diagonal += Math.abs(local.get().hessian(i, i)) * width[i] * width[i];
                for (int j = 0; j < i; j++) mixed += Math.abs(local.get().hessian(i, j)) * width[i] * width[j];
            }
            if (mixed > 0.25 * diagonal) return;
            var basis = new ArrayList<>(List.of(literal(1)));
            for (int i = 0; i < d; i++) {
                var v = input(i);
                basis.add(v);
                basis.add(v.sin());
                basis.add(v.cos());
                if (center[i] > width[i]) {
                    basis.add(v.log());
                    basis.add(v.sqrt());
                }
            }
            linear(basis);
        }

        void cubicProducts() {
            for (int i = 0; i < x[0].length; i++) {
                var terms = new ArrayList<>(List.of(literal(1), input(i)));
                for (int j = 0; j < x[0].length; j++) terms.add(input(i).multiply(input(j).pow(literal(2))));
                linear(terms);
            }
        }
    }
}
