package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Fitting-only proposals for short elementary responses of a learned linear projection.
 * Local linear gradient outer products initialize the projection; the ordinary common
 * fitter remains responsible for all coefficients and the ordinary holdouts for validation.
 * Preprocessing has its own bounds and counters, separate from the common fit ledger.
 */
public final class ProjectedResponseCandidates implements EquationCandidateProvider {
    public record Limits(int maxRows, int maxNeighbors, int maxDirections, int maxScreened,
                         long maxNodeEvaluations, int maxProposals) {
        public Limits {
            if (maxRows < 12 || maxRows > 256 || maxNeighbors < 4 || maxNeighbors > maxRows
                    || maxDirections < 1 || maxDirections > 2 || maxScreened < 0 || maxScreened > 4096
                    || maxNodeEvaluations < 0 || maxNodeEvaluations > 100_000_000L
                    || maxProposals < 0 || maxProposals > 256) {
                throw new IllegalArgumentException("invalid projection limits");
            }
        }
        public static Limits standard() { return new Limits(64, 32, 2, 512, 2_000_000, 32); }
    }

    public enum Status { NOT_RUN, DISABLED, INSUFFICIENT_DATA, DEGENERATE, PROPOSED, WORK_LIMIT, CANCELLED }

    /** Last completed preprocessing call; contains no observations or external scores. */
    public record Diagnostics(Status status, int sampledRows, int localFits, long distancePairs,
                              int screened, long nodeEvaluations, int proposals) {
        public Diagnostics {
            Objects.requireNonNull(status, "status");
            if (sampledRows < 0 || localFits < 0 || distancePairs < 0 || screened < 0
                    || nodeEvaluations < 0 || proposals < 0) throw new IllegalArgumentException("negative projection counter");
        }
    }

    private static final ScientificFormula.Op[] LINKS = {ScientificFormula.Op.SIN, ScientificFormula.Op.COS,
        ScientificFormula.Op.TANH, ScientificFormula.Op.EXP, ScientificFormula.Op.LOG, ScientificFormula.Op.SQRT};
    private static final double[] RATES = {1, .5, 2, 4};
    private final Limits limits;
    private volatile Diagnostics diagnostics = new Diagnostics(Status.NOT_RUN, 0, 0, 0, 0, 0, 0);

