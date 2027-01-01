package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Opt-in, single-threaded search debugger. A trace owns the retained formulas,
 * never the observations. Portable trees include literal values in
 * their identity. Opaque predictors use instance identity to replay their own
 * evaluators. IDs start at one and are local to this trace. Zero denotes an absent formula or parent.
 * A NaN score means the decision had no numerical score.
 */
public final class SearchTrace {
    public record Event(long step, String stage, String reason, int id, int parent, double score) {}

    private static final ScopedValue<SearchTrace> ACTIVE = ScopedValue.newInstance();
    private final Map<Object, Integer> ids = new HashMap<>();
    private final List<ScientificFormula> formulas = new ArrayList<>();
    private final List<Event> events = new ArrayList<>();
    private Predicate<Event> condition = e -> false;
    private Consumer<List<Event>> breakpoint;

    /** Execute with this recorder. Nested scopes restore the outer trace even after exceptions. */
    public <T> T run(Supplier<T> operation) {
        return ScopedValue.where(ACTIVE, this).call(operation::get);
    }

    /** Called synchronously with an immutable prefix before the next decision. */
    public void breakAt(Predicate<Event> condition, Consumer<List<Event>> breakpoint) {
        this.condition = Objects.requireNonNull(condition);
        this.breakpoint = Objects.requireNonNull(breakpoint);
    }

    /** Register a reference without feeding it into search. */
    public int watch(ScientificFormula formula) {
        Object key = formula.portableTree().isPresent() ? formula.tree() : formula;
        return ids.computeIfAbsent(key, ignored -> {
            formulas.add(formula);
            return formulas.size();
        });
    }

    public List<Event> events() { return List.copyOf(events); }

    /** Include transformations for which the watched formula was the parent. */
    public List<Event> history(int id) {
        Objects.checkIndex(id - 1, formulas.size());
        return events.stream().filter(e -> e.id == id || e.parent == id).toList();
    }

    public ScientificFormula formula(int id) { return formulas.get(id - 1); }
    public double replay(int id, double... row) { return formula(id).applyAsDouble(row); }

    /** Compare a supplied witness after the search without changing either the trace or the archive.
     * The caller supplies the original, fully labelled observations in fitting units. The gate
     * is the one used by the adaptive and term stages. It is not a global grammar restriction.
     * Empty history means no matching trace ID, not algebraic inequivalence. */
    public record Witness(double rmse, int nodes, String gate, List<Event> history) {
        public Witness {
            history = List.copyOf(history);
        }
    }

    public Witness examine(ScientificFormula f, double[][] x, double[] y) {
        if (x.length == 0 || x.length != y.length) throw new IllegalArgumentException("Expected paired rows");
        for (int i = 0; i < x.length; i++) {
            if (x[i].length != x[0].length || !Double.isFinite(y[i])) throw new IllegalArgumentException("Invalid row");
        }
        var box = ExactReplay.bounds(x);
        var domain = new GroupedFormulaSearch.Domain(box.lo(), box.hi());
        var reason = domain.rejection(f);
        var id = ids.get(f.portableTree().isPresent() ? f.tree() : f);
        return new Witness(FormulaError.measure(f, x, y, v -> v).rmse(), FormulaTreeOps.nodes(f.tree()),
                reason == null ? "ACCEPTABLE" : reason, id == null ? List.of() : history(id));
    }

    static boolean active() { return ACTIVE.isBound(); }

    static void record(String stage, String reason, ScientificFormula f, double score) {
        record(stage, reason, f, score, null);
    }

    static void record(String stage, String reason, ScientificFormula f, double score, ScientificFormula parent) {
        if (!active()) return;
        var trace = ACTIVE.get();
        var e = new Event(trace.events.size() + 1L, stage, reason, f == null ? 0 : trace.watch(f),
                parent == null ? 0 : trace.watch(parent), score);
        trace.events.add(e);
        if (trace.condition.test(e)) trace.breakpoint.accept(trace.events());
    }
}
