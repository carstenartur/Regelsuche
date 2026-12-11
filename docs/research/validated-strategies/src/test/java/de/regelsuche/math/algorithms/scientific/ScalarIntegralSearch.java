package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Experimental fitting-only discovery of scalar graph laws y'=g(x) or y''=g(x).
 * A bounded grammar supplies fixed source shapes; supported symbolic primitives are
 * combined by linear QR and restore their constant or affine nullspace. Weak
 * screening uses integral moments, never pointwise derivatives of measured y.
 * Returned portable graphs enter the ordinary original-observation fitter and
 * holdouts. Its unconstrained refinement need not retain the initial law identity.
 * This class does not solve general state-dependent ODEs or multiple trajectories.
 * One provider instance belongs to one sequential discovery invocation stream.
 */
public final class ScalarIntegralSearch implements EquationCandidateProvider {
    public enum Mode { DIRECT, WEAK, LOGARITHMIC_INTEGRAL }
    public enum Termination { COMPLETED, DISABLED, ROW_LIMIT, STRUCTURE_LIMIT, PREPROCESSING_LIMIT,
        PRIMITIVE_LIMIT, EVALUATION_LIMIT, LINEAR_ALGEBRA_LIMIT, CANCELLED, INVALID_GRAPH,
        UNSUPPORTED_MODE, NONFINITE_LOG_DOMAIN }

    /**
     * Separate finite inner limits; the outer provider allowance does not include
     * these costs. Evaluations are visited expression nodes. Preprocessing charges
     * row/element visits, sorting comparisons and bounded helper-loop reservations. Linear algebra reserves
     * rows*(8*columns^2+8*columns+8) work units per QR, an explicit upper allowance
     * rather than a measured floating-point operation count. Window samples are an
     * upper bound; short graphs use shorter windows to retain several balances.
     * Limits are per call. Construction of the caller's context is outside this ledger.
     */
    public record Limits(int maxRows, int maxStructures, int maxProposals, int maxWindows,
                         int windowSamples, long maxPreprocessingWork, int maxPrimitiveWork,
                         long maxEvaluations, long maxLinearAlgebraWork) {
        public Limits {
            if (maxRows < 3 || maxRows > 1024 || maxStructures < 0 || maxStructures > 1024
                    || maxProposals < 0 || maxProposals > 128 || maxWindows < 1 || maxWindows > 1024
                    || windowSamples < 3 || windowSamples > 1024 || maxPreprocessingWork < 0
                    || maxPreprocessingWork > 100_000_000L || maxPrimitiveWork < 0 || maxPrimitiveWork > 10_000_000
                    || maxEvaluations < 0 || maxEvaluations > 1_000_000_000L
                    || maxLinearAlgebraWork < 0 || maxLinearAlgebraWork > 1_000_000_000L) {
                throw new IllegalArgumentException("invalid scalar integral limits");
            }
        }
        public static Limits standard() {
            return new Limits(512, 64, 8, 24, 21, 300_000, 20_000, 2_000_000, 2_000_000);
        }
    }

    /**
     * The integrand and graph correspond, with binary64 coefficient rounding,
     * before downstream unconstrained refitting.
     * Direct/log screening uses target variance; weak screening uses moment energy
     * because a nonzero constant derivative has zero between-window variance.
     * fittingNmse always measures predictions on the original fitting observations.
     * Exactly equal observation values use mean squared residual divided by the
     * squared constant magnitude (unit scale for zero), so normal QR rounding does
     * not turn a constant graph into an infinite score. No near-constant threshold
     * is applied to varying observations.
     */
    public record Candidate(ScientificFormula integrand, ScientificFormula formula,
                            double screeningNmse, double fittingNmse) {
        public Candidate {
            Objects.requireNonNull(integrand, "integrand");
            Objects.requireNonNull(formula, "formula");
            if (!Double.isFinite(screeningNmse) || screeningNmse < 0
                    || !Double.isFinite(fittingNmse) || fittingNmse < 0) {
                throw new IllegalArgumentException("finite nonnegative candidate errors required");
            }
        }
    }

