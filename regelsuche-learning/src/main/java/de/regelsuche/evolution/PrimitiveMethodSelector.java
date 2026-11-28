package de.regelsuche.evolution;

import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.retention.RetainedOperation;
import de.regelsuche.search.moves.MoveSearch;
import de.regelsuche.search.moves.NativeNodeCountObjective;
import de.regelsuche.search.moves.TypedSourceOnlySearch;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;

/** Choose a checked primitive search method using paired, replayed calibration trials. */
public final class PrimitiveMethodSelector {
    public enum Method { SHARED, ORDERED }
    public enum Feature {
        BUDGET(1), ROOT(1), LEFT(2), RIGHT(2);
        final int work;
        Feature(int work) { this.work = work; }

        boolean matches(int input, int threshold) {
            return this == BUDGET ? input <= threshold : input == threshold;
        }
    }
    private static final int MAX_DEPTH = 2;

    public record Observation(boolean solved, long work, long searchWork, long replayWork, long score, String outcome) {}
    public record Features(int root, int left, int right, int budgetExponent) {
        int value(Feature feature) {
            return switch (feature) {
                case ROOT -> root;
                case LEFT -> left;
                case RIGHT -> right;
                case BUDGET -> budgetExponent;
            };
        }
    }
    public record Trial(int index, int sourceTrial, Features features, long cap, long routingReserve, Observation shared, Observation ordered) {}
    /** A leaf has a method; an internal node has a feature and two successors. */
    public record Decision(Method method, Feature feature, int value, Decision yes, Decision no) {
        public Decision {
            if (method != null) {
                if (feature != null || value != 0 || yes != null || no != null) throw new IllegalArgumentException("invalid method leaf");
            } else if (feature == null || yes == null || no == null || value < 0)
                throw new IllegalArgumentException("incomplete method split");
        }
        private static Decision leaf(Method method) { return new Decision(method,null,0,null,null); }
    }
    public record Model(LearnedPrimitiveOrdering.Model ordering, Decision decision) {
        public Model { Objects.requireNonNull(ordering); Objects.requireNonNull(decision); }
    }
    public record Fit(Model model, long work, List<Trial> trials) {
        public Fit { trials = List.copyOf(trials); }
    }
    public record Result(long selectionWork, Method method, TypedSourceOnlySearch.Result evidence, long cap,
            long maximumOutputScore) {
        public long totalWork() { return Math.addExact(selectionWork,evidence.totalWork()); }
        public boolean solved() { return qualifies(evidence,selectionWork,cap,maximumOutputScore); }
    }

    private final Decision decision;
    private final CheckedSchemaTaskSolver shared;
    private final LearnedPrimitiveOrdering ordered;
    private final long loadWork;

    private PrimitiveMethodSelector(EvolutionGenome genome, Model model) {
        decision = model.decision();
        int nodes = validate(decision,0);
        ordered = LearnedPrimitiveOrdering.load(genome,model.ordering());
        shared = TypedLearnedMoveInventory.primitives(genome).newTaskSolver();
        loadWork = Math.addExact(ordered.loadWork() + shared.preparationWork(), 2L + 3L * nodes);
    }

    private static int validate(Decision node, int depth) {
        if (depth > MAX_DEPTH) throw new IllegalArgumentException("method selector depth exceeded");
        return node.method() != null ? 1 : 1 + validate(node.yes(),depth + 1) + validate(node.no(),depth + 1);
    }

    public static PrimitiveMethodSelector load(EvolutionGenome genome, Model model) {
        return new PrimitiveMethodSelector(genome,model);
    }

    public long loadWork() { return loadWork; }

    public static Fit fit(EvolutionGenome genome, LearnedPrimitiveOrdering.Model ordering,
            List<CheckedSchemaTaskSolver.Task> calibration) {
        return fit(genome,ordering,calibration,List.of(Feature.BUDGET,Feature.ROOT,Feature.LEFT,Feature.RIGHT),false,0);
    }

    public static Fit fitBudgetOnly(EvolutionGenome genome, LearnedPrimitiveOrdering.Model ordering,
            List<CheckedSchemaTaskSolver.Task> calibration) {
        return fit(genome,ordering,calibration,List.of(Feature.BUDGET),false,0);
    }

    /** Observe and pay every trial, then withhold pairs containing a failure from tree formation. */
    public static Fit fitSuccessfulOnly(EvolutionGenome genome, LearnedPrimitiveOrdering.Model ordering,
            List<CheckedSchemaTaskSolver.Task> calibration) {
        return fit(genome,ordering,calibration,List.of(Feature.BUDGET,Feature.ROOT,Feature.LEFT,Feature.RIGHT),true,0);
    }

    public static Fit fitWithBudgetChallenges(EvolutionGenome genome, LearnedPrimitiveOrdering.Model ordering,
            List<CheckedSchemaTaskSolver.Task> calibration) {
        return fitWithBudgetChallenges(genome,ordering,calibration,8);
    }

