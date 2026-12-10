package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Experimental fitting-only scalar derivative proposals. One bounded generic formula
 * search fits estimated derivatives, supported formulas are integrated symbolically, and
 * the ordinary candidate pipeline subsequently refits their original-graph predictions.
 * That unconstrained refit is empirical and is not certified to retain the differential
 * identity of the particular primitive. No discovery pipeline or provider is re-entered.
 */
public final class DerivativeEquationCandidates implements EquationCandidateProvider {
    public enum Mode { FIRST, SECOND, LOGARITHMIC }
    public enum Status { NOT_RUN, DISABLED, GENERATED, NO_CANDIDATES, INVALID_DATA, ESTIMATION_FAILED, CANCELLED }

    /**
     * searchBudget bounds all inner expression-node evaluations, including original-domain
     * replay. Derivative designs and symbolic node visits have their own explicit bounds.
     * maxReconstructions limits primitive attempts, not only successful outputs.
     */
    public record Settings(Mode mode, EquationCandidateBudget searchBudget,
                           LocalPolynomialDerivatives.Limits derivativeLimits,
                           ScientificAntiderivatives.Limits integrationLimits, int maxReconstructions) {
        public Settings {
            Objects.requireNonNull(mode, "mode");
            Objects.requireNonNull(searchBudget, "searchBudget");
            Objects.requireNonNull(derivativeLimits, "derivativeLimits");
            Objects.requireNonNull(integrationLimits, "integrationLimits");
            if (maxReconstructions < 0 || maxReconstructions > 256) throw new IllegalArgumentException("maxReconstructions must be 0 to 256");
        }
        public static Settings defaults(Mode mode) {
            return new Settings(mode, new EquationCandidateBudget(128, 95, 16, 20, 16, 2_000_000, 32, 4, 6817),
                    LocalPolynomialDerivatives.Limits.defaults(), ScientificAntiderivatives.Limits.defaults(), 24);
        }
    }

    /** Immutable diagnostics for one complete invocation. Inner and downstream outer work are separate. */
    public record Diagnostics(Mode mode, Status status, LocalPolynomialDerivatives.Diagnostics estimation,
                              int logTransforms, int seedCandidates, int innerCandidates, int innerGenerations,
                              long innerEvaluations, long reconstructionEvaluations, int primitiveAttempts,
                              long primitiveNodeVisits, int unsupportedPrimitives, int rejectedReconstructions,
                              int emittedCandidates, EquationSearchDiagnostics searchDiagnostics, String detail) {
        public Diagnostics {
            Objects.requireNonNull(mode, "mode");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(estimation, "estimation");
            Objects.requireNonNull(searchDiagnostics, "searchDiagnostics");
            Objects.requireNonNull(detail, "detail");
        }
        public long innerFits() { return searchDiagnostics.stages().stream().mapToLong(EquationSearchDiagnostics.Stage::refits).sum(); }
    }

    private final Settings settings;
    private volatile Diagnostics lastDiagnostics;

    public DerivativeEquationCandidates(Mode mode) { this(Settings.defaults(mode)); }
    public DerivativeEquationCandidates(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
        lastDiagnostics = new Invocation(settings).diagnostics(Status.NOT_RUN, "not invoked");
    }

    @Override public boolean requiresSingleSeries() { return true; }

