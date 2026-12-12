package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import de.regelsuche.ast.Expr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/** One invocation's bounded dictionary, fitting-only front and distinct work ledgers. */
final class DynamicSparseEquationRun {
    private static final List<UnaryOperator<ScientificFormula>> UNARY = List.of(
            ScientificFormula::sin, ScientificFormula::cos, ScientificFormula::exp,
            ScientificFormula::log, ScientificFormula::sqrt, ScientificFormula::tanh,
            formula -> formula.pow(literal(2)), formula -> literal(1).divide(formula));
    private record Term(ScientificFormula formula, double[] values, double[] direction) {}

    private final EquationCandidateContext context;
    private final DynamicSparseEquationCandidates.Limits limits;
    private final long nodeLimit;
    private final List<Term> dictionary = new ArrayList<>();
    private final Set<Expr> seen = new HashSet<>();
    private final Map<Expr, Term> logged = new HashMap<>();
    private final Set<Expr> invalidLogs = new HashSet<>();
    private final List<FittingFormulaArchive.Entry> archive = new ArrayList<>();
    private final List<ScientificFormula> useful = new ArrayList<>();
    private final Set<String> reasons = new HashSet<>();
    private double[][] x;
    private double[] target;
    private double[] response;
    private double[] logResponse;
    private double scale;
    private double sign;
    private long nodes;
    private long linearWork;
    private int attempted;
    private int fits;
    private int rounds;
    private String status = "COMPLETED";

    DynamicSparseEquationRun(EquationCandidateContext context, DynamicSparseEquationCandidates.Limits limits,
                             long assignedGeneration) {
        this.context = context;
        this.limits = limits;
        nodeLimit = Math.min(assignedGeneration, limits.maxNodeEvaluations());
    }

    EquationCandidateProvider.Generation generate() {
        if (stopped()) return result();
        if (context.budget().maxCandidates() == 0 || context.budget().maxEvaluations() == 0
                || limits.maxProposals() == 0 || nodeLimit == 0 || limits.maxLinearWork() == 0) {
            status = "DISABLED";
            return result();
        }
        if (context.observationCount() < 8) { status = "INSUFFICIENT_DATA"; return result(); }
        if (!sample()) return result();
        initialize();
        double previous = Double.POSITIVE_INFINITY;
        for (int round = 0; round <= limits.maxRounds() && !stopped(); round++) {
            useful.clear();
            sparse(false);
            if (logResponse != null && !stopped()) sparse(true);
            rounds++;
            double best = archive.stream().mapToDouble(FittingFormulaArchive.Entry::error).min().orElse(Double.POSITIVE_INFINITY);
            if (round == limits.maxRounds()) { reasons.add("GROWTH_ROUNDS"); break; }
            if (round > 0 && !(best < previous * (1 - 1e-10))) break;
            previous = best;
            int before = dictionary.size();
            grow();
            if (dictionary.size() == before) break;
        }
        return result();
    }

    private boolean sample() {
        var allX = context.measurements();
        var allY = context.targets();
        int count = Math.min(allY.length, limits.maxRows());
        if (!linear(8L * count)) return false;
        if (count < allY.length) reasons.add("ROW_SAMPLE");
        x = new double[count][];
        target = new double[count];
        response = new double[count];
        for (int row = 0; row < count; row++) {
            int source = row * (allY.length - 1) / (count - 1);
            x[row] = allX[source];
            target[row] = allY[source];
            scale = Math.max(scale, Math.abs(target[row]));
        }
        if (!(scale > 0)) { status = "DEGENERATE"; return false; }
        for (int row = 0; row < count; row++) response[row] = target[row] / scale;
        if (BidirectionalEquationIndex.direction(response) == null) { status = "DEGENERATE"; return false; }
        logarithmicResponse();
        return !stopped();
    }

    private void logarithmicResponse() {
        sign = Math.signum(response[0]);
        if (sign == 0 || Arrays.stream(response).anyMatch(value -> Math.signum(value) != sign)) return;
        var values = new double[response.length];
        for (int row = 0; row < values.length; row++) {
            if (!nodes(2)) return;
            values[row] = Math.log(Math.abs(response[row]));
            if (!Double.isFinite(values[row])) return;
        }
        logResponse = values;
    }

    private void initialize() {
        var axes = new ArrayList<ScientificFormula>();
        for (int column = 0; column < context.featureCount(); column++) {
            var axis = input(column);
            axes.add(axis);
            add(axis);
        }
        context.seeds().stream().limit(12).forEach(this::add);
        for (var operation : UNARY) for (var axis : axes) add(operation.apply(axis));
        // The fit archive can expose useful subexpressions without parsing display strings.
        for (var seed : context.seeds().stream().limit(8).toList()) {
            for (var tree : FormulaTreeOps.subtrees(seed.tree()).stream().limit(16).toList()) {
                if (!FormulaTreeOps.literal(tree)) add(ScientificFormula.fromPortableTree(tree, context.featureCount()));
            }
        }
    }

