package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.CompositionPlan.Strategy.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** A bounded library of fitting vectors shared by forward and inverse composition. */
final class CompositionSearch {
    private static final int SCREEN = 48;
    static long generationCeiling(ScientificSearch config, int rows) {
        return (long) config.composition().trials() * Math.min(rows, SCREEN);
    }

    private static final int BANK = 512;
    private static final int BLOCK = 48;
    private static final ScientificFormula.Op[] FUNCTIONS = {SIN, COS, EXP, LOG, SQRT, TAN};
    private static final ScientificFormula.Op[] PAIRS = {ADD, SUBTRACT, MULTIPLY, DIVIDE};

    private record Term(ScientificFormula formula, double[] vector, double loss, double priority) {}
    private record Target(double[] values, java.util.function.UnaryOperator<ScientificFormula> restore) {}

    private final CompositionPlan plan;
    private final FormulaLanguage language;
    private final EquationSearchDeadline deadline;
    private final double[][] x;
    private final double[] y;
    private final double scale;
    private final int limit;
    private final int width;
    private final int maxNodes;
    private final int maxDepth;
    private final List<Term> bank = new ArrayList<>();
    private final List<Term> axes = new ArrayList<>();
    private final List<Term> shared = new ArrayList<>();
    private final List<Term> parents = new ArrayList<>();
    private final List<Target> targets = new ArrayList<>();
    private final List<ScientificFormula.Op> functions;
    private final List<ScientificFormula.Op> pairs;
    private final double[] buffer;
    private final double[] residual;
    private int used;
    private long replayRemaining;
    private double bestLoss = Double.POSITIVE_INFINITY;
    private double blockLoss;
    private ScientificFormula best;
    private Term[] sorted;
    private int anchor;

    private CompositionSearch(ScientificSearch config, double[][] fitX, double[] fitY,
                              EquationSearchDeadline deadline, CompositionPlan plan) {
        this.deadline = deadline;
        this.plan = plan;
        language = config.language();
        var work = config.budget().work();
        var bounds = work.fitting();
        maxNodes = bounds.maxNodes();
        maxDepth = bounds.maxDepth();
        replayRemaining = bounds.maxEvaluations();
        width = Math.min(plan.width(), bounds.maxPopulation());
        int n = Math.min(fitY.length, SCREEN);
        x = new double[n][];
        y = new double[n];
        double magnitude = 0;
        for (int i = 0; i < n; i++) {
            int k = (int) ((long) i * fitY.length / n);
            x[i] = fitX[k];
            y[i] = fitY[k];
            magnitude = Math.max(magnitude, Math.abs(y[i]));
        }
        scale = magnitude;
        buffer = new double[n];
        residual = new double[n];
        limit = width == 0 || bounds.maxCandidates() == 0 || bounds.maxEvaluations() == 0
                ? 0 : (int) Math.min(plan.trials(), work.maxGenerationEvaluations() / Math.max(1, n));
        functions = allowed(FUNCTIONS);
        pairs = allowed(PAIRS);
    }

    /** All phases share generation and replay allowances. Never consult a validation fold. */
    private static CompositionSearch search(ScientificSearch config, double[][] x, double[] y,
                                            EquationSearchDeadline deadline) {
        var plan = config.composition();
        var full = new CompositionSearch(config, x, y, deadline, plan);
        if (plan.simpleStart() && full.limit >= 3 && !plan.strategies().isEmpty()) {
            int share = full.limit / 3;
            var plain = plan.without(CompositionPlan.Strategy.values());
            var balanced = plan.without(LEARNED_ORDER, ADAPTIVE_ALLOCATION);
            for (var stage : List.of(plain, balanced)) {
                if (deadline.stopRequested()) break;
                var partial = new CompositionPlan(stage.strategies(), plan.prior(), share, plan.width());
                var first = new CompositionSearch(config, x, y, deadline, partial);
                first.run();
                full.used += first.used;
                if (full.verify(first.best, x, y, 0, 1)) {
                    full.best = first.best;
                    return full;
                }
            }
        }
        full.run();
        if (!full.verify(full.best, x, y, 0, 1)) full.best = null;
        return full;
    }

    private List<ScientificFormula.Op> allowed(ScientificFormula.Op[] source) {
        return Arrays.stream(source).filter(op -> language.allows(FormulaOperator.valueOf(op.name())))
                .sorted(Comparator.comparing(op -> !language.prefers(FormulaOperator.valueOf(op.name())))).toList();
    }

