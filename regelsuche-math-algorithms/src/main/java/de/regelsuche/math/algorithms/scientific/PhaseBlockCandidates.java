package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Bounded inverse phase lifting and rank-one numerator recovery. */
public final class PhaseBlockCandidates implements EquationCandidateProvider {
    private static final long CAP = 240_000;
    private static final int SAMPLE = 16;

    @Override public String id() { return "phase_blocks_v1"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext c) { return generate(c).proposals(); }
    @Override public Generation generate(EquationCandidateContext c) { return generate(c, c.budget().maxEvaluations()); }
    @Override public Generation generate(EquationCandidateContext c, long units) {
        return generate(c, units, EquationSearchDeadline.unlimited());
    }
    @Override public Generation generate(EquationCandidateContext c, long units, EquationSearchDeadline deadline) {
        long allowed = Math.min(CAP, units);
        var search = new Search(c, allowed, deadline);
        search.run();
        var out = search.answer == null ? List.<ScientificFormula>of() : List.of(search.answer);
        return new Generation(out, Optional.of(new EquationGenerationEvidence(id(), "phase-blocks/v1",
                search.status, EquationCandidateWorkBudget.GENERATION_UNIT, units, allowed - search.left,
                Map.of("cap", CAP), Map.of("proposed", (long) out.size(), "lifts", search.lifts,
                "systems", search.systems), search.status.equals("COMPLETED") ? Set.of() : Set.of(search.status))));
    }

    private record Atom(ScientificFormula formula, double[] values) {}

    private static final class Search {
        final EquationCandidateContext context;
        final double[][] x;
        final double[] y;
        final EquationSearchDeadline deadline;
        long left, lifts, systems;
        ScientificFormula answer;
        String status = "COMPLETED";

        Search(EquationCandidateContext context, long left, EquationSearchDeadline deadline) {
            this.context = context;
            this.left = left;
            this.deadline = deadline;
            x = context.measurements();
            y = context.targets();
        }

        boolean spend(long cost) {
            if (answer != null || !status.equals("COMPLETED")) return false;
            if (deadline.stopRequested()) status = "CANCELLED";
            else if (cost > left) status = "GENERATION_LIMIT";
            else {
                left -= cost;
                return true;
            }
            return false;
        }

        void run() {
            if (!spend(0) || y.length < 24 || context.budget().maxCandidates() == 0) return;
            var atoms = new ArrayList<Atom>();
            for (int op = 0; op < 5; op++) {
                for (int j = 0; j < x[0].length; j++) {
                    var a = input(j);
                    var f = switch (op) {
                        case 0 -> a;
                        case 1 -> a.sin();
                        case 2 -> a.cos();
                        case 3 -> a.multiply(a);
                        default -> a.log();
                    };
                    if (!spend(SAMPLE * (2L * f.operationCount() + 2))) return;
                    double[] values = new double[SAMPLE];
                    boolean valid = true;
                    for (int i = 0; i < SAMPLE; i++) {
                        values[i] = f.applyAsDouble(x[i]);
                        valid &= Double.isFinite(values[i]) && Math.abs(values[i]) < 1e12;
                    }
                    if (valid) atoms.add(new Atom(f, values));
                }
            }
            boolean bounded = true;
            for (int i = 0; i < SAMPLE; i++) bounded &= Math.abs(y[i]) <= 1;
            // Interleave both searches so neither consumes the entire budget first.
            for (int j = 1; j < atoms.size(); j++) {
                for (int i = 0; i < j; i++) {
                    var a = atoms.get(i);
                    var b = atoms.get(j);
                    if (bounded) phase(a, b);
                    for (int k = 0; k < Math.min(atoms.size(), Math.max(x[0].length, j + 1)); k++) {
                        if (!spend(0)) return;
                        if (k != i && k != j) rational(a, b, atoms.get(k));
                    }
                }
            }
        }