    private void add(ScientificFormula formula) {
        if (stopped() || seen.contains(formula.tree())) return;
        if (dictionary.size() >= limits.maxColumns()) { reasons.add("DICTIONARY_COLUMNS"); return; }
        if (attempted >= 8 * limits.maxColumns()) { reasons.add("TERM_ATTEMPTS"); return; }
        attempted++;
        seen.add(formula.tree());
        var term = term(formula);
        if (term != null) dictionary.add(term);
    }

    private Term term(ScientificFormula formula) {
        int size = FormulaTreeOps.nodes(formula.tree());
        if (!linear(size) || !FormulaTreeOps.withinBounds(formula, context.featureCount(), context.budget())) return null;
        var values = values(formula);
        if (values == null || !linear(8L * values.length)) return null;
        var direction = BidirectionalEquationIndex.direction(values);
        return direction == null ? null : new Term(formula, values, direction);
    }

    private List<Term> terms(boolean product) {
        if (!product) return List.copyOf(dictionary);
        var result = new ArrayList<Term>();
        for (var source : dictionary) {
            if (stopped()) break;
            var key = source.formula().tree();
            if (invalidLogs.contains(key)) continue;
            var term = logged.get(key);
            if (term == null) {
                term = term(source.formula().abs().log());
                if (term == null) { invalidLogs.add(key); continue; }
                logged.put(key, term);
            }
            result.add(term);
        }
        return result;
    }

    private void sparse(boolean product) {
        var pool = terms(product);
        if (!limits.greedy()) { sparseBeam(pool, product); return; }
        var selected = new ArrayList<Term>();
        double[] y = product ? logResponse : response;
        var residual = centered(y);
        if (residual == null) return;
        double previous = Double.POSITIVE_INFINITY;
        for (int count = 0; count < limits.maxTerms() && !stopped(); count++) {
            var choice = choose(pool, selected, residual);
            if (choice == null) break;
            selected.add(choice);
            var fit = fit(selected, y);
            if (fit == null || !Double.isFinite(fit.sse()) || !(fit.sse() < previous)) break;
            previous = fit.sse();
            residual = fit.residual();
            retain(materialize(selected, fit, product), product);
            useful.add(choice.formula());
            if (fit.sse() <= 1e-24 * y.length) break;
        }
    }

    private void sparseBeam(List<Term> pool, boolean product) {
        reasons.add("SUPPORT_BEAM");
        reasons.add("SUPPORT_SHORTLIST");
        var directions = pool.stream().map(Term::direction).toArray(double[][]::new);
        var search = new DynamicSparseSupportBeam.Limits(limits.maxTerms(), limits.beamWidth(), limits.maxShortlist());
        DynamicSparseSupportBeam.search(directions, product ? logResponse : response, search,
                new DynamicSparseSupportBeam.Work() {
                    @Override public boolean reserve(long units) { return linear(units); }
                    @Override public boolean stopped() { return DynamicSparseEquationRun.this.stopped(); }
                    @Override public ResidualSpectrumSearch.Fit fit(List<Integer> indices) {
                        return DynamicSparseEquationRun.this.fit(indices.stream().map(pool::get).toList(), product ? logResponse : response);
                    }
                    @Override public void retain(DynamicSparseSupportBeam.Support support) {
                        var selected = support.indices().stream().map(pool::get).toList();
                        DynamicSparseEquationRun.this.retain(materialize(selected, support.fit(), product), product);
                        selected.stream().map(Term::formula).forEach(useful::add);
                    }
                });
    }

    private double[] centered(double[] values) {
        if (!linear(3L * values.length)) return null;
        double mean = Arrays.stream(values).average().orElseThrow();
        return Arrays.stream(values).map(value -> value - mean).toArray();
    }

    private Term choose(List<Term> pool, List<Term> selected, double[] residual) {
        Term best = null;
        double correlation = 0;
        for (var candidate : pool) {
            if (selected.contains(candidate)) continue;
            if (!linear(2L * residual.length)) return null;
            double value = Math.abs(CoordinateDictionary.dot(candidate.direction(), residual));
            if (Double.isFinite(value) && value > correlation) { best = candidate; correlation = value; }
        }
        return best;
    }

    private ResidualSpectrumSearch.Fit fit(List<Term> selected, double[] y) {
        long count = selected.size();
        // Dimension-based reservation for QR, copies, centering and residual replay; not hardware FLOPs.
        long reservation = y.length * (8 * count * count + 24 * count + 16) + 8 * count * count * count;
        if (!linear(reservation)) return null;
        fits++;
        return ResidualSpectrumSearch.profile(selected.stream().map(Term::values).toArray(double[][]::new), y, new double[0]);
    }

