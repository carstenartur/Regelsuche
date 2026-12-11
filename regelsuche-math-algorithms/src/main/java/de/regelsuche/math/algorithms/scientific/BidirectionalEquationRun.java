package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import de.regelsuche.ast.Expr;
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates.Diagnostics;
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates.Limits;
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates.Status;
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationIndex.Term;
import de.regelsuche.math.algorithms.scientific.BidirectionalResponsePath.Operation;
import de.regelsuche.math.algorithms.scientific.BidirectionalResponsePath.Step;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/** Invocation-local state; the provider never retains measurements between calls. */
final class BidirectionalEquationRun {
    private static final List<UnaryOperator<ScientificFormula>> UNARY = List.of(ScientificFormula::sin,
            ScientificFormula::cos, ScientificFormula::sqrt, ScientificFormula::log, ScientificFormula::exp,
            ScientificFormula::tanh, value -> literal(1).divide(value), value -> value.pow(literal(2)));
    private record Candidate(ScientificFormula formula, double error) {}
    private static final Comparator<Candidate> ORDER = Comparator
            .comparingDouble((Candidate c) -> Math.max(1e-24, c.error))
            .thenComparingInt(c -> c.formula.operationCount()).thenComparing(c -> c.formula.expression());

    private final EquationCandidateContext context;
    private final Limits limits;
    private final long evaluationLimit;
    private final List<Term> forward = new ArrayList<>();
    private final List<Term> factors = new ArrayList<>();
    private final Set<Expr> seenForward = new HashSet<>();
    private final Set<Expr> seenCandidates = new HashSet<>();
    private final BidirectionalEquationIndex index = new BidirectionalEquationIndex();
    private final Map<Integer, List<Candidate>> archive = new LinkedHashMap<>();
    private final Set<String> limitReasons = new HashSet<>();
    private double[][] x;
    private double[] y;
    private long evaluations;
    private int backwardTerms;
    private int matches;
    private boolean frontierLimited;
    private Status status = Status.DEGENERATE;

    BidirectionalEquationRun(EquationCandidateContext context, Limits limits, long assignedGeneration) {
        this.context = context;
        this.limits = limits;
        evaluationLimit = Math.min(limits.maxEvaluations(), assignedGeneration);
    }

    List<ScientificFormula> propose() {
        if (stopped()) return List.of();
        if (context.budget().maxCandidates() == 0 || limits.maxProposals() == 0 || evaluationLimit == 0
                || limits.maxMatches() == 0) {
            if (context.budget().maxCandidates() == 0) limitReasons.add("CANDIDATES");
            if (limits.maxProposals() == 0) limitReasons.add("PROPOSALS");
            if (evaluationLimit == 0) limitReasons.add("GENERATION_EVALUATIONS");
            if (limits.maxMatches() == 0) limitReasons.add("MATCHES");
            status = Status.DISABLED; return List.of();
        }
        if (context.observationCount() < 8) { status = Status.INSUFFICIENT_DATA; return List.of(); }
        sample();
        if (BidirectionalEquationIndex.direction(y) == null) return List.of();
        buildForward();
        buildBackward();
        var result = archive.values().stream().flatMap(List::stream).sorted(ORDER)
                .limit(Math.min(limits.maxProposals(), context.budget().maxCandidates()))
                .map(Candidate::formula).toList();
        if (archive.values().stream().mapToInt(List::size).sum() > result.size()) limitReasons.add("PROPOSALS");
        if (status != Status.CANCELLED && status != Status.WORK_LIMIT) {
            status = frontierLimited ? Status.WORK_LIMIT : result.isEmpty() ? Status.DEGENERATE : Status.PROPOSED;
        }
        return result;
    }

    private void sample() {
        var rows = context.measurements();
        var targets = context.targets();
        int count = Math.min(rows.length, limits.maxRows());
        if (count < rows.length) limitReasons.add("ROW_SAMPLE");
        x = new double[count][];
        y = new double[count];
        for (int i = 0; i < count; i++) {
            int source = i * (rows.length - 1) / (count - 1);
            x[i] = rows[source];
            y[i] = targets[source];
        }
    }