    static List<EquationModel> fit(ScientificSearch config, double[][] x, double[] y,
                                   EquationSearchDeadline deadline) {
        if (config.composition().trials() == 0 || deadline.stopRequested() || x.length < 4
                || x[0].length > ScientificFormula.MAX_INPUTS) return List.of();
        var search = search(config, x, y, deadline);
        var f = search.best;
        if (f == null || deadline.stopRequested()) return List.of();
        return List.of(new EquationModel("composition", f.expression(), f.boundedOperationCount() + 1, 0, f));
    }

    /** The archived model is never used to generate terms. Confirm one locked candidate only. */
    static CompositionResult recover(ScientificSearch config, FormulaRefinement.Result base,
                                     double[][] fitX, double[] fitY,
                                     double[][] x, double[] y, EquationSearchDeadline deadline) {
        var original = base.selected();
        if (config.composition().trials() == 0 || y.length < 10 || deadline.stopRequested()
                || x[0].length > ScientificFormula.MAX_INPUTS) {
            return new CompositionResult(original, base, 0, deadline.stopRequested());
        }
        if (matches(original, fitX, fitY, 1e-7)) {
            return new CompositionResult(original, base, 0, deadline.stopRequested());
        }
        var search = search(config, fitX, fitY, deadline);
        var proposed = search.best;
        // The locked candidate has already passed every fitting row.
        boolean pass = search.verify(proposed, x, y, 4, 5);
        boolean expired = deadline.stopRequested();
        return new CompositionResult(pass && !expired ? proposed : original, base, search.used, expired);
    }

    /** Charge only the nodes replayed for new candidates, including failed early attempts. */
    private boolean verify(ScientificFormula candidate, double[][] inputs, double[] targets, int start, int step) {
        if (candidate == null || deadline.stopRequested()) return false;
        int nodes = FormulaTreeOps.nodes(candidate.tree());
        for (int i = start; i < targets.length; i += step) {
            if (replayRemaining < nodes) return false;
            replayRemaining -= nodes;
            if (!close(candidate.applyAsDouble(inputs[i]), targets[i], 1e-11)) return false;
        }
        return true;
    }

    static boolean matches(java.util.function.ToDoubleFunction<double[]> formula,
                           double[][] x, double[] y, double tolerance) {
        for (int i = 0; i < y.length; i++) {
            if (!close(formula.applyAsDouble(x[i]), y[i], tolerance)) return false;
        }
        return true;
    }

    private static boolean close(double prediction, double target, double tolerance) {
        double error = Math.abs(prediction - target);
        return Double.isFinite(error) && error <= tolerance * Math.abs(target) + 32 * Math.ulp(target);
    }

    private boolean done() {
        return used >= limit || bestLoss == 0 || (used % 32 == 0 && deadline.stopRequested());
    }

    private void run() {
        if (limit == 0 || scale == 0 || !Double.isFinite(scale) || deadline.stopRequested()) return;
        seed();
        if (done() || bank.isEmpty() || pairs.isEmpty()) return;
        prioritize();
        if (plan.uses(RECURSIVE_SPLIT)) index();
        int[] cursor = new int[3];
        var router = new CompositionScheduler(plan.uses(ADAPTIVE_ALLOCATION), 3);
        while (!done()) {
            int branch = router.next();
            if (branch < 0) break;
            blockLoss = Double.POSITIVE_INFINITY;
            boolean live = true;
            for (int j = 0; j < BLOCK && live && !done(); j++) {
                int i = cursor[branch]++;
                live = switch (branch) {
                    case 0 -> forward(i);
                    case 1 -> reuse(i);
                    default -> inverse(i);
                };
            }
            router.observe(branch, blockLoss, !live);
        }
    }

    private void seed() {
        seedAxes();
        if (!seedPairs() || !plan.uses(SHARED_TERMS)) return;
        var roots = List.copyOf(bank);
        for (Term t : roots) {
            if (t.formula.boundedOperationCount() == 0) continue;
            if (done() || bank.size() >= BANK) return;
            if (!shared.contains(t)) shared.add(t);
            for (var op : functions) add(t.formula.unary(op));
        }
    }

