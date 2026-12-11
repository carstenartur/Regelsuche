package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Optional, fitting-only proposals for continuous additive piecewise-linear responses.
 * Quantile knots and a bounded forward path supplement the existing affine dictionary.
 * This is not a lazy piecewise evaluator and cannot represent arbitrary regime changes.
 * Prefix eligibility uses the common fitter, including its free-literal parameter semantics.
 * Unsafe raw-coordinate conversions retain an explicit portable normalization instead.
 * Every proposal still needs the common parameter fit and independent validation.
 */
public final class AdditiveKnotCandidates implements EquationCandidateProvider {
    /** Preprocessing units reserve rows times a conservative polynomial in QR width, not FLOPs. */
    public record Limits(int knotsPerColumn, int maxTerms, int maxProposals, long maxPreprocessingWork) {
        public Limits {
            if (knotsPerColumn < 1 || knotsPerColumn > 64 || maxTerms < 1 || maxTerms > 8
                    || maxProposals < 1 || maxProposals > 64 || maxPreprocessingWork < 0
                    || maxPreprocessingWork > 1_000_000_000L) {
                throw new IllegalArgumentException("invalid additive-knot limits");
            }
        }
        public static Limits standard() { return new Limits(12, 4, 16, 2_000_000); }
    }

    public enum Termination { COMPLETED, DISABLED, INSUFFICIENT_DATA, WORK_LIMIT, CANCELLED }

    /** One immutable invocation; provider instances carry no mutable diagnostic state. */
    public record Result(List<ScientificFormula> proposals, long preprocessingWork, int qrFits,
                         Termination termination) {
        public Result { proposals = List.copyOf(proposals); Objects.requireNonNull(termination, "termination"); }
    }

    private final Limits limits;

    public AdditiveKnotCandidates() { this(Limits.standard()); }
    public AdditiveKnotCandidates(Limits limits) { this.limits = Objects.requireNonNull(limits, "limits"); }
    @Override public String id() { return "additive_knots"; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return analyze(context).proposals(); }

    public Result analyze(EquationCandidateContext context) {
        Objects.requireNonNull(context, "context");
        if (context.budget().maxCandidates() == 0 || context.budget().maxEvaluations() == 0) {
            return new Result(List.of(), 0, 0, Termination.DISABLED);
        }
        if (context.observationCount() < Math.max(16, 2 * context.featureCount() + 4)) {
            return new Result(List.of(), 0, 0, Termination.INSUFFICIENT_DATA);
        }
        return new Run(context, limits).search();
    }

    private record Basis(int axis, double origin, double scale, boolean absolute, double[] values) {}
    private record Choice(Basis basis, ResidualSpectrumSearch.Fit fit, ScientificFormula formula,
                          boolean normalized) {}

    private static final class Run {
        private final EquationCandidateContext context;
        private final Limits limits;
        private final double[][] x;
        private final double[] response;
        private final double unit;
        private final List<Basis> basis = new ArrayList<>();
        private final List<Basis> knots = new ArrayList<>();
        private final List<ScientificFormula> proposals = new ArrayList<>();
        private long work;
        private int fits;
        private boolean normalized;
        private Termination termination = Termination.COMPLETED;

        Run(EquationCandidateContext context, Limits limits) {
            this.context = context;
            this.limits = limits;
            x = context.measurements();
            response = context.targets();
            double maximum = Arrays.stream(response).map(Math::abs).max().orElse(1);
            unit = maximum == 0 ? 1 : maximum;
            for (int i = 0; i < response.length; i++) response[i] /= unit;
        }

        Result search() {
            if (!reserve((long) x.length * context.featureCount() * (16 + 4L * limits.knotsPerColumn()))) return result();
            dictionary();
            if (!hasEligibleExtension()) return result();
            var current = fit(basis);
            if (current == null || !Double.isFinite(current.sse())) return result();
            for (int step = 0; step < limits.maxTerms() && !stopped(); step++) {
                var choice = choose(current.sse());
                if (choice == null) break;
                basis.add(choice.basis());
                current = choice.fit();
                normalized = choice.normalized();
                proposals.add(choice.formula());
                if (proposals.size() >= Math.min(limits.maxProposals(), context.budget().maxCandidates())) break;
            }
            return result();
        }

        private void dictionary() {
            for (int axis = 0; axis < context.featureCount(); axis++) {
                var sorted = new double[x.length];
                for (int i = 0; i < sorted.length; i++) sorted[i] = x[i][axis];
                Arrays.sort(sorted);
                double low = sorted[0], high = sorted[sorted.length - 1];
                double scale = .5 * high - .5 * low;
                if (!(scale > 0) || !Double.isFinite(scale)) continue;
                basis.add(column(axis, .5 * low + .5 * high, scale, false));
                double previous = Double.NaN;
                for (int k = 1; k <= limits.knotsPerColumn(); k++) {
                    double knot = sorted[k * (sorted.length - 1) / (limits.knotsPerColumn() + 1)];
                    if (knot == previous || knot <= low || knot >= high) continue;
                    knots.add(column(axis, knot, scale, true));
                    previous = knot;
                }
            }
        }