    public record Diagnostics(Mode mode, int order, int observationCount, int structuresAttempted,
                              int primitiveCalls, int unsupportedPrimitives, int domainRejections,
                              int fitFailures, int linearSystems, int weakRows, long preprocessingWork,
                              long primitiveNodeVisits, long evaluations, long linearAlgebraWork,
                              Termination termination) {
        public Diagnostics {
            Objects.requireNonNull(mode, "mode");
            Objects.requireNonNull(termination, "termination");
            if ((order != 1 && order != 2) || observationCount < 0 || structuresAttempted < 0
                    || primitiveCalls < 0 || unsupportedPrimitives < 0 || domainRejections < 0
                    || fitFailures < 0 || linearSystems < 0 || weakRows < 0 || preprocessingWork < 0
                    || primitiveNodeVisits < 0 || evaluations < 0 || linearAlgebraWork < 0) {
                throw new IllegalArgumentException("invalid scalar integral diagnostics");
            }
        }
    }

    public record Result(List<Candidate> candidates, Diagnostics diagnostics) {
        public Result {
            candidates = List.copyOf(candidates);
            Objects.requireNonNull(diagnostics, "diagnostics");
        }
        public List<ScientificFormula> proposals() { return candidates.stream().map(Candidate::formula).toList(); }
    }

    private final Mode mode;
    private final int order;
    private final Limits limits;
    private Result lastResult;

    public ScalarIntegralSearch(Mode mode, int order) { this(mode, order, Limits.standard()); }

    public ScalarIntegralSearch(Mode mode, int order, Limits limits) {
        this.mode = Objects.requireNonNull(mode, "mode");
        if (order != 1 && order != 2) throw new IllegalArgumentException("derivative order one or two required");
        this.order = order;
        this.limits = Objects.requireNonNull(limits, "limits");
    }

    public Mode mode() { return mode; }
    public int order() { return order; }
    public Limits limits() { return limits; }
    public Optional<Result> lastResult() { return Optional.ofNullable(lastResult); }

    @Override public String id() {
        return "scalar_integral_" + mode.name().toLowerCase(java.util.Locale.ROOT) + "_" + order;
    }