    private void seedAxes() {
        for (int i = 0; i < x[0].length && !done(); i++) {
            var axis = add(ScientificFormula.input(i));
            if (axis != null) axes.add(axis);
        }
        add(literal(1));
        for (Term a : axes) {
            for (var op : functions) add(a.formula.unary(op));
            if (pairs.contains(MULTIPLY)) add(a.formula.multiply(a.formula));
            if (pairs.contains(DIVIDE)) add(literal(1).divide(a.formula));
            if (pairs.contains(ADD)) add(literal(1).add(a.formula));
            if (pairs.contains(SUBTRACT)) {
                add(literal(1).subtract(a.formula));
                add(a.formula.subtract(literal(1)));
                add(literal(0).subtract(a.formula));
            }
        }
    }

    private boolean seedPairs() {
        for (var op : pairs) {
            for (int i = 0; i < axes.size(); i++) {
                for (int j = 0; j < axes.size(); j++) {
                    if (done() || bank.size() >= BANK) return false;
                    if (i == j || i > j && (op == ADD || op == MULTIPLY)) continue;
                    Term t = add(axes.get(i).formula.binary(op, axes.get(j).formula));
                    if (t != null) shared.add(t);
                }
            }
        }
        return true;
    }

    private Term add(ScientificFormula formula) {
        if (done() || bank.size() >= BANK || !permitted(formula)) return null;
        used++;
        double[] values = new double[y.length];
        for (int i = 0; i < y.length; i++) {
            values[i] = formula.applyAsDouble(x[i]);
            if (!Double.isFinite(values[i])) return null;
        }
        double loss = loss(values);
        update(formula, loss);
        double prior = plan.uses(LEARNED_ORDER) ? plan.prior().score(formula) : 0;
        var term = new Term(formula, values, loss, prior);
        bank.add(term);
        return term;
    }

    private boolean permitted(ScientificFormula f) {
        return f.depth() <= maxDepth && f.boundedOperationCount() * 2 + 1 <= maxNodes && language.allows(f);
    }

    private void prioritize() {
        var scored = new ArrayList<CompositionBeam.Entry>();
        Map<ScientificFormula, Term> byFormula = new IdentityHashMap<>();
        for (var t : bank) {
            byFormula.put(t.formula, t);
            scored.add(new CompositionBeam.Entry(t.formula, t.loss / (1 + t.priority)));
        }
        var beam = CompositionBeam.select(scored, width, plan.uses(DIVERSE_BEAM));
        for (var e : beam) parents.add(byFormula.get(e.formula()));
        if (plan.uses(LEARNED_ORDER)) {
            var order = Comparator.comparingDouble(Term::priority).reversed();
            bank.sort(order);
            shared.sort(order);
        }
    }

    private double loss(double[] values) {
        double sum = 0;
        for (int i = 0; i < y.length; i++) {
            double diff = (values[i] - y[i]) / scale;
            sum = Math.fma(diff, diff, sum);
        }
        return Double.isFinite(sum) ? sum / y.length : Double.POSITIVE_INFINITY;
    }

    private void update(ScientificFormula formula, double loss) {
        blockLoss = Math.min(blockLoss, loss);
        if (loss < bestLoss && permitted(formula)) {
            best = formula;
            bestLoss = loss;
        }
    }

    private void consider(double[] vector, Supplier<ScientificFormula> build) {
        used++;
        double value = loss(vector);
        blockLoss = Math.min(blockLoss, value);
        if (value < bestLoss) update(build.get(), value);
    }

    private boolean forward(int index) {
        int position = index / pairs.size();
        int parent = position % parents.size();
        int partner = position / parents.size();
        int group = partner / bank.size();
        Term left = parents.get(parent), right = bank.get(partner % bank.size());
        var op = pairs.get(index % pairs.size());
        if (group == 0) {
            for (int i = 0; i < y.length; i++) buffer[i] = op.evaluate(left.vector[i], right.vector[i]);
            consider(buffer, () -> left.formula.binary(op, right.formula));
        } else {
            int k = (group - 1) / pairs.size();
            if (k >= bank.size()) return false;
            Term third = bank.get(k);
            var inner = pairs.get((group - 1) % pairs.size());
            for (int i = 0; i < y.length; i++) {
                buffer[i] = op.evaluate(left.vector[i], inner.evaluate(right.vector[i], third.vector[i]));
            }
            consider(buffer, () -> left.formula.binary(op, right.formula.binary(inner, third.formula)));
        }
        return true;
    }

