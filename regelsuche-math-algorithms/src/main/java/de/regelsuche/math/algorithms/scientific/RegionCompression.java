package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import de.regelsuche.math.algorithms.scientific.SearchFlow.Operation;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/** Exact on supplied observations only. Never use targets to simplify a predictor. */
final class RegionCompression {
    private final Sample data;
    private final FormulaLanguage language;
    private final int limit;
    private final EnumSet<Operation> enabled = EnumSet.noneOf(Operation.class);
    private final Map<Integer, TreeSet<Double>> cuts = new HashMap<>();
    private ScientificFormula source;
    private ScientificFormula accepted;
    private EquationSearchDeadline clock;
    private double[] values;

    RegionCompression(Sample data, FormulaLanguage language, int limit) {
        this.data = data;
        this.language = language;
        this.limit = limit;
    }

    record State(java.util.Set<Operation> enabled, ScientificFormula source, ScientificFormula accepted) {
        State { enabled = java.util.Set.copyOf(enabled); }
    }

    State snapshot() { return new State(enabled, source, accepted); }

    void resume(State state) {
        enabled.addAll(state.enabled);
        source = state.source;
        accepted = state.accepted;
    }

    void run(Operation op, EquationSearchDeadline deadline, FormulaLeaders.Entry best,
             BiConsumer<String, ScientificFormula> retain) {
        String stage = "compress/" + op.name().toLowerCase(java.util.Locale.ROOT);
        clock = deadline;
        if (accepted != best.formula()) {
            source = accepted = best.formula();
            enabled.clear();
        }
        enabled.add(op);
        if (source.portableTree().isEmpty()) {
            SearchTrace.record(stage, "UNSUPPORTED", source, Double.NaN);
            return;
        }
        values = Arrays.stream(data.x()).mapToDouble(source::applyAsDouble).toArray();
        int[] rows = IntStream.range(0, values.length).toArray();
        cuts.clear();
        var proposal = rewrite(source, rows);
        if (enabled.contains(Operation.MERGE)) {
            for (int j = 0; j < data.x()[0].length && !clock.stopRequested(); j++) {
                var alternative = coalesce(rows, j, proposal.boundedOperationCount());
                if (alternative != null && alternative.compareSize(proposal) < 0
                        && rejection(alternative, rows) == null) proposal = alternative;
            }
        }
        if (clock.stopRequested()) {
            SearchTrace.record(stage, "BUDGET", source, Double.NaN);
            return;
        }
        String reason = rejection(proposal, rows);
        if (reason != null) {
            double score = reason.equals("HIGHER_DIRECT_COST") ? proposal.shared().directOperationCount() : Double.NaN;
            SearchTrace.record(stage, reason, proposal, score, accepted);
            return;
        }
        proposal = proposal.shared();
        if (proposal.compareSize(accepted) >= 0) {
            SearchTrace.record(stage, "NO_REDUCTION", proposal, proposal.boundedOperationCount(), source);
            return;
        }
        SearchTrace.record(stage, "BIT_EXACT", proposal, accepted.boundedOperationCount() - proposal.boundedOperationCount(), accepted);
        accepted = proposal;
        retain.accept(stage, proposal);
    }

    private String rejection(ScientificFormula f, int[] rows) {
        if (!language.allows(f)) return "GRAMMAR";
        var shared = f.shared();
        if (shared.directOperationCount() > limit) return "OPERATION_LIMIT";
        if (shared.directOperationCount() > accepted.directOperationCount()) return "HIGHER_DIRECT_COST";
        if (!data.domain().accepts(shared, limit)) return "DOMAIN";
        return matches(shared, rows) ? null : "PREDICTION_CHANGED";
    }

    private boolean matches(ScientificFormula f, int[] rows) {
        for (int i : rows) if (!same(f.applyAsDouble(data.x()[i]), values[i])) return false;
        return true;
    }

    private static boolean same(double a, double b) {
        return Double.doubleToRawLongBits(a) == Double.doubleToRawLongBits(b);
    }

    private record Visit(ScientificFormula formula, int[] rows) {}
    private record Join(int axis, double threshold, int[] low, int[] high) {}

    private ScientificFormula rewrite(ScientificFormula original, int[] rows) {
        var todo = new java.util.ArrayDeque<Object>();
        var done = new java.util.ArrayDeque<ScientificFormula>();
        todo.push(new Visit(original,rows));
        while (!todo.isEmpty()) {
            if (clock.stopRequested()) return original;
            var step = todo.pop();
            if (step instanceof Join task) {
                var b = done.pop();
                var a = done.pop();
                done.push(combine(task,a,b));
                continue;
            }
            visit((Visit)step,todo,done);
        }
        return done.pop();
    }

    private ScientificFormula combine(Join task, ScientificFormula a, ScientificFormula b) {
        if (enabled.contains(Operation.MERGE) && matches(a,task.high)) return a;
        if (enabled.contains(Operation.MERGE) && matches(b,task.low)) return b;
        double lo = Arrays.stream(task.low).mapToDouble(i -> data.x()[i][task.axis]).max().orElseThrow();
        double hi = Arrays.stream(task.high).mapToDouble(i -> data.x()[i][task.axis]).min().orElseThrow();
        return join(task.axis,lo,hi,task.threshold,a,b);
    }