    private void buildForward() {
        var axes = new ArrayList<ScientificFormula>();
        for (int j = 0; j < context.featureCount(); j++) {
            axes.add(input(j));
            var term = addForward(input(j));
            if (term != null) factors.add(term);
        }
        // Fitting-only native/archived seeds share the same index with newly enumerated terms.
        context.seeds().stream().sorted(Comparator.comparingInt(ScientificFormula::operationCount))
                .limit(Math.min(24, limits.maxForward() / 4)).forEach(this::addForward);
        if (context.seeds().size() > Math.min(24, limits.maxForward() / 4)) limitReasons.add("SEED_FRONTIER");
        for (var operation : UNARY) for (var axis : axes) addForward(operation.apply(axis));
        var arithmetic = new ArrayList<ScientificFormula>();
        for (int j = 0; j < axes.size(); j++) {
            for (int k = 0; k < j; k++) {
                var a = axes.get(j);
                var b = axes.get(k);
                arithmetic.addAll(List.of(a.add(b), a.subtract(b), b.subtract(a), a.multiply(b),
                        a.divide(b), b.divide(a)));
            }
        }
        for (var term : arithmetic) addForward(term);
        var first = List.copyOf(forward);
        for (var operation : UNARY) for (var term : first) addForward(operation.apply(term.formula()));
        // Trigonometric/rational factors can be inverted without introducing ambiguous asin/acos branches.
        for (var term : first) {
            if (factors.size() >= 16) { limitReasons.add("FACTOR_FRONTIER"); break; }
            if (!factors.contains(term) && term.formula().operationCount() <= 2) factors.add(term);
        }
        forward.forEach(index::add);
        if (index.bucketDrops() > 0) {
            frontierLimited = true;
            limitReasons.add("INDEX_BUCKET");
        }
    }

    private Term addForward(ScientificFormula formula) {
        if (stopped() || !seenForward.add(formula.tree())) return null;
        if (forward.size() >= limits.maxForward()) {
            frontierLimited = true;
            limitReasons.add("FORWARD_FRONTIER");
            return null;
        }
        var values = values(formula);
        if (values == null) return null;
        var direction = BidirectionalEquationIndex.direction(values);
        if (direction == null) return null;
        var term = new Term(formula, values, direction);
        forward.add(term);
        return term;
    }

    private void buildBackward() {
        var first = new BidirectionalResponsePath(y.clone(), List.of());
        backwardTerms++;
        meet(first);
        var layer = List.of(first);
        int depth = 0;
        for (; depth < limits.backwardDepth() && !stopped() && !layer.isEmpty(); depth++) {
            var next = new ArrayList<BidirectionalResponsePath>();
            // Unary expansions of every current path precede input-dependent expansions.
            for (var path : layer) for (var step : path.unarySteps()) extend(path, step, next);
            for (var operation : List.of(Operation.MULTIPLY, Operation.DIVIDE, Operation.ADD, Operation.SUBTRACT)) {
                for (var path : layer) {
                    for (var factor : factors) extend(path,
                            new Step(operation, factor.formula(), factor.values(), 0), next);
                }
            }
            layer = List.copyOf(next);
            if (backwardTerms >= limits.maxBackward()) {
                frontierLimited = true;
                limitReasons.add("BACKWARD_FRONTIER");
                break;
            }
        }
        if (depth == limits.backwardDepth() && !layer.isEmpty()) limitReasons.add("BACKWARD_DEPTH");
    }

    private void extend(BidirectionalResponsePath parent, Step step, List<BidirectionalResponsePath> next) {
        if (stopped() || backwardTerms >= limits.maxBackward()) return;
        var path = parent.extend(step, this::spend);
        if (path == null || BidirectionalEquationIndex.direction(path.values()) == null) return;
        backwardTerms++;
        next.add(path);
        meet(path);
    }

    private void meet(BidirectionalResponsePath path) {
        var direction = BidirectionalEquationIndex.direction(path.values());
        if (direction == null) return;
        for (var term : index.matches(direction)) {
            if (stopped()) return;
            if (matches >= limits.maxMatches()) {
                limitReasons.add("MATCHES"); status = Status.WORK_LIMIT; return;
            }
            matches++;
            double alignment = Math.abs(CoordinateDictionary.dot(direction, term.direction()));
            if (alignment < 1 - 1e-4) continue;
            var fit = ResidualSpectrumSearch.profile(new double[][]{term.values()}, path.values(), new double[0]);
            if (!Double.isFinite(fit.sse()) || !Double.isFinite(fit.intercept())
                    || !Double.isFinite(fit.slopes()[0])) continue;
            var affine = literal(fit.intercept()).add(literal(fit.slopes()[0]).multiply(term.formula()));
            retain(path.invert(affine));
        }
    }