    private static ScientificFormula materialize(List<Term> selected, ResidualSpectrumSearch.Fit fit, boolean product) {
        var formula = literal(fit.intercept());
        for (int index = 0; index < selected.size(); index++) {
            formula = formula.add(literal(fit.slopes()[index]).multiply(selected.get(index).formula()));
        }
        return product ? formula.exp() : formula;
    }

    private void retain(ScientificFormula formula, boolean product) {
        // Products are fitted to log(abs(y/scale)); preserve the observed constant sign explicitly.
        formula = literal(product ? sign * scale : scale).multiply(formula);
        if (!linear(FormulaTreeOps.nodes(formula.tree())) || !ScientificFormulaFit.assessStructure(formula,
                context.featureCount(), context.observationCount(), context.budget()).eligible()) return;
        var predicted = values(formula);
        if (predicted == null || !linear(8L * target.length)) return;
        double error = BidirectionalEquationRun.normalizedError(predicted, target);
        if (!Double.isFinite(error)) return;
        archive.add(new FittingFormulaArchive.Entry(formula, error));
        if (archive.size() > 2 * limits.maxProposals()) {
            var retained = FittingFormulaArchive.select(archive, limits.maxProposals());
            archive.clear();
            archive.addAll(retained);
        }
    }

    private void grow() {
        var starts = new LinkedHashMap<Expr, ScientificFormula>();
        archive.stream().sorted(Comparator.comparingDouble(FittingFormulaArchive.Entry::error)).limit(4)
                .forEach(entry -> starts.putIfAbsent(entry.formula().tree(), entry.formula()));
        useful.stream().limit(8).forEach(formula -> starts.putIfAbsent(formula.tree(), formula));
        for (var operation : UNARY) for (var formula : starts.values()) add(operation.apply(formula));
        var factors = useful.stream().limit(8).toList();
        for (int left = 0; left < factors.size(); left++) {
            for (int right = 0; right < left; right++) {
                add(factors.get(left).multiply(factors.get(right)));
                add(factors.get(left).divide(factors.get(right)));
                add(factors.get(right).divide(factors.get(left)));
            }
        }
    }

    private double[] values(ScientificFormula formula) {
        int size = FormulaTreeOps.nodes(formula.tree());
        var values = new double[x.length];
        for (int row = 0; row < values.length; row++) {
            if (!nodes(size)) return null;
            values[row] = formula.applyAsDouble(x[row]);
            if (!Double.isFinite(values[row])) return null;
        }
        return values;
    }

    private boolean nodes(long amount) {
        if (stopped()) return false;
        if (amount > nodeLimit - nodes) { status = "WORK_LIMIT"; reasons.add("GENERATION_EVALUATIONS"); return false; }
        nodes += amount;
        return true;
    }

    private boolean linear(long amount) {
        if (stopped()) return false;
        if (amount > limits.maxLinearWork() - linearWork) { status = "WORK_LIMIT"; reasons.add("LINEAR_WORK"); return false; }
        linearWork += amount;
        return true;
    }

    private boolean stopped() {
        if (Thread.currentThread().isInterrupted()) status = "CANCELLED";
        return status.equals("CANCELLED") || status.equals("WORK_LIMIT");
    }

    private EquationCandidateProvider.Generation result() {
        int count = Math.min(limits.maxProposals(), context.budget().maxCandidates());
        var proposals = FittingFormulaArchive.select(archive, count).stream().map(FittingFormulaArchive.Entry::formula).toList();
        var bounds = new LinkedHashMap<String, Long>();
        bounds.put("maxRows", (long) limits.maxRows());
        bounds.put("maxColumns", (long) limits.maxColumns());
        bounds.put("maxTerms", (long) limits.maxTerms());
        bounds.put("maxRounds", (long) limits.maxRounds());
        bounds.put("maxProposals", (long) limits.maxProposals());
        bounds.put("maxNodeEvaluations", limits.maxNodeEvaluations());
        bounds.put("maxLinearWork", limits.maxLinearWork());
        if (!limits.greedy()) {
            bounds.put("beamWidth", (long) limits.beamWidth());
            bounds.put("maxShortlist", (long) limits.maxShortlist());
        }
        var counters = Map.of("rows", (long) (x == null ? 0 : x.length), "columns", (long) dictionary.size(),
                "termAttempts", (long) attempted, "rounds", (long) rounds, "qrFits", (long) fits,
                "linearWork", linearWork, "proposals", (long) proposals.size());
        var evidence = new EquationGenerationEvidence("dynamic_sparse", limits.greedy() ? "dynamic-sparse/v1" : "dynamic-sparse-beam/v1", status,
                EquationCandidateWorkBudget.GENERATION_UNIT, nodeLimit, nodes, bounds, counters, reasons);
        return new EquationCandidateProvider.Generation(proposals, Optional.of(evidence));
    }
}