    private void visit(Visit visit, java.util.Deque<Object> todo, java.util.Deque<ScientificFormula> done) {
        var f = visit.formula;
        int[] group = visit.rows;
        if (group.length == 0 || f.boundedOperationCount() == 0) { done.push(f); return; }
        if (enabled.contains(Operation.MERGE) && constant(group)) {
            done.push(ScientificFormula.literal(values[group[0]]));
            return;
        }
        if (enabled.contains(Operation.LOCAL)) {
            var line = affine(group);
            if (line != null && line.compareSize(f) < 0) { done.push(line); return; }
        }
        var split = f.split;
        if (split == null || !(split.input().tree() instanceof VariableExpr v)
                || !(split.boundary().tree() instanceof FunctionExpr t) || !ScientificFormula.isLiteral(t)) {
            done.push(f);
            return;
        }
        int j = Integer.parseInt(v.name().substring(1));
        double threshold = ScientificFormula.literalValue(t);
        int[] low = Arrays.stream(group).filter(i -> data.x()[i][j] <= threshold).toArray();
        int[] high = Arrays.stream(group).filter(i -> data.x()[i][j] > threshold).toArray();
        if (low.length == 0 || high.length == 0) {
            if (enabled.contains(Operation.MERGE)) todo.push(new Visit(low.length==0 ? split.high() : split.low(),group));
            else done.push(f);
        } else {
            todo.push(new Join(j,threshold,low,high));
            todo.push(new Visit(split.high(),high));
            todo.push(new Visit(split.low(),low));
        }
    }

    private boolean constant(int[] rows) {
        for (int i : rows) if (!same(values[i], values[rows[0]])) return false;
        return true;
    }

    /** Reuse one selector for overlapping empty gaps. A strict interior cut needs only one sign. */
    private ScientificFormula join(int axis, double lo, double hi, double threshold,
                                   ScientificFormula a, ScientificFormula b) {
        var x = ScientificFormula.input(axis);
        if (enabled.contains(Operation.SHARE)) {
            var pool = cuts.computeIfAbsent(axis, ignored -> new TreeSet<>());
            var known = pool.higher(lo);
            if (known != null && known < hi) threshold = known;
            if (lo < threshold && threshold < hi) {
                pool.add(threshold);
                var half = ScientificFormula.literal(0.5);
                var side = x.subtract(ScientificFormula.literal(threshold)).sign().multiply(half);
                return half.subtract(side).multiply(a).add(half.add(side).multiply(b));
            }
        }
        return ScientificFormula.split(x, ScientificFormula.literal(threshold), a, b);
    }

    /** Adjacent equal plateaus can span unrelated branches of the original tree. */
    private ScientificFormula coalesce(int[] rows, int j, int ceiling) {
        Integer[] order = Arrays.stream(rows).boxed().sorted(Comparator.comparingDouble(i -> data.x()[i][j]))
                .toArray(Integer[]::new);
        int[] starts = new int[order.length];
        int count = 1;
        for (int k = 1; k < order.length; k++) {
            int l = order[k - 1], r = order[k];
            if (same(values[l], values[r])) continue;
            if (data.x()[l][j] == data.x()[r][j]) return null;
            starts[count++] = k;
        }
        if ((count - 1) * (enabled.contains(Operation.SHARE) ? 11 : 15) >= ceiling) return null;
        return plateaus(order, starts, j, 0, count);
    }

    private ScientificFormula plateaus(Integer[] order, int[] starts, int j, int first, int end) {
        if (end == first + 1) return ScientificFormula.literal(values[order[starts[first]]]);
        int mid = (first + end) / 2;
        double lo = data.x()[order[starts[mid] - 1]][j], hi = data.x()[order[starts[mid]]][j];
        double t = 0.5 * lo + 0.5 * hi;
        return join(j, lo, hi, lo <= t && t < hi ? t : lo,
                plateaus(order, starts, j, first, mid), plateaus(order, starts, j, mid, end));
    }

    /** Search both anchored and intercept forms. Rounding can distinguish them. */
    private ScientificFormula affine(int[] rows) {
        ScientificFormula best = null;
        for (int j = 0; j < data.x()[0].length && !clock.stopRequested(); j++) {
            int lo = rows[0], hi = rows[0];
            for (int i : rows) {
                if (data.x()[i][j] < data.x()[lo][j]) lo = i;
                if (data.x()[i][j] > data.x()[hi][j]) hi = i;
            }
            double a = data.x()[lo][j], b = data.x()[hi][j];
            if (!(a < b)) continue;
            double m = (values[hi] - values[lo]) / (b - a);
            if (!Double.isFinite(m)) continue;
            var x = ScientificFormula.input(j);
            var slope = ScientificFormula.literal(m);
            double c = values[lo] - a * m;
            if (Double.isFinite(c)) {
                var f = m == 1 ? x : x.multiply(slope);
                if (c != 0) f = f.add(ScientificFormula.literal(c));
                if (matches(f, rows) && language.allows(f) && (best == null || f.boundedOperationCount() < best.boundedOperationCount()))
                    best = f;
            }
            if (best == null) {
                var f = x.subtract(ScientificFormula.literal(a)).multiply(slope).add(ScientificFormula.literal(values[lo]));
                if (matches(f, rows) && language.allows(f)) best = f;
            }
        }
        return best;
    }
}
