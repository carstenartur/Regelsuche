package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Optional polynomial-phase/envelope proposals for one scalar graph. Fits use only the
 * provider context. Local frequencies and crossing phases are initial guesses; every
 * modulation is jointly fitted on original responses by variable projection, then
 * submitted to the ordinary portable-formula fitter and independent holdouts.
 *
 * <p>These are empirical candidates, not unique physical decompositions or identities.
 * Phases have degree at most four, envelopes degree at most two and at most two modes.
 * The common fitter may independently refine repeated literal occurrences. Provider
 * work is separately bounded/reported, not included in common AST evaluation counters.
 * An instance retains the last invocation's report and is for sequential use.
 */
public final class PolynomialModulationCandidates implements EquationCandidateProvider {
    public enum Termination { COMPLETED, DISABLED, ROW_LIMIT, INVALID_GRAPH, WORK_LIMIT, CANCELLED }
    /** Per invocation, except windows/grid are per seed pass and iterations per refinement.
     * At most two seed passes occur, for the original residual and a proposed second mode. */
    public record Limits(int maxRows, int maxPhaseDegree, int maxEnvelopeDegree, int maxModes,
                         int maxWindows, int maxFrequencyGrid, int maxRefinements, int maxIterations,
                         int maxProposals, long maxWorkUnits) {
        public Limits {
            if (maxRows < 48 || maxRows > 1024 || maxPhaseDegree < 1 || maxPhaseDegree > 4
                    || maxEnvelopeDegree < 0 || maxEnvelopeDegree > 2 || maxModes < 1 || maxModes > 2
                    || maxWindows < 4 || maxWindows > 17 || maxFrequencyGrid < 16 || maxFrequencyGrid > 512
                    || maxRefinements < 0 || maxRefinements > 128 || maxIterations < 0 || maxIterations > 64
                    || maxProposals < 0 || maxProposals > 32 || maxWorkUnits < 0 || maxWorkUnits > 10_000_000_000L) {
                throw new IllegalArgumentException("invalid polynomial modulation limits");
            }
        }
        public static Limits standard() { return new Limits(512, 4, 2, 2, 9, 128, 24, 24, 8, 300_000_000); }
    }

    public record Diagnostics(int observationCount, int windows, int refinements, int iterations,
                              int linearSystems, int proposalsRejected, long workUnits, Termination termination) {
        public Diagnostics {
            Objects.requireNonNull(termination, "termination");
            if (observationCount < 0 || windows < 0 || refinements < 0 || iterations < 0 || linearSystems < 0
                    || proposalsRejected < 0 || workUnits < 0) throw new IllegalArgumentException("negative diagnostics");
        }
    }

    public record Candidate(ScientificFormula formula, double fittingNmse, int modes, int phaseDegree, int envelopeDegree) {
        public Candidate {
            Objects.requireNonNull(formula, "formula");
            if (!Double.isFinite(fittingNmse) || fittingNmse < 0 || modes < 1 || modes > 2 || phaseDegree < 1
                    || phaseDegree > 4 || envelopeDegree < 0 || envelopeDegree > 2) throw new IllegalArgumentException("invalid candidate");
        }
    }

    public record Result(List<Candidate> candidates, Diagnostics diagnostics) {
        public Result { candidates = List.copyOf(candidates); Objects.requireNonNull(diagnostics, "diagnostics"); }
        public List<ScientificFormula> proposals() { return candidates.stream().map(Candidate::formula).toList(); }
    }

    private final Limits limits;
    private Result lastResult;
    public PolynomialModulationCandidates() { this(Limits.standard()); }
    public PolynomialModulationCandidates(Limits limits) { this.limits = Objects.requireNonNull(limits, "limits"); }
    public Limits limits() { return limits; }
    public Optional<Result> lastResult() { return Optional.ofNullable(lastResult); }
    @Override public String id() { return "polynomial_modulation"; }
    @Override public boolean requiresSingleSeries() { return true; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return search(context).proposals(); }

    public Result search(EquationCandidateContext context) {
        lastResult = new Run(Objects.requireNonNull(context, "context")).search();
        return lastResult;
    }

    private final class Run {
        private final EquationCandidateContext context;
        private final ModulationWork work = new ModulationWork(limits.maxWorkUnits());
        private final List<Candidate> candidates = new ArrayList<>();
        private final List<PolynomialModulationFit.State> states = new ArrayList<>();
        private final HashSet<String> seen = new HashSet<>();
        private double[] z, y;
        private double[][] x;
        private double origin, scale, responseScale, variation, maxOmega;
        private int proposalLimit;

        Run(EquationCandidateContext context) { this.context = context; }

        Result search() {
            try {
                work.reserve(0);
                proposalLimit = Math.min(limits.maxProposals(), context.budget().maxCandidates());
                if (proposalLimit == 0 || context.budget().maxEvaluations() == 0
                        || limits.maxRefinements() == 0 || limits.maxWorkUnits() == 0) work.halt(ModulationWork.Stop.DISABLED);
                prepare();
                var trend = PolynomialModulationFit.profile(z, y, new double[0][], 0, work);
                if (trend.fit().sse() > 1e-24 * variation) {
                    var seeds = seeds(trend.fit().residual());
                    fitSingle(seeds);
                    fitPair();
                }
            } catch (ModulationWork.Stopped ignored) {
                // Completed, replayed proposals survive cooperative limits/cancellation.
            }
            return new Result(candidates, new Diagnostics(context.observationCount(), work.windows,
                    work.refinements, work.iterations, work.systems, work.proposalsRejected, work.used(), Termination.valueOf(work.stop().name())));
        }