    /** Derive tighter limits from paid calibration witnesses and rerun both methods at each new limit. */
    public static Fit fitWithBudgetChallenges(EvolutionGenome genome, LearnedPrimitiveOrdering.Model ordering,
            List<CheckedSchemaTaskSolver.Task> calibration, int maximumChallenges) {
        if (maximumChallenges < 0) throw new IllegalArgumentException("negative challenge limit");
        return fit(genome,ordering,calibration,List.of(Feature.BUDGET,Feature.ROOT,Feature.LEFT,Feature.RIGHT),
            false,maximumChallenges);
    }

    private static Fit fit(EvolutionGenome genome, LearnedPrimitiveOrdering.Model ordering,
            List<CheckedSchemaTaskSolver.Task> calibration, List<Feature> features, boolean successfulOnly, int maximumChallenges) {
        var ordered = LearnedPrimitiveOrdering.load(genome,ordering);
        var shared = TypedLearnedMoveInventory.primitives(genome).newTaskSolver();
        var work = new CheckedSchemaSupport.Work();
        work.add(ordered.loadWork() + shared.preparationWork() + 1);
        var trials = new ArrayList<Trial>(calibration.size());
        boolean shape = features.size() > 1;
        // Trials reserve the most expensive path of the allowed tree. Deployment bills only its actual path.
        long reserve = 1L + MAX_DEPTH * (shape ? Feature.LEFT.work : Feature.BUDGET.work);
        for (var task : calibration) {
            trials.add(measure(trials.size(),-1,task,shape,reserve,shared,ordered,work));
        }
        if (maximumChallenges > 0) {
            for (var original : challengeSources(trials,reserve,maximumChallenges,work)) {
                long newCap = Math.addExact(Math.min(original.shared().work(),original.ordered().work()),reserve);
                var task = calibration.get(original.index());
                var challenge = CostAwareTacticRouter.remaining(task,original.cap() - newCap);
                trials.add(measure(trials.size(),original.index(),challenge,shape,reserve,shared,ordered,work));
            }
        }
        List<Trial> observations = trials;
        if (successfulOnly) {
            observations = trials.stream().filter(t -> t.shared().solved() && t.ordered().solved()).toList();
            work.add(1L + trials.size() + observations.size());
        }
        var decision = choose(observations,features,MAX_DEPTH,work);
        return new Fit(new Model(ordering,decision),work.units,trials);
    }

    private static Trial measure(int index, int sourceTrial, CheckedSchemaTaskSolver.Task task, boolean shape, long reserve,
            CheckedSchemaTaskSolver shared, LearnedPrimitiveOrdering ordered, CheckedSchemaSupport.Work work) {
        if (task.goal().objective() != NativeNodeCountObjective.INSTANCE)
            throw new IllegalArgumentException("node-count goals required for method calibration");
        var vector = new Features(shape ? feature(task,Feature.ROOT) : 0,shape ? feature(task,Feature.LEFT) : 0,
            shape ? feature(task,Feature.RIGHT) : 0,feature(task,Feature.BUDGET));
        work.add(shape ? 7 : 2);
        var charged = CostAwareTacticRouter.remaining(task,reserve);
        var first = observe(shared.solveWithSharedNodeReceipts(charged).evidence(),task,reserve);
        var second = observe(ordered.solve(charged),task,reserve);
        work.add(Math.addExact(first.work(),second.work()));
        work.add(5);
        return new Trial(index,sourceTrial,vector,task.budget().totalWork(),reserve,first,second);
    }

    private static List<Trial> challengeSources(List<Trial> trials, long reserve, int limit, CheckedSchemaSupport.Work work) {
        var nativeWins = new LinkedHashMap<Integer,ArrayDeque<Trial>>();
        var orderWins = new LinkedHashMap<Integer,ArrayDeque<Trial>>();
        work.add(2);
        for (var row : trials) {
            long first = row.shared().work(), second = row.ordered().work();
            long cheaper = Math.min(first,second);
            work.add(4);
            if (!row.shared().solved() || !row.ordered().solved() || first == second || cheaper >= row.cap() - reserve) continue;
            var target = first < second ? nativeWins : orderWins;
            int exponent = Long.SIZE - 1 - Long.numberOfLeadingZeros(cheaper + reserve);
            target.computeIfAbsent(exponent,k -> new ArrayDeque<>()).addLast(row);
            work.add(3);
        }
        var queues = List.of(new ArrayDeque<>(nativeWins.values()),new ArrayDeque<>(orderWins.values()));
        var selected = new ArrayList<Trial>();
        work.add(3L + nativeWins.size() + orderWins.size());
        while (selected.size() < limit && (!queues.getFirst().isEmpty() || !queues.getLast().isEmpty())) {
            for (var groups : queues) {
                work.add(1);
                if (groups.isEmpty() || selected.size() == limit) continue;
                var group = groups.removeFirst();
                selected.add(group.removeFirst());
                if (!group.isEmpty()) groups.addLast(group);
                work.add(5);
            }
        }
        return selected;
    }