    public ProjectedResponseCandidates() { this(Limits.standard()); }
    public ProjectedResponseCandidates(Limits limits) { this.limits = Objects.requireNonNull(limits, "limits"); }
    @Override public String id() { return "projected_response"; }
    public Diagnostics diagnostics() { return diagnostics; }

    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
        Objects.requireNonNull(context, "context");
        var run = new Run(context, limits);
        var result = run.propose();
        diagnostics = run.diagnostics(result.size());
        return result;
    }

    private record Candidate(ScientificFormula formula, double error, String link) {}
    private static final Comparator<Candidate> ORDER = Comparator.comparingDouble(Candidate::error)
            .thenComparingInt(candidate -> candidate.formula.boundedOperationCount())
            .thenComparing(candidate -> candidate.formula.expression());

    private static final class Run {
        private final EquationCandidateContext context;
        private final Limits limits;
        private final long nodeLimit;
        private final List<Candidate> candidates = new ArrayList<>();
        private final HashSet<String> seen = new HashSet<>();
        private double[][] x;
        private double[] y;
        private int localFits;
        private long distancePairs;
        private int screened;
        private long evaluations;
        private Status status = Status.DEGENERATE;

        private Run(EquationCandidateContext context, Limits limits) {
            this.context = context;
            this.limits = limits;
            nodeLimit = Math.min(limits.maxNodeEvaluations(), context.budget().maxEvaluations());
        }

        private List<ScientificFormula> propose() {
            if (context.budget().maxCandidates() == 0 || nodeLimit == 0 || limits.maxScreened() == 0
                    || limits.maxProposals() == 0) { status = Status.DISABLED; return List.of(); }
            if (cancelled()) return List.of();
            if (context.observationCount() < Math.max(12, 2 * context.featureCount() + 4)
                    || limits.maxNeighbors() < context.featureCount() + 2) {
                status = Status.INSUFFICIENT_DATA;
                return List.of();
            }
            sample();
            var projection = ProjectionDirections.estimate(x, y, limits.maxNeighbors(), limits.maxDirections());
            localFits = projection.localFits();
            distancePairs = projection.distancePairs();
            if (cancelled()) return List.of();
            generate(projection.directions());
            return shortlist();
        }

        private void generate(List<double[]> directions) {
            for (double[] direction : directions) {
                for (double rate : RATES) {
                    screenArgument(argument(direction, rate));
                    if (stopped()) break;
                }
                if (stopped()) break;
            }
        }

        private void screenArgument(ScientificFormula argument) {
            var observed = values(argument);
            if (observed == null) return;
            for (var inner : LINKS) {
                if (stopped()) break;
                var first = link(argument, observed, inner);
                if (first == null) continue;
                screen(first, inner.name());
                screenComposition(first, inner);
            }
        }

        private void screenComposition(ScientificFormula first, ScientificFormula.Op inner) {
            var observed = values(first);
            if (observed == null) return;
            for (var outer : LINKS) {
                if (stopped()) break;
                screen(link(first, observed, outer), outer.name() + ":" + inner.name());
            }
        }

        private void sample() {
            var rows = context.measurements();
            var targets = context.targets();
            int count = Math.min(rows.length, limits.maxRows());
            x = new double[count][];
            y = new double[count];
            double magnitude = 0;
            for (int i = 0; i < count; i++) {
                int source = i * (rows.length - 1) / (count - 1);
                x[i] = rows[source];
                y[i] = targets[source];
                magnitude = Math.max(magnitude, Math.abs(y[i]));
            }
            if (magnitude > 0) for (int i = 0; i < count; i++) y[i] /= magnitude;
        }

        private static ScientificFormula argument(double[] direction, double rate) {
            ScientificFormula result = ScientificFormula.literal(0);
            for (int j = 0; j < direction.length; j++) {
                double weight = rate * direction[j];
                if (!Double.isFinite(weight)) return null;
                result = result.add(ScientificFormula.literal(weight).multiply(ScientificFormula.input(j)));
            }
            return result;
        }

        /** Free offsets give finite fitting starts; this is not an interval-domain proof. */
        private static ScientificFormula link(ScientificFormula argument, double[] values, ScientificFormula.Op op) {
            double low = Double.POSITIVE_INFINITY;
            double high = Double.NEGATIVE_INFINITY;
            for (double value : values) { low = Math.min(low, value); high = Math.max(high, value); }
            double span = high - low;
            if (!Double.isFinite(span) || !(span > 0)) return null;
            if (op == ScientificFormula.Op.LOG || op == ScientificFormula.Op.SQRT) {
                double shift = Math.max(1, .25 * span) - low;
                if (!Double.isFinite(shift)) return null;
                return argument.add(ScientificFormula.literal(shift)).unary(op);
            }
            if (op == ScientificFormula.Op.EXP && (high > 8 || low < -8)) {
                double center = .5 * high + .5 * low;
                argument = argument.subtract(ScientificFormula.literal(center))
                        .multiply(ScientificFormula.literal(4 / span));
            }
            return argument.unary(op);
        }

        private double[] values(ScientificFormula formula) {
            if (formula == null || !FormulaTreeOps.withinBounds(formula, context.featureCount(), context.budget())) return null;
            int nodes = FormulaTreeOps.nodes(formula.tree());
            var result = new double[x.length];
            for (int i = 0; i < x.length; i++) {
                if (cancelled()) return null;
                if (nodes > nodeLimit - evaluations) { status = Status.WORK_LIMIT; return null; }
                evaluations += nodes;
                result[i] = formula.applyAsDouble(x[i]);
                if (!Double.isFinite(result[i])) return null;
            }
            return result;
        }

        private void screen(ScientificFormula formula, String link) {
            if (formula == null || stopped() || !seen.add(formula.expression())) return;
            if (!ScientificFormulaFit.assessStructure(formula, context.featureCount(),
                    context.observationCount(), context.budget()).eligible()) return;
            screened++;
            var column = values(formula);
            if (column == null) return;
            var fitted = ResidualSpectrumSearch.profile(new double[][]{column}, y, new double[0]);
            if (!Double.isFinite(fitted.sse())) return;
            candidates.add(new Candidate(formula, fitted.sse(), link));
        }

        private List<ScientificFormula> shortlist() {
            candidates.sort(ORDER);
            int count = Math.min(limits.maxProposals(), context.budget().maxCandidates());
            var result = new ArrayList<Candidate>();
            var links = new HashSet<String>();
            // Half the slots preserve accuracy; the rest retain different link structures.
            for (int i = 0; i < Math.min(candidates.size(), Math.max(1, count / 2)); i++) {
                result.add(candidates.get(i));
                links.add(candidates.get(i).link);
            }
            for (var candidate : candidates) {
                if (result.size() >= count) break;
                if (links.add(candidate.link)) result.add(candidate);
            }
            for (var candidate : candidates) {
                if (result.size() >= count) break;
                if (!result.contains(candidate)) result.add(candidate);
            }
            result.sort(ORDER);
            if (!result.isEmpty() && status != Status.CANCELLED && status != Status.WORK_LIMIT) status = Status.PROPOSED;
            return result.stream().map(Candidate::formula).toList();
        }

        private boolean cancelled() {
            if (!Thread.currentThread().isInterrupted()) return false;
            status = Status.CANCELLED;
            return true;
        }

        private boolean stopped() {
            if (cancelled()) return true;
            if (screened >= limits.maxScreened() || evaluations >= nodeLimit) status = Status.WORK_LIMIT;
            return status == Status.WORK_LIMIT;
        }

        private Diagnostics diagnostics(int proposals) {
            return new Diagnostics(status, x == null ? 0 : x.length, localFits, distancePairs,
                    screened, evaluations, proposals);
        }
    }
}
