package de.regelsuche.math.algorithms.scientific;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Invocation-local, synchronous attribution. Only the result entries escape the search.
 * CPU is exclusive of nested measured stages, on the calling thread only. Shared work such
 * as holdout ranking is timed separately, never prorated by candidate count.
 */
public final class SearchCosts implements AutoCloseable {
    /**
     * Counts observable boundary events, not internal iterations. Generated counts emitted
     * candidates (provider proposals before filtering), admitted counts candidates presented
     * to validation, validated counts finite ranked results. A generator that validates
     * internally only exposes its successful outputs. A winner contributed to the selection.
     * CPU is in nanoseconds or -1 if unavailable. Entries need not cover all invocation work.
     */
    public record Entry(String procedure, long calls, long generated, long admitted,
                        long validated, boolean winner, long cpuNanos) {}

    private static final class Totals {
        long calls, generated, admitted, validated, cpuNanos;
        boolean winner;

        Entry snapshot(String name) {
            return new Entry(name, calls, generated, admitted, validated, winner, calls == 0 ? -1 : cpuNanos);
        }
    }

    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
    private static final ThreadLocal<SearchCosts> CURRENT = new ThreadLocal<>();
    private final SearchCosts previous = CURRENT.get();
    private final ThreadMXBean clock;
    private final Map<String, Totals> stages = new LinkedHashMap<>();
    private final Map<EquationCandidateProvider, String> providers = new IdentityHashMap<>();
    private final Map<EquationModel, Totals> origins = new IdentityHashMap<>();
    private Totals active;
    private long started;

    private SearchCosts() {
        var bean = THREADS;
        clock = bean.isCurrentThreadCpuTimeSupported() && bean.isThreadCpuTimeEnabled() ? bean : null;
        if (previous != null) previous.pause();
        CURRENT.set(this);
    }

    static SearchCosts open() { return new SearchCosts(); }

    @Override public void close() {
        if (CURRENT.get() != this) throw new IllegalStateException("cost scopes must close in reverse order");
        origins.clear();
        providers.clear();
        if (previous == null) CURRENT.remove();
        else {
            CURRENT.set(previous);
            previous.resume();
        }
    }

    List<Entry> entries() {
        return stages.entrySet().stream().map(e -> e.getValue().snapshot(e.getKey())).toList();
    }

    static List<Entry> snapshot() {
        var scope = CURRENT.get();
        return scope == null ? List.of() : scope.entries();
    }

    private Totals totals(String name) { return stages.computeIfAbsent(name, ignored -> new Totals()); }

    private void pause() {
        if (active == null || active.cpuNanos < 0) return;
        long end = clock == null ? -1 : clock.getCurrentThreadCpuTime();
        if (started < 0 || end < started) active.cpuNanos = -1;
        else active.cpuNanos += end - started;
    }

    private void resume() {
        if (active != null) started = clock == null ? -1 : clock.getCurrentThreadCpuTime();
    }

    static <T> T measure(SearchCapability capability, Supplier<T> action) {
        return measure(capability.name(), action);
    }

    static <T> T measure(String procedure, Supplier<T> action) {
        var scope = CURRENT.get();
        if (scope == null) return action.get();
        var parent = scope.active;
        scope.pause();
        scope.active = scope.totals(procedure);
        scope.active.calls++;
        scope.resume();
        try {
            return action.get();
        } finally {
            scope.pause();
            scope.active = parent;
            scope.resume();
        }
    }

    static void generated(SearchCapability capability, long count) { generated(capability.name(), count); }
    static void admitted(SearchCapability capability, long count) { admitted(capability.name(), count); }
    static void validated(SearchCapability capability, long count) { validated(capability.name(), count); }
    static void winner(SearchCapability capability) { winner(capability.name()); }

    static void generated(String name, long count) {
        var scope = CURRENT.get();
        if (scope != null) scope.totals(name).generated += count;
    }

    static void admitted(String name, long count) {
        var scope = CURRENT.get();
        if (scope != null) scope.totals(name).admitted += count;
    }

    static void validated(String name, long count) {
        var scope = CURRENT.get();
        if (scope != null) scope.totals(name).validated += count;
    }

    static void winner(String name) {
        var scope = CURRENT.get();
        if (scope != null) scope.totals(name).winner = true;
    }

    static EquationCandidateProvider register(SearchCapability capability, EquationCandidateProvider provider) {
        var scope = CURRENT.get();
        if (scope != null) scope.providers.put(provider, capability.name());
        return provider;
    }

    static String provider(EquationCandidateProvider provider, String id) {
        var scope = CURRENT.get();
        String name = scope == null ? null : scope.providers.get(provider);
        return name != null ? name : "provider:" + id;
    }

    static List<EquationModel> generate(SearchCapability capability, Supplier<List<EquationModel>> action) {
        return generate(capability.name(), action);
    }

    static List<EquationModel> generate(String procedure, Supplier<List<EquationModel>> action) {
        var models = measure(procedure, action);
        emitted(procedure, models);
        return models;
    }

    static void emitted(String procedure, List<EquationModel> models) {
        var scope = CURRENT.get();
        if (scope == null || models.isEmpty()) return;
        var source = scope.totals(procedure);
        source.generated += models.size();
        for (var model : models) scope.origins.put(model, source);
    }

    /** Attach a provider proposal only after population trimming, so rejected trees can be collected. */
    static void associate(String procedure, EquationModel model) {
        var scope = CURRENT.get();
        if (scope != null) scope.origins.put(model, scope.totals(procedure));
    }

    static void validation(List<EquationModel> candidates, List<RankedEquation> ranked) {
        var scope = CURRENT.get();
        if (scope == null) return;
        for (var model : candidates) {
            var origin = scope.origins.get(model);
            if (origin != null) origin.admitted++;
        }
        for (var entry : ranked) {
            var origin = scope.origins.get(entry.model());
            if (origin != null) origin.validated++;
        }
    }

    /** Successful variants emitted by a selector that performs its own holdout validation. */
    static void ranked(SearchCapability capability, RankedEquation entry) {
        var scope = CURRENT.get();
        if (scope == null) return;
        var origin = scope.totals(capability.name());
        origin.generated++;
        origin.admitted++;
        origin.validated++;
        scope.origins.put(entry.model(), origin);
    }

    static void additions(SearchCapability capability, List<RankedEquation> before, List<RankedEquation> after) {
        if (CURRENT.get() == null || before == after) return;
        var seen = new IdentityHashMap<RankedEquation, Boolean>();
        for (var entry : before) seen.put(entry, Boolean.TRUE);
        for (var entry : after) {
            if (!seen.containsKey(entry)) ranked(capability, entry);
        }
    }

    static void winner(RankedEquation entry) {
        var scope = CURRENT.get();
        if (scope == null) return;
        var origin = scope.origins.get(entry.model());
        if (origin != null) origin.winner = true;
    }
}