    public Settings settings() { return settings; }
    /** For concurrent calls, this is the last completed invocation, never a partial ledger. */
    public Diagnostics lastDiagnostics() { return lastDiagnostics; }
    @Override public String id() { return "derivative_" + settings.mode().name().toLowerCase(java.util.Locale.ROOT); }

    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
        Objects.requireNonNull(context, "context");
        var invocation = new Invocation(settings);
        var result = invocation.run(context);
        lastDiagnostics = invocation.completed;
        return result;
    }

    private static final class Invocation {
        private final Settings settings;
        private LocalPolynomialDerivatives.Diagnostics estimation;
        private int logTransforms;
        private int seedCandidates;
        private int innerCandidates;
        private int innerGenerations;
        private long innerEvaluations;
        private long reconstructionEvaluations;
        private int primitiveAttempts;
        private long primitiveNodeVisits;
        private int unsupportedPrimitives;
        private int rejectedReconstructions;
        private int emittedCandidates;
        private EquationSearchDiagnostics searchDiagnostics = EquationSearchDiagnostics.empty();
        private Diagnostics completed;

        private Invocation(Settings settings) {
            this.settings = settings;
            estimation = new LocalPolynomialDerivatives.Diagnostics(0, 0, 0, 0, 0, 0, settings.derivativeLimits().polynomialDegree());
        }

        private List<ScientificFormula> run(EquationCandidateContext context) {
            var budget = settings.searchBudget();
            if (budget.maxCandidates() == 0 || budget.maxEvaluations() == 0 || settings.maxReconstructions() == 0
                    || settings.derivativeLimits().maxDesignCells() == 0 || settings.integrationLimits().maxWork() == 0
                    || context.budget().maxCandidates() == 0 || context.budget().maxEvaluations() == 0) {
                return finish(List.of(), Status.DISABLED, "zero configured or outer budget");
            }
            if (Thread.currentThread().isInterrupted()) return finish(List.of(), Status.CANCELLED, "interrupted");
            if (context.featureCount() != 1) return finish(List.of(), Status.INVALID_DATA, "only one scalar graph is supported");
            if (context.observationCount() > settings.derivativeLimits().maxRows()) {
                return finish(List.of(), Status.INVALID_DATA, "derivative row limit exceeded");
            }
            var x = context.measurements();
            var y = context.targets();
            double sign = Math.signum(y[0]);
            if (settings.mode() == Mode.LOGARITHMIC) {
                for (int i = 0; i < y.length; i++) {
                    if (y[i] == 0 || Math.signum(y[i]) != sign) {
                        return finish(List.of(), Status.INVALID_DATA, "logarithmic derivatives require one nonzero target sign");
                    }
                    y[i] = Math.log(Math.abs(y[i]));
                    logTransforms++;
                }
            }
            int order = settings.mode() == Mode.SECOND ? 2 : 1;
            var estimated = LocalPolynomialDerivatives.estimate(x, y, order, settings.derivativeLimits());
            estimation = estimated.diagnostics();
            if (estimated.estimates().isEmpty()) {
                return finish(List.of(), estimated.status() == LocalPolynomialDerivatives.Status.CANCELLED ? Status.CANCELLED
                        : Status.ESTIMATION_FAILED, estimated.detail());
            }
            var data = estimated.estimates().orElseThrow();
            var sortedX = data.measurements();
            var seeds = seeds(context.seeds(), sortedX, budget);
            seedCandidates = seeds.size();
            int reconstructionLimit = Math.min(settings.maxReconstructions(), context.budget().maxCandidates());
            // Reserve at most a quarter of the ledger for bounded full-formula replay.
            long reserve = Math.min(budget.maxEvaluations() / 4,
                    (long) reconstructionLimit * context.budget().maxNodes() * x.length);
            var searchBudget = evaluations(budget, budget.maxEvaluations() - reserve);
            var instrumentation = new SearchDiagnostics(true);
            var searched = RecursiveFormulaSearch.search(new EquationCandidateContext(sortedX, data.targets(), seeds, searchBudget),
                    new FormulaSearchWork(searchBudget), instrumentation);
            searchDiagnostics = instrumentation.snapshot(searched.termination());
            innerCandidates = searched.proposed();
            innerGenerations = searched.generations();
            innerEvaluations = searched.evaluations();
            if (searched.termination() == EquationSearchDiagnostics.Termination.CANCELLED) {
                return finish(List.of(), Status.CANCELLED, "inner search interrupted");
            }
            var result = new ArrayList<ScientificFormula>();
            var seen = new HashSet<de.regelsuche.ast.Expr>();
            for (var model : searched.models()) {
                if (Thread.currentThread().isInterrupted()) return finish(result, Status.CANCELLED, "interrupted");
                if (primitiveAttempts >= reconstructionLimit) break;
                primitiveAttempts++;
                var integrated = ScientificAntiderivatives.integrate(model.formula().orElseThrow(), order, settings.integrationLimits());
                primitiveNodeVisits += integrated.nodeVisits();
                if (integrated.status() == ScientificAntiderivatives.Status.CANCELLED) {
                    return finish(result, Status.CANCELLED, "symbolic integration interrupted");
                }
                if (integrated.primitive().isEmpty()) { unsupportedPrimitives++; continue; }
                var primitive = integrated.primitive().orElseThrow();
                var reconstructed = settings.mode() == Mode.LOGARITHMIC
                        ? ScientificFormula.literal(sign).multiply(primitive.particular().exp())
                        : primitive.formula(new double[order]);
                if (!FormulaTreeOps.withinBounds(reconstructed, 1, context.budget()) || !seen.add(reconstructed.tree())) {
                    rejectedReconstructions++;
                    continue;
                }
                int nodes = FormulaTreeOps.nodes(reconstructed.tree());
                long cost = (long) nodes * x.length;
                if (cost > budget.maxEvaluations() - innerEvaluations) { rejectedReconstructions++; continue; }
                boolean finite = true;
                for (var row : x) {
                    innerEvaluations += nodes;
                    reconstructionEvaluations += nodes;
                    if (!Double.isFinite(reconstructed.applyAsDouble(row))) { finite = false; break; }
                }
                if (finite) result.add(reconstructed);
                else rejectedReconstructions++;
            }
            return finish(result, result.isEmpty() ? Status.NO_CANDIDATES : Status.GENERATED,
                    "inner search termination: " + searched.termination());
        }

        private List<ScientificFormula> finish(List<ScientificFormula> formulas, Status status, String detail) {
            emittedCandidates = formulas.size();
            completed = diagnostics(status, detail);
            return List.copyOf(formulas);
        }

        private Diagnostics diagnostics(Status status, String detail) {
            return new Diagnostics(settings.mode(), status, estimation, logTransforms, seedCandidates,
                    innerCandidates, innerGenerations, innerEvaluations, reconstructionEvaluations, primitiveAttempts,
                    primitiveNodeVisits, unsupportedPrimitives, rejectedReconstructions, emittedCandidates, searchDiagnostics, detail);
        }
    }

    /** Generic elementary grammar seeds; all constants come from fitting abscissae or fixed grammar values. */
    private static List<ScientificFormula> seeds(List<ScientificFormula> supplied, double[][] sortedX,
                                                 EquationCandidateBudget budget) {
        var result = new ArrayList<ScientificFormula>();
        var x = ScientificFormula.input(0);
        addSeed(result, ScientificFormula.literal(1), budget);
        addSeed(result, x, budget);
        for (int exponent = 2; exponent <= 4; exponent++) addSeed(result, x.pow(ScientificFormula.literal(exponent)), budget);
        double min = sortedX[0][0];
        double max = sortedX[sortedX.length - 1][0];
        double scale = (max - min) / 2;
        double center = min / 2 + max / 2;
        if (scale > 0 && Double.isFinite(scale)) {
            var normalized = ScientificFormula.normalizedInput(0, center, scale);
            // An affine input gives the ordinary fitter location and scale parameters.
            for (var coordinate : List.of(x, normalized)) {
                for (var op : new ScientificFormula.Op[]{ScientificFormula.Op.SIN, ScientificFormula.Op.COS,
                        ScientificFormula.Op.EXP, ScientificFormula.Op.LOG, ScientificFormula.Op.SQRT, ScientificFormula.Op.ABS}) {
                    addSeed(result, coordinate.unary(op), budget);
                }
                addSeed(result, ScientificFormula.literal(1).divide(coordinate), budget);
            }
        }
        for (var seed : supplied) {
            if (result.size() >= 256) break;
            addSeed(result, seed, budget);
        }
        return List.copyOf(result);
    }

    private static void addSeed(List<ScientificFormula> seeds, ScientificFormula formula, EquationCandidateBudget budget) {
        if (FormulaTreeOps.withinBounds(formula, 1, budget)
                && seeds.stream().noneMatch(seed -> seed.tree().equals(formula.tree()))) seeds.add(formula);
    }

    private static EquationCandidateBudget evaluations(EquationCandidateBudget budget, long evaluations) {
        return new EquationCandidateBudget(budget.maxCandidates(), budget.maxNodes(), budget.maxDepth(), budget.maxParameters(),
                budget.maxIterations(), evaluations, budget.maxPopulation(), budget.maxGenerations(), budget.seed());
    }
}
