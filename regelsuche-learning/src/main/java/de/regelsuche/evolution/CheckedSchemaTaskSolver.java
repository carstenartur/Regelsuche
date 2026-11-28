package de.regelsuche.evolution;

import de.regelsuche.ast.Expr;
import de.regelsuche.search.moves.MoveContext;
import de.regelsuche.search.moves.MovePriorityPolicy;
import de.regelsuche.search.moves.MoveProvider;
import de.regelsuche.search.moves.MoveSearch;
import de.regelsuche.search.moves.MoveState;
import de.regelsuche.search.moves.NativeNodeCountObjective;
import de.regelsuche.search.moves.SearchContinuationContract;
import de.regelsuche.search.moves.SearchMove;
import de.regelsuche.search.moves.StateValue;
import de.regelsuche.search.moves.TypedMoveSearch;
import de.regelsuche.search.moves.TypedSearchAlternatives;
import de.regelsuche.search.moves.TypedSourceOnlySearch;
import de.regelsuche.search.program.CompiledAstReplayCodec;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Prepared, experimental task solving using the existing frontier and independently checked schemata.
 * A declared quality goal ends work; an applicable schema alone does not. Unsolved remainders retain
 * the primitive fallback in the same frontier and budget. This is not exhaustive simplification.
 */
public final class CheckedSchemaTaskSolver {
    public static final String REVISION = "regelsuche.checked-schema-task-solver/v1";
    private static final int CODEC_ENTRIES = 256;
    private static final long CODEC_CHARACTERS = 2_000_000;