    private void retain(ScientificFormula formula) {
        if (!seenCandidates.add(formula.tree()) || !ScientificFormulaFit.assessStructure(formula,
                context.featureCount(), context.observationCount(), context.budget()).eligible()) return;
        var predicted = values(formula);
        if (predicted == null) return;
        double error = normalizedError(predicted, y);
        if (!Double.isFinite(error) || error > .05) return;
        var bucket = archive.computeIfAbsent(formula.operationCount(), ignored -> new ArrayList<>());
        var candidate = new Candidate(formula, error);
        bucket.add(candidate);
        bucket.sort(ORDER);
        // Three different expressions per size preserve diversity before the common refit.
        if (bucket.size() > 3) { bucket.removeLast(); limitReasons.add("ARCHIVE_PER_SIZE"); }
    }

    private double[] values(ScientificFormula formula) {
        if (!FormulaTreeOps.withinBounds(formula, context.featureCount(), context.budget())) return null;
        int nodes = FormulaTreeOps.nodes(formula.tree());
        var values = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            if (!spend(nodes)) return null;
            values[i] = formula.applyAsDouble(x[i]);
            if (!Double.isFinite(values[i])) return null;
        }
        return values;
    }

    static double normalizedError(double[] predicted, double[] target) {
        double scale = Arrays.stream(target).map(Math::abs).max().orElse(0);
        if (!(scale > 0)) return Double.POSITIVE_INFINITY;
        double mean = Arrays.stream(target).map(v -> v / scale).average().orElse(0);
        double error = 0, variance = 0;
        for (int i = 0; i < target.length; i++) {
            double residual = predicted[i] / scale - target[i] / scale;
            double centered = target[i] / scale - mean;
            error += residual * residual;
            variance += centered * centered;
        }
        return variance > 0 ? error / variance : Double.POSITIVE_INFINITY;
    }

    private boolean spend(int units) {
        if (stopped()) return false;
        if (units > evaluationLimit - evaluations) {
            limitReasons.add("GENERATION_EVALUATIONS"); status = Status.WORK_LIMIT; return false;
        }
        evaluations += units;
        return true;
    }

    private boolean stopped() {
        if (Thread.currentThread().isInterrupted()) status = Status.CANCELLED;
        return status == Status.CANCELLED || status == Status.WORK_LIMIT;
    }

    Diagnostics diagnostics(int proposals) {
        return new Diagnostics(status, x == null ? 0 : x.length, forward.size(), backwardTerms,
                matches, evaluations, proposals);
    }

    EquationGenerationEvidence evidence(int proposals) {
        var bounds = new LinkedHashMap<String, Long>();
        bounds.put("maxRows", (long) limits.maxRows());
        bounds.put("maxForward", (long) limits.maxForward());
        bounds.put("maxBackward", (long) limits.maxBackward());
        bounds.put("backwardDepth", (long) limits.backwardDepth());
        bounds.put("maxMatches", (long) limits.maxMatches());
        bounds.put("maxProposals", (long) limits.maxProposals());
        bounds.put("maxEvaluations", limits.maxEvaluations());
        bounds.put("maxSeeds", (long) Math.min(24, limits.maxForward() / 4));
        bounds.put("maxFactors", 16L);
        bounds.put("maxArchivePerSize", 3L);
        bounds.put("maxIndexBucketTerms", (long) BidirectionalEquationIndex.MAX_BUCKET_TERMS);
        bounds.put("maxNodes", (long) context.budget().maxNodes());
        bounds.put("maxDepth", (long) context.budget().maxDepth());
        bounds.put("maxParameters", (long) context.budget().maxParameters());
        bounds.put("assignedCandidates", (long) context.budget().maxCandidates());
        var counts = Map.of("sampledRows", (long) (x == null ? 0 : x.length), "forwardTerms", (long) forward.size(),
                "backwardTerms", (long) backwardTerms, "matches", (long) matches, "proposals", (long) proposals,
                "indexBucketDrops", index.bucketDrops());
        return new EquationGenerationEvidence("bidirectional_equation", "bidirectional-equation/v1",
                status.name(), EquationCandidateWorkBudget.GENERATION_UNIT, evaluationLimit, evaluations,
                bounds, counts, limitReasons);
    }
}