        void phase(Atom a, Atom b) {
            if (!spend(10L * SAMPLE * SAMPLE)) return;
            // Anchor the first phase in [0,pi] by cosine symmetry. Choose two
            // further rows with maximal area to reduce numerical amplification.
            int p = 0, q = 0;
            double det = 0;
            for (int i = 1; i < SAMPLE; i++) for (int j = i + 1; j < SAMPLE; j++) {
                double d = (a.values[i] - a.values[0]) * (b.values[j] - b.values[0])
                        - (a.values[j] - a.values[0]) * (b.values[i] - b.values[0]);
                if (Math.abs(d) > Math.abs(det)) {
                    det = d;
                    p = i;
                    q = j;
                }
            }
            if (det == 0) return;
            double first = Math.acos(y[0]);
            for (double u : branches(y[p])) for (double v : branches(y[q])) {
                if (!spend(18)) return;
                lifts++;
                double s = ((u - first) * (b.values[q] - b.values[0])
                        - (v - first) * (b.values[p] - b.values[0])) / det;
                double t = ((v - first) * (a.values[p] - a.values[0])
                        - (u - first) * (a.values[q] - a.values[0])) / det;
                double c = first - s * a.values[0] - t * b.values[0];
                boolean ok = true;
                for (int i = 0; i < SAMPLE; i++) {
                    if (!spend(7)) return;
                    if (!matches(Math.cos(c + s * a.values[i] + t * b.values[i]), y[i])) {
                        ok = false;
                        break;
                    }
                }
                if (ok) verify(literal(c).add(literal(s).multiply(a.formula))
                        .add(literal(t).multiply(b.formula)).cos());
            }
        }

        static double[] branches(double value) {
            double z = Math.acos(value);
            return new double[]{z, -z, Math.TAU - z, Math.TAU + z, z - Math.TAU, -z - Math.TAU,
                    2 * Math.TAU - z, 2 * Math.TAU + z, z - 2 * Math.TAU, -z - 2 * Math.TAU};
        }

        void rational(Atom a, Atom b, Atom d) {
            if (!spend(18L * SAMPLE)) return;
            systems++;
            double[][] cols = new double[5][SAMPLE];
            for (int i = 0; i < SAMPLE; i++) {
                cols[0][i] = 1;
                cols[1][i] = a.values[i];
                cols[2][i] = b.values[i];
                cols[3][i] = a.values[i] * b.values[i];
                cols[4][i] = -y[i] * d.values[i];
                if (!Double.isFinite(cols[4][i])) return;
            }
            var p = CenteredLeastSquares.solveUncenteredFullRank(cols, java.util.Arrays.copyOf(y, SAMPLE));
            if (p == null || !matches(p[0] * p[3], p[1] * p[2])) return;
            var leftBlock = literal(p[0]).add(literal(p[1]).multiply(a.formula));
            var rightBlock = literal(p[2]).add(literal(p[3]).multiply(a.formula));
            var top = leftBlock.add(b.formula.multiply(rightBlock));
            var bottom = literal(1).add(literal(p[4]).multiply(d.formula));
            verify(top.divide(bottom));
        }

        void verify(ScientificFormula f) {
            var budget = context.budget();
            if (f.depth() + 2 > budget.maxDepth()
                    || !ScientificFormulaFit.assessStructure(f, x[0].length, y.length, budget).eligible()) return;
            double low = y[0], high = y[0], worst = 0;
            for (int i = 0; i < y.length; i++) {
                if (!spend(2L * f.operationCount() + 4)) return;
                double predicted = f.applyAsDouble(x[i]);
                if (!matches(predicted, y[i])) return;
                low = Math.min(low, y[i]);
                high = Math.max(high, y[i]);
                worst = Math.max(worst, Math.abs(predicted - y[i]));
            }
            // An absolute tolerance alone can accept a zero fit to a tiny signal.
            double span = high - low;
            if (!(span > 0) || !Double.isFinite(span) || worst > 1e-10 * span) return;
            if (FormulaRangeProbe.accepts(f, x, y, this::spend)) answer = f;
        }

        static boolean matches(double v, double target) {
            return Double.isFinite(v) && Math.abs(v - target) <= 1e-10 + 1e-8 * Math.abs(target);
        }
    }
}
