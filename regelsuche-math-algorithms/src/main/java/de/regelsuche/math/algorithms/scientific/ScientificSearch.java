package de.regelsuche.math.algorithms.scientific;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** Immutable configuration for one or more independent searches or stored-formula replays. */
public final class ScientificSearch {
    private final Map<SearchCapability, ActivationMode> modes;
    private final FormulaLanguage language;
    private final CompositionPlan composition;
    private final GraphPlan graph;
    private final boolean positive;
    private final EquationSearchOptions template;
    private final SearchBudget budget;
    private final List<Supplier<? extends EquationCandidateProvider>> providers;
    private final List<RecoveryAlternatives.TinyTerm> terms;

    private ScientificSearch(Builder b) {
        composition = b.composition;
        graph = b.graph;
        modes = Collections.unmodifiableMap(new EnumMap<>(b.modes));
        language = new FormulaLanguage(b.allowed, b.preferred, b.constants);
        positive = b.positive;
        template = b.template;
        budget = new SearchBudget(Optional.ofNullable(b.cpu), b.scope, Optional.ofNullable(b.wall), b.work);
        providers = List.copyOf(b.providers);
        terms = List.copyOf(b.terms);
    }

    private ScientificSearch(ScientificSearch source, EquationCandidateWorkBudget work, GraphPlan plan) {
        composition = source.composition;
        graph = plan;
        modes = source.modes;
        language = source.language;
        positive = source.positive;
        template = source.template;
        var time = source.budget;
        budget = new SearchBudget(time.cpu(), time.scope(), time.wall(), work);
        providers = source.providers;
        terms = source.terms;
    }

    ScientificSearch withWork(EquationCandidateWorkBudget work) {
        return budget.work().equals(work) ? this : new ScientificSearch(this, work, graph);
    }

    ScientificSearch withGraphCapacity(int capacity) {
        if (capacity >= graph.capacity()) return this;
        return new ScientificSearch(this, budget.work(), new GraphPlan(capacity, graph.featureWidth(),
                graph.prior(), graph.neutralStart(), graph.structure()));
    }

    public static Builder builder() { return new Builder(); }
    public Map<SearchCapability, ActivationMode> modes() { return modes; }
    public GraphPlan graph() { return graph; }
    public CompositionPlan composition() { return composition; }
    public FormulaLanguage language() { return language; }
    public SearchBudget budget() { return budget; }

    public static final class Builder {
        private EnumMap<SearchCapability, ActivationMode> modes = new EnumMap<>(SearchProfile.STANDARD.modes());
        private EquationSearchOptions template = EquationSearchOptions.standard();
        private Set<FormulaOperator> allowed = FormulaLanguage.unrestricted().allowedOperators();
        private Set<FormulaOperator> preferred = Set.of();
        private Set<FormulaConstant> constants = FormulaLanguage.unrestricted().allowedConstants();
        private GraphPlan graph = GraphPlan.disabled();
        private CompositionPlan composition = CompositionPlan.disabled();
        private boolean positive;
        private Duration cpu;
        private Duration wall;
        private SearchBudget.CpuScope scope = SearchBudget.CpuScope.CALLING_THREAD;
        private EquationCandidateWorkBudget work = EquationCandidateWorkBudget.from(EquationCandidateBudget.standard());
        private final List<Supplier<? extends EquationCandidateProvider>> providers = new ArrayList<>();
        private List<RecoveryAlternatives.TinyTerm> terms = List.of();

        private Builder() {}

        /** Reset the capability selection and legacy options. Explicit budgets and providers remain. */
        public Builder profile(SearchProfile profile) {
            modes = new EnumMap<>(profile.modes());
            template = EquationSearchOptions.standard();
            return this;
        }

        /** Import legacy settings, including transfer inputs and non-default forward and recursive budgets. */
        public Builder options(EquationSearchOptions options) {
            template = Objects.requireNonNull(options);
            modes = SearchRegistry.from(options);
            options.recursiveSearch().ifPresent(b -> work = EquationCandidateWorkBudget.from(b));
            return this;
        }

        /** Replace the current family selection. Mandatory validation and the fitting mean always remain. */
        public Builder capabilities(Set<SearchCapability> selected) {
            template = EquationSearchOptions.standard();
            modes.replaceAll((key, mode) -> ActivationMode.DISABLED);
            return enable(selected.toArray(SearchCapability[]::new));
        }

        /** Apply a complete batch atomically. Explicit modes take precedence over implied prerequisites. */
        public Builder overrides(Map<SearchCapability, ActivationMode> values) {
            var batch = new EnumMap<SearchCapability, ActivationMode>(SearchCapability.class);
            values.forEach((key, mode) -> batch.put(key, Objects.requireNonNull(mode)));
            batch.forEach((key, mode) -> set(mode, new SearchCapability[]{key}));
            modes.putAll(batch);
            return this;
        }

        public Builder enable(SearchCapability... values) { return set(ActivationMode.ENABLED, values); }
        public Builder auto(SearchCapability... values) { return set(ActivationMode.AUTO, values); }
        public Builder disable(SearchCapability... values) { return set(ActivationMode.DISABLED, values); }