        private Basis column(int axis, double origin, double scale, boolean absolute) {
            var values = new double[x.length];
            for (int i = 0; i < values.length; i++) {
                double value = x[i][axis] / scale - origin / scale;
                values[i] = absolute ? Math.abs(value) : value;
            }
            return new Basis(axis, origin, scale, absolute, values);
        }

        private Choice choose(double previousError) {
            Choice best = null;
            double error = previousError;
            for (var knot : knots) {
                if (basis.contains(knot) || stopped()) continue;
                var trial = new ArrayList<>(basis);
                trial.add(knot);
                if (!eligible(structure(trial))) continue;
                var fitted = fit(trial);
                if (fitted != null && fitted.sse() < error * (1 - 1e-10)) {
                    var formula = normalized ? null : materialize(trial, fitted, false);
                    boolean needsNormalization = formula == null;
                    if (needsNormalization) formula = materialize(trial, fitted, true);
                    if (formula != null && eligible(formula)) {
                        best = new Choice(knot, fitted, formula, needsNormalization);
                        error = fitted.sse();
                    }
                }
            }
            return best;
        }

        private boolean hasEligibleExtension() {
            for (var knot : knots) {
                if (stopped()) return false;
                var trial = new ArrayList<>(basis);
                trial.add(knot);
                if (eligible(structure(trial))) return true;
            }
            return false;
        }

        /** Nonzero coefficient placeholders retain every column in the proposed path. */
        private ScientificFormula structure(List<Basis> terms) {
            var formula = ScientificFormula.literal(0);
            for (var term : terms) {
                formula = formula.add(ScientificFormula.literal(1).multiply(coordinate(term, normalized)));
            }
            return formula;
        }

        private boolean eligible(ScientificFormula formula) {
            return ScientificFormulaFit.assessStructure(formula, context.featureCount(), x.length,
                    context.budget()).eligible();
        }

        private ResidualSpectrumSearch.Fit fit(List<Basis> terms) {
            int width = terms.size() + 1;
            if (!reserve((long) x.length * (8L * width * width + 16L * width + 8))) return null;
            fits++;
            var columns = terms.stream().map(Basis::values).toArray(double[][]::new);
            return ResidualSpectrumSearch.profile(columns, response, new double[0]);
        }

        private ScientificFormula materialize(List<Basis> selected, ResidualSpectrumSearch.Fit fitted,
                                               boolean useNormalized) {
            double intercept = fitted.intercept() * unit;
            var terms = new ArrayList<ScientificFormula>();
            for (int j = 0; j < selected.size(); j++) {
                var term = selected.get(j);
                double slope = fitted.slopes()[j] * unit;
                if (useNormalized) slope *= normalizedScale(term) / term.scale();
                else slope /= term.scale();
                if (!Double.isFinite(slope)) return null;
                if (slope == 0) continue;
                if (!term.absolute()) {
                    double origin = useNormalized ? term.origin() / normalizedScale(term) : term.origin();
                    intercept -= slope * origin;
                }
                terms.add(ScientificFormula.literal(slope).multiply(coordinate(term, useNormalized)));
            }
            if (!Double.isFinite(intercept)) return null;
            var formula = ScientificFormula.literal(intercept);
            for (var term : terms) formula = formula.add(term);
            for (var row : x) if (!Double.isFinite(formula.applyAsDouble(row))) return null;
            return formula;
        }

        /**
         * Division precedes translation so neither a tiny reciprocal nor a wide x-k must exist.
         * A binary power keeps the free scale parameter near two; an extreme literal divisor
         * makes the common fitter's finite-difference starts ill-conditioned. The integer
         * exponent remains structural under that fitter's ordinary portable-formula rules.
         */
        private static ScientificFormula coordinate(Basis term, boolean useNormalized) {
            var input = ScientificFormula.input(term.axis());
            if (useNormalized) input = input.divide(ScientificFormula.literal(2)
                    .pow(ScientificFormula.literal(Math.getExponent(term.scale()))));
            if (term.absolute()) {
                double origin = useNormalized ? term.origin() / normalizedScale(term) : term.origin();
                input = input.subtract(ScientificFormula.literal(origin)).abs();
            }
            return input;
        }

        private static double normalizedScale(Basis term) {
            return Math.scalb(1.0, Math.getExponent(term.scale()));
        }

        private boolean reserve(long amount) {
            if (stopped()) return false;
            if (amount > limits.maxPreprocessingWork() - work) {
                termination = Termination.WORK_LIMIT;
                return false;
            }
            work += amount;
            return true;
        }

        private boolean stopped() {
            if (Thread.currentThread().isInterrupted()) termination = Termination.CANCELLED;
            return termination != Termination.COMPLETED;
        }

        private Result result() {
            stopped();
            return new Result(proposals, work, fits, termination);
        }
    }
}