    private static Observation observe(TypedSourceOnlySearch.Result evidence, CheckedSchemaTaskSolver.Task task, long reserve) {
        if (!evidence.accountingComplete()) throw new IllegalStateException("incomplete method calibration");
        return new Observation(qualifies(evidence,reserve,task.budget().totalWork(),task.goal().maximumOutputScore()),
            evidence.totalWork(),evidence.queryWork(),evidence.replayWork(),evidence.outputScore(),evidence.search().outcome().name());
    }

    private static boolean qualifies(TypedSourceOnlySearch.Result evidence, long selection, long cap, long target) {
        return evidence.withinBudget() && selection <= cap && evidence.totalWork() <= cap - selection
            && evidence.search().outcome() == MoveSearch.Outcome.QUALITY_REACHED && evidence.outputScore() <= target;
    }

    private record Leaf(Method method, int solved, long work) {}
    private static Leaf leaf(List<Trial> rows, CheckedSchemaSupport.Work work) {
        int firstSolved = 0, secondSolved = 0;
        long firstWork = 0, secondWork = 0;
        boolean lost = false;
        for (var row : rows) {
            var first = row.shared();
            var second = row.ordered();
            if (first.solved()) firstSolved++;
            if (second.solved()) secondSolved++;
            lost |= first.solved() && !second.solved();
            firstWork = Math.addExact(firstWork,first.work());
            secondWork = Math.addExact(secondWork,second.work());
            work.add(3);
        }
        if (!lost && secondSolved >= 2 && (secondSolved > firstSolved || secondWork < firstWork))
            return new Leaf(Method.ORDERED,secondSolved,secondWork);
        return new Leaf(Method.SHARED,firstSolved,firstWork);
    }

    /** Fit one split at a time. A split must improve paid work at equal coverage, or gain a solution. */
    private static Decision choose(List<Trial> rows, List<Feature> features, int depth, CheckedSchemaSupport.Work work) {
        var best = leaf(rows,work);
        int solved = best.solved();
        long cost = best.work();
        Feature selected = null;
        int threshold = 0;
        List<Trial> selectedYes = List.of(), selectedNo = List.of();
        if (depth != 0 && rows.size() >= 3) {
            for (var feature : features) {
                var values = new TreeSet<Integer>();
                for (var row : rows) values.add(row.features().value(feature));
                work.add(1L + rows.size());
                for (int value : values) {
                    var yes = new ArrayList<Trial>();
                    var no = new ArrayList<Trial>();
                    for (var row : rows) {
                        (feature.matches(row.features().value(feature),value) ? yes : no).add(row);
                    }
                    work.add(1L + 2L * rows.size());
                    if (yes.isEmpty() || no.isEmpty()) continue;
                    var a = leaf(yes,work);
                    var b = leaf(no,work);
                    int covered = a.solved() + b.solved();
                    long paid = Math.addExact(Math.addExact(a.work(),b.work()), (long) feature.work * rows.size());
                    work.add(3);
                    if (covered > solved || (covered == solved && paid < cost)) {
                        solved = covered;
                        cost = paid;
                        selected = feature;
                        threshold = value;
                        selectedYes = yes;
                        selectedNo = no;
                    }
                }
            }
        }
        work.add(1);
        if (selected == null) return Decision.leaf(best.method());
        return new Decision(null,selected,threshold,choose(selectedYes,features,depth - 1,work),
            choose(selectedNo,features,depth - 1,work));
    }

    private static int feature(CheckedSchemaTaskSolver.Task task, Feature feature) {
        return switch (feature) {
            case BUDGET -> Long.SIZE - 1 - Long.numberOfLeadingZeros(task.budget().totalWork());
            case ROOT -> symbol(task.source());
            case LEFT -> task.source() instanceof BinaryExpr binary ? symbol(binary.left()) : 0;
            case RIGHT -> task.source() instanceof BinaryExpr binary ? symbol(binary.right()) : 0;
        };
    }

    private static int symbol(Expr expression) {
        if (expression instanceof BinaryExpr binary) return 4 + binary.operator().ordinal();
        if (expression instanceof NumberExpr) return 2;
        return expression instanceof FunctionExpr ? 3 : 1;
    }

    public Result solve(CheckedSchemaTaskSolver.Task task) { return run(task,null); }
    public Result solveForced(CheckedSchemaTaskSolver.Task task, Method method) { return run(task,Objects.requireNonNull(method)); }

    private Result run(CheckedSchemaTaskSolver.Task task, Method forced) {
        long cost = 1;
        Method selected = Method.SHARED;
        if (task.goal().objective() == NativeNodeCountObjective.INSTANCE && !RetainedOperation.isObserved()) {
            var node = decision;
            while (node.method() == null) {
                cost += node.feature().work;
                int observed = feature(task,node.feature());
                node = node.feature().matches(observed,node.value()) ? node.yes() : node.no();
            }
            selected = forced == null ? node.method() : forced;
        }
        var remaining = CostAwareTacticRouter.remaining(task,cost);
        var result = selected == Method.SHARED ? shared.solveWithSharedNodeReceipts(remaining).evidence() : ordered.solve(remaining);
        return new Result(cost,selected,result,task.budget().totalWork(),task.goal().maximumOutputScore());
    }
}