        private Builder set(ActivationMode mode, SearchCapability[] values) {
            for (var c : values) {
                if (mode != ActivationMode.DISABLED) {
                    for (var dep : SearchRegistry.requires(c)) {
                        if (modes.get(dep) == ActivationMode.DISABLED || mode == ActivationMode.ENABLED) modes.put(dep, mode);
                    }
                }
                modes.put(c, mode);
            }
            return this;
        }

        /** Hard syntax restriction. An empty set allows only inputs and numeric leaves. */
        public Builder allowedOperators(Set<FormulaOperator> values) { allowed = Set.copyOf(values); return this; }
        public Builder allowedOperators(FormulaOperator... values) { return allowedOperators(Set.of(values)); }
        /** Prioritize a bounded pass over this vocabulary without excluding other allowed operators. */
        public Builder preferredOperators(Set<FormulaOperator> values) { preferred = Set.copyOf(values); return this; }
        public Builder preferredOperators(FormulaOperator... values) { return preferredOperators(Set.of(values)); }
        /** Controls named dictionary substitutions, never the numerical fitting of coefficients. */
        public Builder allowedConstants(Set<FormulaConstant> values) { constants = Set.copyOf(values); return this; }
        public Builder allowedConstants(FormulaConstant... values) { return allowedConstants(Set.of(values)); }

        /** Caller guarantee for the full input domain, never inferred from fitting samples. */
        public Builder positiveRealReciprocals(boolean value) { positive = value; return this; }
        /** Optional DAG pass using this search's language, work limits and deadline. */
        public Builder graph(GraphPlan value) { graph = Objects.requireNonNull(value); return this; }
        /** Enable bounded composition in discover and recover. Existing refine calls stay local. */
        public Builder composition(CompositionPlan value) { composition = Objects.requireNonNull(value); return this; }
        public Builder cpuBudget(Duration value) { cpu = Objects.requireNonNull(value); return this; }
        public Builder cpuScope(SearchBudget.CpuScope value) { scope = Objects.requireNonNull(value); return this; }
        public Builder wallBudget(Duration value) { wall = Objects.requireNonNull(value); return this; }
        public Builder workBudget(EquationCandidateWorkBudget value) { work = Objects.requireNonNull(value); return this; }
        /** Supply an existing provider only if it can be reused or the configuration is single-use. */
        public Builder provider(EquationCandidateProvider value) {
            Objects.requireNonNull(value);
            return providerFactory(() -> value);
        }

        public Builder providerFactory(Supplier<? extends EquationCandidateProvider> factory) {
            providers.add(Objects.requireNonNull(factory));
            return this;
        }
        public Builder exponentialTerms(List<RecoveryAlternatives.TinyTerm> values) { terms = List.copyOf(values); return this; }
        public ScientificSearch build() { return new ScientificSearch(this); }
    }

    /** The ranked predictor remains accessible even if its implementation has no portable formula. */
    public record Result(EquationSearchRun run, SearchPlan plan, Optional<FormulaRefinement.Result> refinement,
                         Optional<ScientificFormula> bestFormula, String selectionReason,
                         List<FormulaRefinement.Result> archive, List<SearchCosts.Entry> costs) {
        public FormulaLeaders leaders() { return run.result().leaders(); }

        public Result {
            archive = List.copyOf(archive);
            costs = List.copyOf(costs);
        }

        public Result(EquationSearchRun run, SearchPlan plan, Optional<FormulaRefinement.Result> refinement,
                      Optional<ScientificFormula> bestFormula, String selectionReason,
                      List<FormulaRefinement.Result> archive) {
            this(run, plan, refinement, bestFormula, selectionReason, archive, List.of());
        }
    }

    public Result discover(double[][] x, double[] y) { return discover(x, y, null); }

    public Result discover(double[][] x, double[] y, long[] groups) {
        return discover(x, y, groups, null);
    }

    Result discover(double[][] x, double[] y, long[] groups, EquationSearchDeadline parent) {
        return discover(x, y, groups, parent, false);
    }

    Result discover(double[][] x, double[] y, long[] groups, EquationSearchDeadline parent, boolean fitAll) {
        var deadline = budget.start(parent);
        try (var costs = SearchCosts.open()) {
            List<EquationCandidateProvider> supplied = new ArrayList<>();
            for (var factory : providers) supplied.add(Objects.requireNonNull(factory.get()));
            var result = SearchGrammar.within(language, () ->
                    ScientificEquationSearch.discoverPlanned(x, y, groups, this, supplied, deadline, fitAll));
            // Direct discovery describes all supplied observations. Nested portfolio
            // calls keep their existing proposal and score the entire archive externally.
            if (parent == null && result.leaders().bestKnown().isPresent()) {
                return new Result(result.run(), result.plan(), result.refinement(),
                        result.leaders().bestKnown().map(FormulaLeaders.Entry::formula),
                        "minimum RMSE on supplied observations", result.archive(), costs.entries());
            }
            return new Result(result.run(), result.plan(), result.refinement(), result.bestFormula(),
                    result.selectionReason(), result.archive(), costs.entries());
        }
    }