    /** Compose f(u) with g(u op x) using the very same inner tree, including non-axis u. */
    private boolean reuse(int index) {
        if (!plan.uses(SHARED_TERMS) || functions.isEmpty() || shared.isEmpty()) return false;
        int n = functions.size(), k = pairs.size();
        var outer = pairs.get(index % k);
        index /= k;
        var f = functions.get(index % n);
        index /= n;
        var g = functions.get(index % n);
        index /= n;
        Term axis = axes.get(index % axes.size());
        index /= axes.size();
        Term u = shared.get(index % shared.size());
        index /= shared.size();
        if (index >= k) return false;
        var inner = pairs.get((index + pairs.indexOf(MULTIPLY) + k) % k);
        for (int i = 0; i < y.length; i++) {
            double v = u.vector[i];
            double nested = g.evaluate(inner.evaluate(axis.vector[i], v), 0);
            buffer[i] = outer.evaluate(f.evaluate(v, 0), nested);
            if (!Double.isFinite(buffer[i])) break;
        }
        consider(buffer, () -> u.formula.unary(f).binary(outer,
                axis.formula.binary(inner, u.formula).unary(g)));
        return true;
    }

    private void index() {
        for (int i = 1; i < y.length; i++) if (Math.abs(y[i]) > Math.abs(y[anchor])) anchor = i;
        sorted = bank.toArray(Term[]::new);
        Arrays.sort(sorted, Comparator.comparingDouble(t -> t.vector[anchor]));
        targets.add(new Target(y, java.util.function.UnaryOperator.identity()));
        if (functions.contains(EXP)) inverseFunction(EXP, LOG);
        if (functions.contains(LOG)) inverseFunction(LOG, EXP);
        if (functions.contains(SQRT)) inverseFunction(SQRT, MULTIPLY);
    }

    private void inverseFunction(ScientificFormula.Op outer, ScientificFormula.Op inverse) {
        var result = new double[y.length];
        for (int i = 0; i < y.length; i++) {
            if (outer == SQRT && y[i] < 0) return;
            result[i] = inverse.evaluate(y[i], y[i]);
            if (!Double.isFinite(result[i])) return;
        }
        targets.add(new Target(result, f -> f.unary(outer)));
    }

    /** Peel one known term at a time. Look up a possible terminal by value, then
     * evaluate the entire reconstructed tree on the original fitting response. */
    private boolean inverse(int index) {
        if (!plan.uses(RECURSIVE_SPLIT)) return false;
        int perTarget = pairs.size() * bank.size();
        int group = index / perTarget;
        if (group >= targets.size()) return false;
        var task = targets.get(group);
        var op = pairs.get(index % pairs.size());
        var known = bank.get((index / pairs.size()) % bank.size());
        split(task, known, op, group == 0 ? 2 : 1);
        return true;
    }

    private void split(Target target, Term known, ScientificFormula.Op op, int depth) {
        if (done()) return;
        used++;
        for (int i = 0; i < y.length; i++) {
            double t = target.values[i], v = known.vector[i];
            residual[i] = switch (op) {
                case ADD -> t - v;
                case SUBTRACT -> v - t;
                case MULTIPLY -> t / v;
                case DIVIDE -> v / t;
                default -> throw new AssertionError(op);
            };
            if (!Double.isFinite(residual[i])) return;
        }
        probe(target, known, op);
        if (depth > 1 && targets.size() < width + 4 && parents.contains(known)) {
            targets.add(new Target(residual.clone(),
                    rest -> target.restore.apply(known.formula.binary(op, rest))));
        }
    }

    private void probe(Target target, Term known, ScientificFormula.Op op) {
        double key = residual[anchor];
        double tolerance = 1e-8 * Math.max(1, Math.abs(key));
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid].vector[anchor] < key - tolerance) lo = mid + 1;
            else hi = mid;
        }
        for (int j = lo; j < sorted.length && !done() && j < lo + 12; j++) {
            var match = sorted[j];
            if (match.vector[anchor] > key + tolerance) return;
            double near = 0;
            for (int i = 0; i < y.length; i++) {
                double d = (residual[i] - match.vector[i]) / Math.max(1, Math.abs(residual[i]));
                near = Math.max(near, Math.abs(d));
                if (near > 1e-6) break;
            }
            if (near > 1e-6) continue;
            var formula = target.restore.apply(known.formula.binary(op, match.formula));
            if (!permitted(formula)) continue;
            for (int i = 0; i < y.length; i++) buffer[i] = formula.applyAsDouble(x[i]);
            consider(buffer, () -> formula);
        }
    }
}
