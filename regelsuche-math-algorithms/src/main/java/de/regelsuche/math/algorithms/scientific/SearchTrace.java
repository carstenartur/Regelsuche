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
    private final List<SearchResources.Usage> usage = new ArrayList<>();

    /** Sampled before the breakpoint callback, one snapshot per event. */
    public SearchResources.Usage usage(long step) {
        return usage.get(Math.toIntExact(step-1));
    }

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

    private static Object key(ScientificFormula f) {
        if (f.portableTree().isEmpty()) return f;
        return f.depth() > 64 || f.boundedOperationCount() > 1024 ? SharedFormula.compile(f).slots() : f.tree();
    }

    /** Register a reference without feeding it into search. */
    public int watch(ScientificFormula formula) {
        Object key = key(formula);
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
        var id = ids.get(key(f));
        return new Witness(FormulaError.measure(f.portableTree().isPresent() ? f.shared() : f, x, y, v -> v).rmse(), FormulaTreeOps.nodes(f.tree()),
                reason == null ? "ACCEPTABLE" : reason, id == null ? List.of() : history(id));
    }

    /** One disposition per admission, including duplicates. Winner links are local to each fit. */
    public record Decision(Event admission, Event disposition, int winner, double excessRmse, int excessOperations) {}

    public List<Decision> decisions() {
        var queue = new java.util.ArrayDeque<Event>();
        var result = new ArrayList<Decision>();
        var batch = new ArrayList<Event>();
        for (var event : events) {
            if (!event.stage.startsWith("flow/")) continue;
            switch (event.reason) {
                case "ADMITTED" -> queue.add(event);
                case "SELECTED", "TIE_BREAK", "HIGHER_RMSE" -> {
                    batch.add(event);
                    if (batch.size() == queue.size()) {
                        finish(queue, batch, result);
                        batch.clear();
                    }
                }
                default -> { }
            }
        }
        if (!queue.isEmpty() || !batch.isEmpty()) throw new IllegalStateException("Incomplete flow");
        return List.copyOf(result);
    }

    private void finish(java.util.Queue<Event> queue, List<Event> batch, List<Decision> result) {
        var winner = batch.stream().filter(e -> e.reason.equals("SELECTED")).findFirst().orElseThrow();
        var cost = formula(winner.id).exactOperationCount();
        for (var e : batch) {
            var a = queue.remove();
            int difference = formula(e.id).exactOperationCount().subtract(cost)
                    .max(java.math.BigInteger.valueOf(Integer.MIN_VALUE))
                    .min(java.math.BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
            double gap = e.score - winner.score;
            String reason = e == winner ? "SELECTED" : gap > 0 ? "HIGHER_RMSE" : "TIE_BREAK";
            if (a.id != e.id || a.score != e.score || !a.stage.equals(e.stage) || e.parent != winner.id
                    || !reason.equals(e.reason) || gap < 0 || (gap == 0 && difference < 0))
                throw new IllegalStateException("Inconsistent choice at step " + e.step);
            result.add(new Decision(a, e, winner.id, gap, difference));
        }
    }

    /** Compare against a supplied candidate without adding it. A gate is counterfactual,
     * whereas the event list only reports observed decisions for this exact structure. */
    public record Diagnosis(Witness witness, String sharedGate, double excessRmse, List<Event> observations) {
        public Diagnosis { observations = List.copyOf(observations); }
    }

    public Diagnosis diagnose(ScientificFormula f, FormulaLanguage language, FormulaLeaders archive,
                              double[][] x, double[] y) {
        return diagnose(f, language, archive, x, y, Integer.MAX_VALUE);
    }

    /** Evaluate eligibility for an explicit offer under the plan's operator and size constraints. */
    public Diagnosis diagnose(ScientificFormula f, SearchFlow flow, FormulaLeaders archive, double[][] x, double[] y) {
        return diagnose(f, flow.language(), archive, x, y, flow.operationLimit());
    }

    private Diagnosis diagnose(ScientificFormula f, FormulaLanguage language, FormulaLeaders archive,
                               double[][] x, double[] y, int limit) {
        var witness = examine(f, x, y);
        var best = archive.bestOn(x, y, v -> v).orElseThrow();
        String gate;
        if (!language.allows(f)) gate = "GRAMMAR";
        else if (f.portableTree().isEmpty()) gate = "OPAQUE";
        else {
            var shared = f.shared();
            var box = ExactReplay.bounds(x);
            if (shared.directOperationCount() > limit) gate = "OPERATION_LIMIT";
            else gate = new GroupedFormulaSearch.Domain(box.lo(), box.hi()).accepts(shared, limit) ? "ACCEPTABLE" : "DOMAIN";
        }
        int id = ids.getOrDefault(key(f), 0);
        var observations = witness.history.stream().filter(e -> e.id == id && !e.reason.equals("WATCH")).toList();
        return new Diagnosis(witness, gate, witness.rmse - best.rmse(), observations);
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
        trace.usage.add(SearchResources.usage());
        if (trace.condition.test(e)) trace.breakpoint.accept(trace.events());
    }
}
