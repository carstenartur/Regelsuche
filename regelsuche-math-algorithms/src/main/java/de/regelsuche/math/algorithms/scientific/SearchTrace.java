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