    /**
     * Run just the optional graph stage within this invocation's budget. Use
     * only fitting data to choose a single formula, then confirm on both held-out
     * folds. An empty proposal leaves an existing portfolio answer unchanged.
     */
    public GraphProposal graphProposal(double[][] x, double[] y) {
        var deadline = budget.start();
        return GraphSearch.propose(this, x, y, deadline);
    }

    /** Postprocess a stored formula without running a discovery algorithm or reading evaluation labels. */
    public FormulaRefinement.Result refine(ScientificFormula original, double[][] x, double[] y) {
        return refine(original, x, y, budget.start());
    }

    /**
     * Replay an existing model and search for a different composition under one deadline.
     * Reserve every fifth observation for confirmation. Never expose a confirmation score
     * to the proposal ordering. Without a composition plan this delegates to refinement.
     */
    public CompositionResult recover(ScientificFormula original, double[][] x, double[] y) {
        var deadline = budget.start();
        if (composition.trials() == 0 || y.length < 10) {
            var refined = refine(original, x, y, deadline);
            return new CompositionResult(refined.selected(), refined, 0, deadline.stopRequested());
        }
        EquationCandidateContext.checkObservations(x, y);
        int count = y.length - y.length / 5;
        double[][] fitX = new double[count][];
        double[] fitY = new double[count];
        for (int i = 0, j = 0; i < y.length; i++) {
            if (i % 5 == 4) continue;
            fitX[j] = x[i];
            fitY[j++] = y[i];
        }
        var refined = refine(original, fitX, fitY, deadline);
        return CompositionSearch.recover(this, refined, fitX, fitY, x, y, deadline);
    }

    private FormulaRefinement.Result refine(ScientificFormula original, double[][] x, double[] y,
                                             EquationSearchDeadline deadline) {
        if (!language.allows(Objects.requireNonNull(original)))
            throw new IllegalArgumentException("stored formula outside requested language");
        if (x.length == 0 || x.length != y.length || x[0] == null || x[0].length == 0)
            throw new IllegalArgumentException("nonempty aligned observations required");
        for (int i = 0; i < x.length; i++) ScientificEquationSearch.validateRow(x[i], y[i], x[0].length, i);
        try (var costs = SearchCosts.open()) {
            var active = SearchRegistry.refinements(modes, x.length, x[0].length, positive, !terms.isEmpty());
            var result = SearchGrammar.within(language, () -> refineWithinBudget(original, x, y, active, deadline));
            result.selection().ifPresent(c -> SearchCosts.winner(c.reason()));
            return result.measured(costs.entries());
        }
    }

    FormulaRefinement.Result refineWithinBudget(ScientificFormula model, double[][] x, double[] y,
                                                Set<SearchCapability> active, EquationSearchDeadline deadline) {
        var schedule = SearchCosts.measure("REFINEMENT_PLAN",
                () -> RefinementPlan.create(model, x, y, active, modes, deadline));
        return FormulaRefinement.apply(model, x, y, schedule.enabled(), positive, terms, deadline, modes)
                .routed(schedule.skipped());
    }

    SearchPlan plan(double[][] x, double[] y, boolean grouped, boolean experiment, boolean replay) {
        return SearchRegistry.resolve(modes, x, y, grouped, experiment, positive, !terms.isEmpty(), replay, replay ? 0 : providers.size());
    }

    EquationSearchOptions options(Set<SearchCapability> enabled) {
        return SearchRegistry.options(enabled, template, budget.work());
    }

    Result finish(EquationSearchRun run, SearchPlan plan, RefinementArchive archive,
                  double[][] x, double[] y, int[][] folds, EquationSearchDeadline deadline) {
        var original = run.result().best().flatMap(e -> e.model().archiveFormula());
        var entries = archive.snapshot();
        var prepared = original.flatMap(archive::lookup);
        if (prepared.isEmpty() || deadline.stopRequested()) {
            return new Result(run, plan, prepared, original, "ranked predictor", entries);
        }
        var report = prepared.orElseThrow();
        var proposed = report.selected();
        if (report.selection().isEmpty() || deadline.stopRequested()) {
            return new Result(run, plan, Optional.of(report), original, "retained original", entries);
        }
        var policy = report.selection().orElseThrow().reason() == SearchCapability.SYMBOLIC_CONSTANTS
                ? RecoveryDiagnostics.Check.DICTIONARY : RecoveryDiagnostics.Check.EQUIVALENT;
        for (int fold = 1; fold <= 2; fold++) {
            for (int i : folds[fold]) {
                if (deadline.stopRequested() || !RecoveryDiagnostics.acceptable(
                        original.get().applyAsDouble(x[i]), proposed.applyAsDouble(x[i]), y[i], policy)) {
                    return new Result(run, plan, Optional.of(report), original, "holdout or budget rejected refinement", entries);
                }
            }
        }
        SearchCosts.winner(report.selection().orElseThrow().reason());
        return new Result(run, plan, Optional.of(report), Optional.of(proposed), "confirmed on both holdouts", entries);
    }
}