    @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return search(context).proposals(); }
    @Override public boolean requiresSingleSeries() { return true; }

    public Result search(EquationCandidateContext context) {
        lastResult = new Run(Objects.requireNonNull(context, "context")).run();
        return lastResult;
    }

    private record Basis(ScientificFormula source, ScientificFormula primitive, double[] values, double[] weakValues) {}
    private record Window(int from, int to) {}
    private record Fit(double[] coefficients, double score) {}

    private final class Run {
        private final EquationCandidateContext context;
        private final EquationCandidateBudget budget;
        private final long evaluationLimit;
        private final int structureLimit;
        private final int proposalLimit;
        private final List<Candidate> candidates = new ArrayList<>();
        private final Map<Expr, Optional<Basis>> bases = new HashMap<>();
        private final List<Window> windows = new ArrayList<>();
        private double[][] x;
        private double[] y;
        private double[] target;
        private double[] weakTarget;
        private double sign = 1;
        private int structures, primitiveCalls, unsupported, domains, failures, systems, weakRows;
        private long preprocessing, primitiveVisits, evaluations, linearWork;
        private Termination termination = Termination.COMPLETED;

        private Run(EquationCandidateContext context) {
            this.context = context;
            budget = context.budget();
            evaluationLimit = Math.min(limits.maxEvaluations(), budget.maxEvaluations());
            structureLimit = Math.min(limits.maxStructures(), budget.maxCandidates());
            proposalLimit = Math.min(limits.maxProposals(), budget.maxCandidates());
        }

        private Result run() {
            try {
                checkCancelled();
                if (structureLimit == 0 || proposalLimit == 0 || evaluationLimit == 0
                        || limits.maxPreprocessingWork() == 0 || limits.maxPrimitiveWork() == 0
                        || limits.maxLinearAlgebraWork() == 0) stop(Termination.DISABLED);
                if (mode == Mode.LOGARITHMIC_INTEGRAL && order != 1) stop(Termination.UNSUPPORTED_MODE);
                prepare();
                if (mode == Mode.WEAK) prepareWindows();
                var grammar = grammar();
                for (var source : grammar) consider(List.of(source));
                // Linear closure of a bounded grammar prefix supplies mixed laws.
                int pairTerms = Math.min(12, grammar.size());
                for (int right = 1; right < pairTerms; right++) {
                    for (int left = 0; left < right; left++) consider(List.of(grammar.get(left), grammar.get(right)));
                }
            } catch (Stopped ignored) {
                // Completed candidates remain available and all reserved work is reported.
            } catch (ArithmeticException ex) {
                domains++;
                termination = Termination.INVALID_GRAPH;
            }
            var diagnostics = new Diagnostics(mode, order, context.observationCount(), structures,
                    primitiveCalls, unsupported, domains, failures, systems, weakRows, preprocessing,
                    primitiveVisits, evaluations, linearWork, termination);
            return new Result(candidates, diagnostics);
        }

        private void prepare() {
            if (context.featureCount() != 1 || context.observationCount() < Math.max(6, order + 3)) {
                stop(Termination.INVALID_GRAPH);
            }
            int n = context.observationCount();
            if (n > limits.maxRows()) stop(Termination.ROW_LIMIT);
            prep(2L * n);
            var measurements = context.measurements();
            var observations = context.targets();
            var indexes = new Integer[n];
            for (int i = 0; i < n; i++) indexes[i] = i;
            Arrays.sort(indexes, (a, b) -> { prep(1); return Double.compare(measurements[a][0], measurements[b][0]); });
            x = new double[n][1];
            y = new double[n];
            target = new double[n];
            sign = Math.signum(observations[0]);
            for (int i = 0; i < n; i++) {
                prep(1);
                x[i][0] = measurements[indexes[i]][0];
                y[i] = observations[indexes[i]];
                if (i > 0 && !(x[i][0] > x[i - 1][0])) stop(Termination.INVALID_GRAPH);
                if (mode == Mode.LOGARITHMIC_INTEGRAL) {
                    if (y[i] == 0 || Math.signum(y[i]) != sign) stop(Termination.NONFINITE_LOG_DOMAIN);
                    target[i] = Math.log(Math.abs(y[i]));
                } else target[i] = y[i];
            }
            double span = x[n - 1][0] - x[0][0];
            if (!(span > 0) || !Double.isFinite(span)) stop(Termination.INVALID_GRAPH);
        }

        private List<ScientificFormula> grammar() {
            var result = new ArrayList<ScientificFormula>();
            var seen = new HashSet<Expr>();
            for (var seed : context.seeds()) {
                if (result.size() == Math.min(8, structureLimit)) break;
                append(result, seen, seed);
            }
            var coordinate = ScientificFormula.input(0);
            append(result, seen, ScientificFormula.literal(1));
            append(result, seen, coordinate);
            for (int power : new int[]{2, 3, -1, -2}) append(result, seen, coordinate.pow(ScientificFormula.literal(power)));
            for (double rate : new double[]{1, .5, 2}) {
                var argument = rate == 1 ? coordinate : ScientificFormula.literal(rate).multiply(coordinate);
                append(result, seen, argument.sin());
                append(result, seen, argument.cos());
                append(result, seen, argument.exp());
            }
            append(result, seen, coordinate.log());
            append(result, seen, coordinate.sqrt());
            append(result, seen, coordinate.abs());
            // These generic grammar branches explicitly exercise unsupported primitives.
            append(result, seen, coordinate.tanh());
            append(result, seen, coordinate.multiply(coordinate.exp()));
            return List.copyOf(result);
        }

        private void append(List<ScientificFormula> result, HashSet<Expr> seen, ScientificFormula formula) {
            prep(FormulaTreeOps.nodes(formula.tree()));
            if (FormulaTreeOps.withinBounds(formula, 1, budget) && seen.add(formula.tree())) result.add(formula);
        }

        private void prepareWindows() {
            int width = Math.min(limits.windowSamples(), Math.max(3, x.length / 2 + 1));
            int count = Math.min(limits.maxWindows(), x.length - width + 1);
            for (int j = 0; j < count; j++) {
                int from = count == 1 ? 0 : (int) ((long) j * (x.length - width) / (count - 1));
                windows.add(new Window(from, from + width));
            }
            weakTarget = new double[windows.size()];
            for (int j = 0; j < windows.size(); j++) {
                var window = windows.get(j);
                var features = new double[window.to - window.from][1];
                for (double[] feature : features) feature[0] = 1;
                var row = weakRow(window, features);
                weakTarget[j] = row.derivativeMoment();
            }
        }

        private ScalarWeakBalance.Row weakRow(Window window, double[][] features) {
            int n = window.to - window.from;
            prep(12L * n + 4L * n * features[0].length);
            double[] times = new double[n], positions = new double[n];
            for (int i = 0; i < n; i++) { times[i] = x[window.from + i][0]; positions[i] = y[window.from + i]; }
            weakRows++;
            if (order == 1) return ScalarWeakBalance.fitRow(times, positions, features);
            var row = WeakPositionBalance.fitRow(times, positions, features);
            return new ScalarWeakBalance.Row(row.averagedFeatures(), row.accelerationMoment(), row.positionNoiseGain());
        }

        private void consider(List<ScientificFormula> sources) {
            checkCancelled();
            if (structures == structureLimit) stop(Termination.STRUCTURE_LIMIT);
            structures++;
            var selected = new ArrayList<Basis>();
            for (var source : sources) {
                var basis = basis(source);
                if (basis.isEmpty()) return;
                selected.add(basis.orElseThrow());
            }
            try {
                Candidate candidate = mode == Mode.WEAK ? weakCandidate(selected) : directCandidate(selected);
                if (candidate == null) { failures++; return; }
                if (!FormulaTreeOps.withinBounds(candidate.formula(), 1, budget)) { failures++; return; }
                retain(candidate);
            } catch (ArithmeticException ex) { domains++; }
        }

        private void retain(Candidate candidate) {
            prep(FormulaTreeOps.nodes(candidate.formula().tree()));
            String shape = FormulaTreeOps.shape(candidate.formula().tree());
            int position = 0;
            for (int i = 0; i < candidates.size(); i++) {
                var previous = candidates.get(i);
                prep(FormulaTreeOps.nodes(previous.formula().tree()) + 1L);
                int comparison = compare(previous, candidate);
                if (FormulaTreeOps.shape(previous.formula().tree()).equals(shape)) {
                    if (comparison <= 0) return;
                    candidates.remove(i);
                    break;
                }
                if (comparison <= 0) position++;
            }
            candidates.add(position, candidate);
            if (candidates.size() > proposalLimit) candidates.removeLast();
        }

        private int compare(Candidate left, Candidate right) {
            int result = Double.compare(Math.max(1e-24, left.screeningNmse()), Math.max(1e-24, right.screeningNmse()));
            if (result == 0) result = Double.compare(Math.max(1e-24, left.fittingNmse()), Math.max(1e-24, right.fittingNmse()));
            if (result == 0) result = Integer.compare(left.formula().operationCount(), right.formula().operationCount());
            if (result == 0) {
                prep(FormulaTreeOps.nodes(left.formula().tree()) + FormulaTreeOps.nodes(right.formula().tree()));
                result = left.formula().expression().compareTo(right.formula().expression());
            }
            return result;
        }

        private Optional<Basis> basis(ScientificFormula source) {
            var known = bases.get(source.tree());
            if (known != null) return known;
            Optional<Basis> result = createBasis(source);
            bases.put(source.tree(), result);
            return result;
        }

        private Optional<Basis> createBasis(ScientificFormula source) {
            int remaining = (int) (limits.maxPrimitiveWork() - primitiveVisits);
            if (remaining <= 0) stop(Termination.PRIMITIVE_LIMIT);
            primitiveCalls++;
            var primitiveLimits = new ScientificAntiderivatives.Limits(budget.maxNodes(), budget.maxNodes(),
                    budget.maxDepth(), Math.min(1_000_000, remaining));
            var result = ScientificAntiderivatives.integrate(source, order, primitiveLimits);
            primitiveVisits += result.nodeVisits();
            if (result.status() == ScientificAntiderivatives.Status.CANCELLED) stop(Termination.CANCELLED);
            if (result.primitive().isEmpty()) {
                unsupported++;
                if (primitiveVisits >= limits.maxPrimitiveWork()) stop(Termination.PRIMITIVE_LIMIT);
                return Optional.empty();
            }
            if (!ScalarIntegralDomain.accepts(source, x[0][0], x[x.length - 1][0], () -> prep(1))) {
                domains++;
                return Optional.empty();
            }
            var primitive = result.primitive().orElseThrow().particular();
            double[] values = evaluate(primitive);
            if (values == null) { domains++; return Optional.empty(); }
            double[] weakValues = null;
            if (mode == Mode.WEAK) {
                var sourceValues = evaluate(source);
                if (sourceValues == null) { domains++; return Optional.empty(); }
                weakValues = new double[windows.size()];
                try {
                    for (int j = 0; j < windows.size(); j++) {
                        var window = windows.get(j);
                        var features = new double[window.to - window.from][1];
                        prep(features.length);
                        for (int i = 0; i < features.length; i++) features[i][0] = sourceValues[window.from + i];
                        weakValues[j] = weakRow(window, features).averagedFeatures()[0];
                    }
                } catch (ArithmeticException ex) { domains++; return Optional.empty(); }
            }
            return Optional.of(new Basis(source, primitive, values, weakValues));
        }

        private Candidate directCandidate(List<Basis> selected) {
            int freedoms = order;
            var columns = design(selected, freedoms);
            var fitted = fit(columns, target, false);
            if (fitted == null) return null;
            var graph = graph(selected, fitted.coefficients, freedoms);
            if (mode == Mode.LOGARITHMIC_INTEGRAL) graph = ScientificFormula.literal(sign).multiply(graph.exp());
            var predictions = evaluate(graph);
            if (predictions == null) throw new ArithmeticException("nonfinite integrated predictions");
            double originalError = error(y, predictions, false);
            if (!Double.isFinite(originalError)) return null;
            return new Candidate(law(selected, fitted.coefficients, freedoms), graph, fitted.score, originalError);
        }

        private Candidate weakCandidate(List<Basis> selected) {
            var columns = new double[selected.size()][];
            for (int j = 0; j < columns.length; j++) columns[j] = selected.get(j).weakValues;
            var weakFit = fit(columns, weakTarget, true);
            if (weakFit == null) return null;
            var residual = y.clone();
            prep((long) selected.size() * y.length);
            for (int j = 0; j < selected.size(); j++) for (int i = 0; i < y.length; i++) {
                residual[i] -= weakFit.coefficients[j] * selected.get(j).values[i];
            }
            if (!finite(residual)) return null;
            var freedoms = design(List.of(), order);
            var nullspace = fit(freedoms, residual, true);
            if (nullspace == null) return null;
            var coefficients = Arrays.copyOf(nullspace.coefficients, order + selected.size());
            System.arraycopy(weakFit.coefficients, 0, coefficients, order, selected.size());
            var graph = graph(selected, coefficients, order);
            var predictions = evaluate(graph);
            if (predictions == null) throw new ArithmeticException("nonfinite weak reconstruction");
            double originalError = error(y, predictions, false);
            if (!Double.isFinite(originalError)) return null;
            return new Candidate(law(selected, coefficients, order), graph, weakFit.score, originalError);
        }

        private double[][] design(List<Basis> selected, int freedoms) {
            prep((long) y.length * freedoms);
            var columns = new double[freedoms + selected.size()][];
            columns[0] = new double[y.length];
            Arrays.fill(columns[0], 1);
            if (freedoms == 2) {
                columns[1] = new double[y.length];
                for (int i = 0; i < y.length; i++) columns[1][i] = x[i][0];
            }
            for (int j = 0; j < selected.size(); j++) columns[freedoms + j] = selected.get(j).values;
            return columns;
        }

        private Fit fit(double[][] columns, double[] response, boolean energy) {
            if (columns.length >= response.length) return null;
            long units = response.length * (8L * columns.length * columns.length + 8L * columns.length + 8);
            checkCancelled();
            if (units > limits.maxLinearAlgebraWork() - linearWork) stop(Termination.LINEAR_ALGEBRA_LIMIT);
            linearWork += units;
            prep((long) response.length * (columns.length + 1));
            var copy = Arrays.stream(columns).map(double[]::clone).toArray(double[][]::new);
            systems++;
            var coefficients = CenteredLeastSquares.solveUncenteredFullRank(copy, response.clone());
            if (coefficients == null || !finite(coefficients)) return null;
            var predictions = new double[response.length];
            prep((long) predictions.length * columns.length);
            for (int j = 0; j < columns.length; j++) for (int i = 0; i < predictions.length; i++) {
                predictions[i] += coefficients[j] * columns[j][i];
            }
            double score = error(response, predictions, energy);
            return Double.isFinite(score) ? new Fit(coefficients, score) : null;
        }

        private ScientificFormula graph(List<Basis> selected, double[] coefficients, int freedoms) {
            var graph = ScientificFormula.literal(coefficients[0]);
            if (freedoms == 2) graph = graph.add(ScientificFormula.literal(coefficients[1]).multiply(ScientificFormula.input(0)));
            for (int j = 0; j < selected.size(); j++) {
                graph = graph.add(ScientificFormula.literal(coefficients[freedoms + j]).multiply(selected.get(j).primitive));
            }
            prep(FormulaTreeOps.nodes(graph.tree()));
            return graph;
        }

        private ScientificFormula law(List<Basis> selected, double[] coefficients, int freedoms) {
            var result = ScientificFormula.literal(coefficients[freedoms]).multiply(selected.getFirst().source);
            for (int j = 1; j < selected.size(); j++) {
                result = result.add(ScientificFormula.literal(coefficients[freedoms + j]).multiply(selected.get(j).source));
            }
            prep(FormulaTreeOps.nodes(result.tree()));
            return result;
        }

        private double[] evaluate(ScientificFormula formula) {
            int nodes = FormulaTreeOps.nodes(formula.tree());
            prep(nodes);
            var result = new double[x.length];
            for (int i = 0; i < x.length; i++) {
                checkCancelled();
                if (nodes > evaluationLimit - evaluations) stop(Termination.EVALUATION_LIMIT);
                evaluations += nodes;
                result[i] = formula.applyAsDouble(x[i]);
                if (!Double.isFinite(result[i])) return null;
            }
            return result;
        }

        private double error(double[] observations, double[] predictions, boolean energy) {
            prep(3L * observations.length);
            double scale = 0;
            boolean constant = true;
            for (double value : observations) {
                scale = Math.max(scale, Math.abs(value));
                constant &= value == observations[0];
            }
            if (scale == 0) scale = 1;
            double mean = 0;
            if (!energy && !constant) for (double value : observations) mean += value / scale / observations.length;
            double numerator = 0, denominator = constant ? observations.length : 0;
            for (int i = 0; i < observations.length; i++) {
                double residual = observations[i] / scale - predictions[i] / scale;
                double centered = observations[i] / scale - mean;
                numerator += residual * residual;
                if (!constant) denominator += centered * centered;
            }
            if (!Double.isFinite(numerator) || !Double.isFinite(denominator)) return Double.POSITIVE_INFINITY;
            return denominator == 0 ? numerator == 0 ? 0 : Double.POSITIVE_INFINITY : numerator / denominator;
        }

        private void prep(long units) {
            checkCancelled();
            if (units > limits.maxPreprocessingWork() - preprocessing) stop(Termination.PREPROCESSING_LIMIT);
            preprocessing += units;
        }

        private void checkCancelled() { if (Thread.currentThread().isInterrupted()) stop(Termination.CANCELLED); }
        private void stop(Termination reason) { termination = reason; throw new Stopped(); }
    }

    private static boolean finite(double[] values) { return Arrays.stream(values).allMatch(Double::isFinite); }
    private static final class Stopped extends RuntimeException { private static final long serialVersionUID = 1L; }
}