        private void prepare() {
            int n = context.observationCount();
            if (context.featureCount() != 1 || n < 48) work.halt(ModulationWork.Stop.INVALID_GRAPH);
            if (n > limits.maxRows()) work.halt(ModulationWork.Stop.ROW_LIMIT);
            work.reserve(16L * n);
            var inputs = context.measurements();
            var responses = context.targets();
            Integer[] order = new Integer[n];
            for (int i = 0; i < n; i++) order[i] = i;
            Arrays.sort(order, (a, b) -> { work.reserve(1); return Double.compare(inputs[a][0], inputs[b][0]); });
            x = new double[n][1]; y = new double[n]; z = new double[n];
            for (int i = 0; i < n; i++) {
                x[i][0] = inputs[order[i]][0]; y[i] = responses[order[i]];
                if (i > 0 && !(x[i][0] > x[i - 1][0])) work.halt(ModulationWork.Stop.INVALID_GRAPH);
            }
            origin = 0.5 * x[0][0] + 0.5 * x[n - 1][0];
            scale = Math.max(origin - x[0][0], x[n - 1][0] - origin);
            if (!(scale > 0) || !Double.isFinite(scale)) work.halt(ModulationWork.Stop.INVALID_GRAPH);
            responseScale = Arrays.stream(y).map(Math::abs).max().orElse(0);
            if (responseScale == 0) responseScale = 1;
            for (int i = 0; i < n; i++) { z[i] = (x[i][0] - origin) / scale; y[i] /= responseScale; }
            double mean = Arrays.stream(y).average().orElseThrow();
            variation = Arrays.stream(y).map(v -> (v - mean) * (v - mean)).sum();
            maxOmega = Math.PI * Math.min(32, n / 6.0);
        }

        private List<double[]> seeds(double[] residual) {
            return LocalFrequencyRidges.seeds(z, residual, limits.maxPhaseDegree(), limits.maxWindows(),
                    limits.maxFrequencyGrid(), maxOmega, work);
        }

        private void fitSingle(List<double[]> seeds) {
            int singleLimit = limits.maxModes() == 2 ? Math.max(1, limits.maxRefinements() * 2 / 3) : limits.maxRefinements();
            int initialCount = Math.min(seeds.size(), Math.max(1, singleLimit / 2));
            for (int i = 0; i < initialCount; i++) fit(new double[][]{seeds.get(i)}, 0);
            work.reserve(states.size() * (long) states.size());
            var anchors = states.stream().sorted(Comparator.comparingDouble(s -> s.fit().sse())).limit(2).toList();
            for (int envelope = 1; envelope <= limits.maxEnvelopeDegree(); envelope++) {
                for (var anchor : anchors) {
                    if (work.refinements >= singleLimit) return;
                    fit(anchor.phases(), envelope);
                }
            }
            for (int i = initialCount; i < seeds.size() && work.refinements < singleLimit; i++) {
                fit(new double[][]{seeds.get(i)}, 0);
            }
        }

        private void fitPair() {
            if (limits.maxModes() < 2 || states.isEmpty() || work.refinements >= limits.maxRefinements()) return;
            work.reserve(states.size() * (long) states.size());
            states.sort(Comparator.comparingDouble(s -> s.fit().sse()));
            var anchor = states.getFirst();
            if (anchor.fit().sse() <= 1e-24 * variation) return;
            var seeds = seeds(anchor.fit().residual());
            for (int envelope = 0; envelope <= limits.maxEnvelopeDegree(); envelope++) {
                for (double[] phase : seeds) {
                    if (work.refinements >= limits.maxRefinements()) return;
                    fit(new double[][]{anchor.phases()[0], phase}, envelope);
                }
            }
        }

        private void fit(double[][] phases, int envelope) {
            var state = PolynomialModulationFit.refine(z, y, phases, envelope,
                    limits.maxIterations(), maxOmega, work);
            if (!Double.isFinite(state.fit().sse())) return;
            states.add(state);
            ScientificFormula formula;
            try { formula = ModulationFormula.materialize(state, origin, scale, responseScale, work); }
            catch (IllegalArgumentException ex) { work.proposalsRejected++; return; }
            int nodes = FormulaTreeOps.nodes(formula.tree());
            // Symbolic preparation includes bounded term deduplication/tree comparisons.
            work.reserve(8L * nodes * nodes + 16L * nodes);
            if (!ScientificFormulaFit.assessStructure(formula, 1, x.length, context.budget()).eligible()) {
                work.proposalsRejected++;
                return;
            }
            work.reserve((long) x.length * (nodes + 8));
            double sse = 0;
            for (int i = 0; i < x.length; i++) {
                double delta = y[i] - formula.applyAsDouble(x[i]) / responseScale;
                if (!Double.isFinite(delta)) { work.proposalsRejected++; return; }
                sse += delta * delta;
            }
            double score = variation > 0 ? sse / variation : sse == 0 ? 0 : Double.POSITIVE_INFINITY;
            if (!Double.isFinite(score) || !seen.add(formula.expression())) return;
            int degree = Arrays.stream(phases).mapToInt(p -> p.length).max().orElseThrow();
            // Reserve before mutating retention: exhaustion or cancellation must leave
            // a fully ranked list that still obeys both proposal ceilings.
            work.reserve(128L * (candidates.size() + 1));
            candidates.add(new Candidate(formula, score, phases.length, degree, envelope));
            candidates.sort(Comparator.comparingDouble(Candidate::fittingNmse)
                    .thenComparingInt(c -> c.formula().boundedOperationCount()).thenComparing(c -> c.formula().expression()));
            if (candidates.size() > proposalLimit) candidates.removeLast();
        }
    }
}