    /** No search starts when its input is outside the checked polynomial fragment. */
    public static final class UnsupportedTaskException extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        private final long inspectionWork;
        private final long routingWork;
        private UnsupportedTaskException(long inspectionWork, long routingWork, Throwable cause) {
            super("task source is outside the checked polynomial domain", cause);
            this.inspectionWork = inspectionWork;
            this.routingWork = routingWork;
        }
        public long inspectionWork() { return inspectionWork; }
        public long routingWork() { return routingWork; }
        public boolean accountingComplete() { return false; }
        UnsupportedTaskException withRoutingWork(long extra) {
            return extra == 0 ? this : new UnsupportedTaskException(inspectionWork, Math.addExact(routingWork, extra), getCause());
        }
    }

    /** A failed provider reports its measured local work; the unfinished search prefix remains unknown. */
    public static final class ProviderFailure extends IllegalStateException {
        private static final long serialVersionUID = 1L;
        private final long observedProviderWork;
        ProviderFailure(long work, RuntimeException cause) {
            super("task provider failed; unfinished search work is unknown", cause);
            this.observedProviderWork = work;
        }
        public long observedProviderWork() { return observedProviderWork; }
        public boolean accountingComplete() { return false; }
    }

    /** The caller fixes this measured criterion before solving, not from the observed answer. */
    public record Goal(TypedSourceOnlySearch.Objective objective, long maximumOutputScore) {
        public Goal { Objects.requireNonNull(objective, "objective"); }
        public static Goal atMostNodes(int maximumNodes) {
            if (maximumNodes < 1) throw new IllegalArgumentException("node goal must be positive");
            return new Goal(NativeNodeCountObjective.INSTANCE, maximumNodes);
        }
    }

    public record Task(Expr source, List<String> assumptions, Goal goal, MoveSearch.Budget budget) {
        public Task {
            Objects.requireNonNull(source, "source");
            assumptions = List.copyOf(Objects.requireNonNull(assumptions, "assumptions"));
            Objects.requireNonNull(goal, "goal");
            Objects.requireNonNull(budget, "budget");
        }
    }

    /** Issued only after the existing independent final replay has returned successfully. */
    public static final class Solution {
        private final Task task;
        private final TypedSourceOnlySearch.Result evidence;
        private final boolean exactPolynomialSteps;
        private Solution(Task task, TypedSourceOnlySearch.Result evidence, boolean exactPolynomialSteps) {
            this.task = task;
            this.evidence = evidence;
            this.exactPolynomialSteps = exactPolynomialSteps;
        }
        public Task task() { return task; }
        public TypedSourceOnlySearch.Result evidence() { return evidence; }
        public boolean solved() {
            return (!exactPolynomialSteps || !(task.goal().objective() instanceof StructuralTaskObjective)
                    || evidence.inputScore() != StructuralTaskObjective.UNSUPPORTED_SCORE)
                && evidence.search().outcome() == MoveSearch.Outcome.QUALITY_REACHED
                && evidence.outputScore() <= task.goal().maximumOutputScore()
                && evidence.withinBudget();
        }
        public long learnedApplications() {
            return evidence.witness().stream()
                .filter(step -> step.move().sourceKind() == SearchMove.SourceKind.LEARNED).count();
        }
        public long primitiveSteps() {
            return evidence.witness().stream().mapToLong(step -> step.move().primitiveStepCount()).sum();
        }
    }

    private final TypedLearnedMoveInventory.SearchSession session;
    private final CheckedSchemaMatcherPlan.Compilation preparation;
    private final CheckedSchemaMatcherPlan selectedPlan;
    private final PrimitiveSchemaReachability primitiveRoute;
    private final CheckedSchemaTaskSolver primitiveFallback;
    private final boolean shareNodeGoal;
    private final LearnedTacticPolicy.Dispatch tactics;
    private final boolean breadthFirstPriority;
    private final boolean exactPolynomialSteps;
    private final boolean expansionRulesAttached;
    private final boolean expansionBridgesForOtherGoals;

    CheckedSchemaTaskSolver(TypedLearnedMoveInventory.SearchSession session,
            CheckedSchemaMatcherPlan.Compilation preparation) {
        this(session, preparation, null);
    }

    CheckedSchemaTaskSolver(TypedLearnedMoveInventory.SearchSession session, CheckedSchemaMatcherPlan.Compilation preparation,
            CheckedSchemaMatcherPlan selectedPlan) {
        this(session, preparation, false, false, false, false, selectedPlan, false);
    }

    private CheckedSchemaTaskSolver(TypedLearnedMoveInventory.SearchSession session,
            CheckedSchemaMatcherPlan.Compilation preparation, boolean breadthFirstPriority, boolean exactPolynomialSteps,
            boolean expansionRulesAttached,
            boolean expansionBridgesForOtherGoals, CheckedSchemaMatcherPlan selectedPlan, boolean shareNodeGoal) {
        this(session, preparation, breadthFirstPriority, exactPolynomialSteps, expansionRulesAttached,
            expansionBridgesForOtherGoals, selectedPlan, null, null, shareNodeGoal);
    }

    private CheckedSchemaTaskSolver(TypedLearnedMoveInventory.SearchSession session,
            CheckedSchemaMatcherPlan.Compilation preparation, boolean breadthFirstPriority, boolean exactPolynomialSteps,
            boolean expansionRulesAttached, boolean expansionBridgesForOtherGoals, CheckedSchemaMatcherPlan selectedPlan,
            PrimitiveSchemaReachability primitiveRoute, CheckedSchemaTaskSolver primitiveFallback, boolean shareNodeGoal) {
        this(session,preparation,breadthFirstPriority,exactPolynomialSteps,expansionRulesAttached,
            expansionBridgesForOtherGoals,selectedPlan,primitiveRoute,primitiveFallback,shareNodeGoal,null);
    }

    private CheckedSchemaTaskSolver(TypedLearnedMoveInventory.SearchSession session,
            CheckedSchemaMatcherPlan.Compilation preparation, boolean breadthFirstPriority, boolean exactPolynomialSteps,
            boolean expansionRulesAttached, boolean expansionBridgesForOtherGoals, CheckedSchemaMatcherPlan selectedPlan,
            PrimitiveSchemaReachability primitiveRoute, CheckedSchemaTaskSolver primitiveFallback, boolean shareNodeGoal,
            LearnedTacticPolicy.Dispatch tactics) {
        this.tactics = tactics;
        this.shareNodeGoal = shareNodeGoal;
        this.primitiveRoute = primitiveRoute;
        this.primitiveFallback = primitiveFallback;
        this.session = Objects.requireNonNull(session, "session");
        this.preparation = preparation;
        this.selectedPlan = selectedPlan;
        this.breadthFirstPriority = breadthFirstPriority;
        this.exactPolynomialSteps = exactPolynomialSteps;
        this.expansionRulesAttached = expansionRulesAttached;
        this.expansionBridgesForOtherGoals = expansionBridgesForOtherGoals;
    }

    CheckedSchemaTaskSolver withPrimitiveRoute(List<MoveProvider> primitives, PrimitiveSchemaReachability route,
            String routeRevision) {
        return withPrimitiveRoute(primitives, route, routeRevision, false);
    }

    CheckedSchemaTaskSolver withPrimitiveRoute(List<MoveProvider> primitives, PrimitiveSchemaReachability route,
            String routeRevision, boolean shareNodeGoal) {
        var guarded = new java.util.ArrayList<>(primitives);
        guarded.set(0, route.withDomainCheck(guarded.getFirst()));
        var fallback = new CheckedSchemaTaskSolver(new TypedLearnedMoveInventory.SearchSession(guarded, List.of(), session.verifier()), null);
        var receipt = preparation;
        var revision = receipt.revision() + "+" + routeRevision;
        var identity = receipt.configurationHash() + ";" + routeRevision;
        var routed = new CheckedSchemaMatcherPlan.Compilation(revision, SchematicProofPlan.hash(identity),
            Math.addExact(receipt.workUnits(), route.compilationWork() + identity.length()),
            receipt.includedSchemas(), receipt.patternNodeVisits() + route.patternVisits(), receipt.orderingComparisons());
        return new CheckedSchemaTaskSolver(session, routed, false, false, false, false, selectedPlan, route, fallback, shareNodeGoal);
    }

    CheckedSchemaTaskSolver withTacticDispatch(LearnedTacticPolicy.Dispatch dispatch, CheckedSchemaTaskSolver baseline,
            long preparationWork) {
        var identity = preparation.configurationHash() + ";" + dispatch.policy().fingerprint();
        var compiled = new CheckedSchemaMatcherPlan.Compilation(preparation.revision() + "+state-tactic/v1",
            SchematicProofPlan.hash(identity), Math.addExact(preparation.workUnits(),preparationWork + identity.length()),
            preparation.includedSchemas(), preparation.patternNodeVisits(), preparation.orderingComparisons());
        var primitive = baseline.asHeuristicPrimitiveFallback();
        return new CheckedSchemaTaskSolver(session,compiled,false,false,false,false,selectedPlan,
            primitiveRoute,primitive,true,dispatch);
    }

    CheckedSchemaTaskSolver asHeuristicPrimitiveFallback() {
        var subset = new java.util.ArrayList<>(session.providers());
        // A heuristic route can omit applicable learned moves. Primitive witnesses are unchanged,
        // but exhausting just these providers cannot establish completeness for the full inventory.
        if (!subset.isEmpty()) {
            var delegate = subset.getFirst();
            subset.set(0,new TypedMoveSearch.TypedProvider() {
                @Override public Descriptor descriptor() { return delegate.descriptor(); }
                @Override public Batch candidates(MoveState state, MoveContext context) {
                    var batch = delegate.candidates(state,context);
                    return new Batch(batch.moves(),batch.work().plus(de.regelsuche.transform.TransformationWorkMetrics.ZERO
                        .withDelegatedMechanicalWork(1)),false);
                }
            });
        }
        return new CheckedSchemaTaskSolver(new TypedLearnedMoveInventory.SearchSession(subset,List.of(),session.verifier()),null);
    }

    CheckedSchemaTaskSolver withConstructions(List<StructuralConstructionPrograms.Operation> operations,
            boolean prioritizeBreadth) {
        var providers = new java.util.ArrayList<>(session.providers());
        var verifiers = new java.util.HashMap<String, TypedMoveSearch.Verifier>();
        for (var operation : operations) {
            var provider = new StructuralConstructionProvider(operation);
            providers.add(preparation == null ? provider : provider.incremental());
            verifiers.put(provider.descriptor().id(), provider.verifier());
        }
        var augmented = new TypedLearnedMoveInventory.SearchSession(providers, session.primitiveCaches(),
            (source, move, context) -> verifiers.getOrDefault(move.ruleId(), session.verifier()).verify(source, move, context));
        return new CheckedSchemaTaskSolver(augmented, preparation, prioritizeBreadth, exactPolynomialSteps,
            expansionRulesAttached, expansionBridgesForOtherGoals, selectedPlan, shareNodeGoal);
    }

    CheckedSchemaTaskSolver withExactPolynomialSteps() {
        return new CheckedSchemaTaskSolver(session, preparation, breadthFirstPriority, true,
            expansionRulesAttached, expansionBridgesForOtherGoals, selectedPlan, shareNodeGoal);
    }

    CheckedSchemaTaskSolver withDirectPolynomial(boolean sharedArithmetic) {
        return withOnlyPolynomialProvider(new StructuralConstructionProvider(
            StructuralConstructionPrograms.Operation.POLYNOMIAL_DIRECT, 0, sharedArithmetic));
    }

    CheckedSchemaTaskSolver withRootHorner() {
        return withOnlyPolynomialProvider(StructuralConstructionProvider.sharedHornerRoot());
    }

    private CheckedSchemaTaskSolver withOnlyPolynomialProvider(StructuralConstructionProvider provider) {
        var standalone = new TypedLearnedMoveInventory.SearchSession(List.of(provider), session.primitiveCaches(), provider.verifier());
        return new CheckedSchemaTaskSolver(standalone, preparation, false, true, false, false, null, false);
    }

    CheckedSchemaTaskSolver withExpansionRules(boolean bridgesForOtherGoals) {
        return new CheckedSchemaTaskSolver(StructuralExpansionRules.attach(session, preparation != null), preparation,
            breadthFirstPriority, exactPolynomialSteps, true, bridgesForOtherGoals, selectedPlan, shareNodeGoal);
    }

    /** Paid once when this immutable solver is prepared; never silently multiplied or discarded. */
    public long preparationWork() { return preparation == null ? 0 : preparation.workUnits(); }
    public Optional<CheckedSchemaMatcherPlan.Compilation> preparationReceipt() {
        return Optional.ofNullable(preparation);
    }

    /** Fresh cursors, scoped codec reuse, one budget, and final replay for every invocation. */
    public Solution solve(Task task) {
        return CompiledAstReplayCodec.withExpressionCache(CODEC_ENTRIES, CODEC_CHARACTERS, () -> {
            var scoped = scopedTask(task);
            var result = new TypedSourceOnlySearch().searchUntil(scoped.problem(), scoped.objective(),
                task.goal().maximumOutputScore(), SearchContinuationContract.PATH_SENSITIVE);
            return new Solution(task, result, scoped.checkedSteps());
        });
    }

    /**
     * Reuse node counts within this query when the ordinary scheduler scores and checks the
     * same expression. The primitive lane retains its providers, ordering and completeness.
     * Prepared sessions keep their configured checker, and observed resource scopes use the
     * native objective so that all scratch ownership remains visible.
     */
    public Solution solveWithSharedNodeCounts(Task task) {
        return preparation == null ? solveWithAdmission(task, java.util.Set.of()) : solve(task);
    }

    /** Pass the scheduler's just-computed native count directly to the quality check. */
    public Solution solveWithSharedNodeReceipts(Task task) {
        return preparation == null ? solveWithAdmission(task, java.util.Set.of(), SharedNodeCountReceipt::new) : solve(task);
    }

    /** Share native occurrence counts for unchanged subexpressions within one primitive query. */
    public Solution solveWithSubtreeNodeCounts(Task task) {
        return preparation == null ? solveWithAdmission(task, java.util.Set.of(), SubtreeNodeCounts::new) : solve(task);
    }

    /** Run the selected lane and keep any proposal ablation downstream of its admission. */
    Solution solveWithAdmission(Task task, java.util.Set<String> disabledSchemas) {
        return solveWithAdmission(task, disabledSchemas, CostAwareTacticRouter.QueryNodeCount::new);
    }

    private Solution solveWithAdmission(Task task, java.util.Set<String> disabledSchemas,
            java.util.function.Supplier<TypedSourceOnlySearch.Objective> counter) {
        return CompiledAstReplayCodec.withExpressionCache(CODEC_ENTRIES, CODEC_CHARACTERS, () -> {
            var scoped = scopedTask(task, prepare(task), disabledSchemas);
            if (preparation == null && scoped.objective() == NativeNodeCountObjective.INSTANCE
                    && !de.regelsuche.retention.RetainedOperation.isObserved()) {
                var count = counter.get();
                TypedSourceOnlySearch.Objective assessment = count instanceof SharedNodeCountReceipt receipt
                    ? receipt::assess : count;
                var original = scoped.problem();
                var problem = new TypedMoveSearch.Problem(original.source(), original.context(), original.providers(),
                    original.policy(), original.verifier(), original.stateScore(), original.mode(), original.scheduling(),
                    original.budget(), (state, context) -> {
                        var size = assessment.evaluate(state);
                        double priority = breadthFirstPriority ? -state.searchDepth() : -size.value();
                        return new StateValue.Assessment(Math.toIntExact(size.value()), priority, size.work(), 0, Map.of());
                    });
                scoped = new ScopedTask(problem, count, scoped.checkedSteps());
            }
            var result = new TypedSourceOnlySearch().searchUntil(scoped.problem(), scoped.objective(),
                task.goal().maximumOutputScore(), SearchContinuationContract.PATH_SENSITIVE);
            return new Solution(task, result, scoped.checkedSteps());
        });
    }

    /** A retained path replaces proposal generation only; both verification passes remain fresh. */
    Solution replay(Task task, TypedMoveSearch.TypedProvider path) {
        var scoped = scopedTask(task);
        var original = scoped.problem();
        var replay = new TypedMoveSearch.Problem(original.source(), original.context(), List.of(path),
            TypedMoveSearch.Policy.INVENTORY_ORDER, original.verifier(), original.stateScore(), original.mode(),
            MoveSearch.Scheduling.STAGED, original.budget(), original.stateValue());
        var result = CompiledAstReplayCodec.withExpressionCache(CODEC_ENTRIES, CODEC_CHARACTERS,
            () -> new TypedSourceOnlySearch().searchUntil(replay, scoped.objective(),
                task.goal().maximumOutputScore(), SearchContinuationContract.PATH_SENSITIVE));
        return new Solution(task, result, scoped.checkedSteps());
    }

    /** Source-only arithmetic minimization with the same frontier, paid objective and final replay. */
    public TypedSourceOnlySearch.Result simplify(Expr source, List<String> assumptions, MoveSearch.Budget budget) {
        return simplify(source, assumptions, budget, sharedHorner()
            ? state -> TypedPolynomialSurfaceCost.evaluateSharedArithmetic(state.expression())
            : state -> TypedPolynomialSurfaceCost.evaluate(state.expression()));
    }

    TypedSourceOnlySearch.Result simplify(Expr source, List<String> assumptions,
            MoveSearch.Budget budget, TypedSourceOnlySearch.Objective objective) {
        var task = new Task(source, assumptions, new Goal(objective, Long.MIN_VALUE), budget);
        return CompiledAstReplayCodec.withExpressionCache(CODEC_ENTRIES, CODEC_CHARACTERS, () -> {
            var scoped = scopedTask(task);
            return new TypedSourceOnlySearch().search(scoped.problem(), scoped.objective());
        });
    }

    /** Continue the same checked frontier and independently replay a bounded set of alternatives. */
    public TypedSearchAlternatives.Result explore(Task task, long reserveWork, int maximumAlternatives) {
        return CompiledAstReplayCodec.withExpressionCache(CODEC_ENTRIES, CODEC_CHARACTERS, () -> {
            var scoped = scopedTask(task);
            return new TypedSourceOnlySearch().searchAlternatives(scoped.problem(), scoped.objective(),
                task.goal().maximumOutputScore(), SearchContinuationContract.PATH_SENSITIVE,
                reserveWork, maximumAlternatives);
        });
    }

    private record Prepared(TypedSourceOnlySearch.Objective objective, boolean checkedSteps) { }

    private Prepared prepare(Task task) {
        Objects.requireNonNull(task, "task");
        var original = task.goal().objective();
        boolean checkedSteps = exactPolynomialSteps || StructuralTaskObjective.requiresExactPolynomialSteps(original);
        if (checkedSteps) StructuralCheckedDomain.requireUnobserved();
        var sourceInspection = checkedSteps ? inspectSource(task, sharedHorner()) : new SourceInspection(0, 0);
        long inspection = sourceInspection.work();
        TypedSourceOnlySearch.Objective objective = (breadthFirstPriority || StructuralTaskObjective.requiresExactPolynomialSteps(original))
            && original instanceof StructuralTaskObjective structural
            ? structural::evaluateWithProductWork : original;
        if (inspection > 0) {
            var delegate = objective;
            objective = state -> {
                if (state.searchDepth() == 0 && Math.addExact(inspection, sourceInspection.nodes()) >= task.budget().totalWork()) {
                    // Source and the existing root node-count assessment precede the objective.
                    return new TypedSourceOnlySearch.Score(Long.MAX_VALUE, Math.addExact(inspection, 1));
                }
                var score = delegate.evaluate(state);
                return state.searchDepth() == 0
                    ? new TypedSourceOnlySearch.Score(score.value(), Math.addExact(score.work(), inspection)) : score;
            };
        }
        return new Prepared(objective, checkedSteps);
    }

    private record SourceInspection(long work, int nodes) { }

    private static SourceInspection inspectSource(Task task, boolean sharedArithmetic) {
        var work = new CheckedSchemaSupport.Work();
        try {
            int nodes = StructuralCheckedDomain.inspect(task.source(), work, sharedArithmetic);
            return new SourceInspection(work.units, nodes);
        } catch (CheckedSchemaSupport.DomainRejected unsupported) {
            throw new UnsupportedTaskException(work.units, 0, unsupported);
        }
    }

    /** A fresh problem and its matching objective. Both belong to this query only. */
    record ScopedTask(TypedMoveSearch.Problem problem, TypedSourceOnlySearch.Objective objective, boolean checkedSteps) {}

    ScopedTask scopedTask(Task task) {
        return scopedTask(task, prepare(task));
    }

    TypedMoveSearch.Problem problem(Task task) {
        return scopedTask(task, new Prepared(task.goal().objective(), false)).problem();
    }

    private ScopedTask scopedTask(Task task, Prepared prepared) {
        return scopedTask(task, prepared, null);
    }

    private ScopedTask scopedTask(Task task, Prepared prepared, java.util.Set<String> disabledSchemas) {
        // The primitive control retains its batch scheduler and ordinary node-count objective.
        String goal = tactics == null ? null : TaskKnowledgeProfile.objectiveKey(task);
        PrimitiveSchemaReachability.Decision decision;
        if (tactics == null) {
            decision = primitiveRoute == null ? null : primitiveRoute.inspect(task.source(), task.budget().totalWork());
        } else {
            var paid = new CheckedSchemaSupport.Work();
            if (task.budget().maxSearchDepth() <= 1 && tactics.policy().select(task.source(),goal,paid).isEmpty()) {
                decision = new PrimitiveSchemaReachability.Decision(true,0,paid.units);
            } else {
                var route = primitiveRoute.inspect(task.source(), task.budget().totalWork());
                decision = new PrimitiveSchemaReachability.Decision(route.primitiveOnly(),route.nodes(),
                    Math.addExact(route.work(),paid.units));
            }
        }
        var solver = decision != null && decision.primitiveOnly() ? primitiveFallback : this;
        var receipts = solver.selectedPlan == null ? null : new CheckedDomainSizeReceipts(solver.selectedPlan.bounds(),
            solver.tactics,goal,disabledSchemas);
        boolean share = solver.shareNodeGoal && receipts != null && prepared.objective() == NativeNodeCountObjective.INSTANCE;
        var problem = solver.problem(task, decision, receipts, share);
        return new ScopedTask(problem, share ? receipts::scoreGoal : prepared.objective(), prepared.checkedSteps());
    }

    private TypedMoveSearch.Problem problem(Task task, PrimitiveSchemaReachability.Decision decision,
            CheckedDomainSizeReceipts receipts, boolean sharedGoal) {
        var standalone = standalonePolynomial();
        long routingWork = bindRoot(task, decision, receipts);
        var providers = providersFor(task, standalone);
        // Bind one per-task receipt map to the selected cursor and substitute its provider.
        // The state-value ledger pays once at root, including on already-satisfied tasks.
        long querySetup = receipts == null ? 0 : providers.size() + 10L + (sharedGoal ? 1 : 0);
        if (receipts != null) {
            var replacement = selectedPlan.provider(receipts);
            providers = providers.stream().map(provider -> provider.descriptor().id().equals(replacement.descriptor().id())
                ? replacement : provider).toList();
        }
        return new TypedMoveSearch.Problem(task.source(),
            TypedMoveSearch.Context.sourceOnly(task.assumptions(), MoveContext.Phase.FROZEN_EVALUATION),
            providers, policyFor(task),
            standalone.isEmpty()
                    && (exactPolynomialSteps || StructuralTaskObjective.requiresExactPolynomialSteps(task.goal().objective()))
                ? StructuralStepVerifier.checked(session.verifier()) : session.verifier(), state -> 0,
            MoveSearch.Mode.FAST, preparation == null || standalone.isPresent() ? MoveSearch.Scheduling.STAGED
                : MoveSearch.Scheduling.STAGED_INCREMENTAL, task.budget(),
            (state, context) -> {
                var size = decision != null && decision.nodes() > 0 && state.searchDepth() == 0
                    ? new TypedSourceOnlySearch.Score(decision.nodes(), routingWork)
                    : receipts == null ? NativeNodeCountObjective.INSTANCE.evaluate(state) : receipts.evaluate(state);
                long work = decision != null && decision.nodes() == 0 && state.searchDepth() == 0
                    ? Math.addExact(size.work(), routingWork) : size.work();
                double priority = breadthFirstPriority ? -state.searchDepth() : -size.value();
                return new StateValue.Assessment(Math.toIntExact(size.value()), priority,
                    state.searchDepth() == 0 ? Math.addExact(querySetup, work) : work, 0, Map.of());
            });
    }

    private static long bindRoot(Task task, PrimitiveSchemaReachability.Decision decision, CheckedDomainSizeReceipts receipts) {
        if (decision == null) return 0;
        if (receipts == null || decision.nodes() == 0) return decision.work();
        var work = new CheckedSchemaSupport.Work();
        receipts.remember(task.source(), decision.nodes(), work);
        return Math.addExact(decision.work(), work.units);
    }

    private List<MoveProvider> providersFor(Task task, Optional<StructuralConstructionProvider> standalone) {
        var direct = standalone.filter(StructuralConstructionProvider::isDirectPolynomial);
        if (direct.isPresent()) return List.of(direct.orElseThrow().forBudget(task.budget()));
        if (!expansionRulesAttached || expansionBridgesForOtherGoals
                || task.goal().objective() == StructuralTaskObjective.EXPANDED_POLYNOMIAL) return session.providers();
        return session.providers().stream().filter(provider -> !StructuralExpansionRules.isExpansionProvider(provider.descriptor())).toList();
    }

    private Optional<StructuralConstructionProvider> standalonePolynomial() {
        if (session.providers().size() == 1 && session.providers().getFirst() instanceof StructuralConstructionProvider provider
                && (provider.isDirectPolynomial() || provider.isSharedHorner())) return Optional.of(provider);
        return Optional.empty();
    }

    private boolean sharedHorner() {
        return standalonePolynomial().filter(StructuralConstructionProvider::isSharedHorner).isPresent();
    }

    private KnowledgeFirst policyFor(Task task) {
        if (!breadthFirstPriority) return KnowledgeFirst.INSTANCE;
        return expansionRulesAttached && task.goal().objective() != StructuralTaskObjective.EXPANDED_POLYNOMIAL
            ? KnowledgeFirst.STRUCTURAL_DEFER_EXPANSION : KnowledgeFirst.STRUCTURAL_EXPLORATION;
    }

    /** Ordering alone grants no mathematical authority; the normal verifier still admits each edge. */
    private enum KnowledgeFirst implements TypedMoveSearch.TypedPolicy {
        INSTANCE, STRUCTURAL_EXPLORATION, STRUCTURAL_DEFER_EXPANSION;
        @Override public double score(SearchMove move, MoveState state, MoveContext context) { return 0; }
        @Override public double providerScore(MoveProvider.Descriptor provider, MoveState state, MoveContext context) {
            if (this == INSTANCE) return 0;
            String id = provider.id();
            if (id.endsWith(":AUXILIARY_FACTOR")) return 4;
            if (id.endsWith(":FACTOR_DIFFERENCE")) return 3;
            if (id.endsWith(":RECOGNIZE_SQUARE")) return 2;
            if (id.endsWith(":RECOGNIZE_METERED_SQUARE")) return 2;
            if (id.endsWith(":RECOGNIZE_RATIONAL_SQUARE")) return 2;
            if (id.endsWith(":EXPOSE_SQUARE")) return 1;
            if (id.endsWith(":RATIONAL_EXPOSE_SQUARE")) return 1;
            return 0;
        }
        @Override public Stage stage(MoveProvider.Descriptor provider, MoveState state, MoveContext context) {
            if (StructuralExpansionRules.isExpansionProvider(provider))
                return this == STRUCTURAL_DEFER_EXPANSION ? Stage.EXPENSIVE : Stage.NORMAL_PRIMITIVE;
            return provider.sourceKind() == SearchMove.SourceKind.LEARNED ? Stage.VALUABLE_LEARNED
                : MovePriorityPolicy.INVENTORY_ORDER.stage(provider, state, context);
        }
    }
}
