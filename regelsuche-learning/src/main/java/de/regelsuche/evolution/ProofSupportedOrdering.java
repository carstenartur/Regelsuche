package de.regelsuche.evolution;

import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.ExpressionIdentity;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.evolution.PrimitiveMethodSelector.Method;
import de.regelsuche.retention.RetainedGraph;
import de.regelsuche.retention.RetainedOperation;
import de.regelsuche.search.moves.NativeNodeCountObjective;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** Admit learned primitive ordering when training proofs support the input's outer operator. */
public final class ProofSupportedOrdering {
    public record Support(int provenSuccessful, int maximumFailed, boolean exact) {
        public Support {
            if (provenSuccessful < 0 || maximumFailed < 0 || (provenSuccessful == 0 && maximumFailed == 0)
                    || (!exact && (provenSuccessful < 2 || provenSuccessful <= maximumFailed)))
                throw new IllegalArgumentException("invalid proof-support bounds");
        }
        boolean qualifies() { return provenSuccessful >= 2 && provenSuccessful > maximumFailed; }
    }

    public record Model(LearnedPrimitiveOrdering.Model ordering, Map<String,Support> support) {
        public Model {
            Objects.requireNonNull(ordering);
            var sorted = new TreeMap<String,Support>();
            support.forEach((root, row) -> {
                if (!validRoot(root)) throw new IllegalArgumentException("unknown root category");
                sorted.put(root, Objects.requireNonNull(row));
            });
            support = Collections.unmodifiableMap(sorted);
        }
    }

    public record Lesson(int index, String root, boolean solved, boolean primitiveProof, boolean inspected, int representative,
            long identityWork) {}
    public record Fit(Model model, LearnedPrimitiveOrdering.Fit ordering, long formationWork, List<Lesson> lessons) {
        public Fit { lessons = List.copyOf(lessons); }
    }

    // Equal sources always share this shallow key. A bucket of similarly shaped sources can still
    // require pairwise comparisons; only the final native equality check establishes a duplicate.
    private record Shape(String root, String left, String right) {}

    private static final class TrainingRow {
        final int index;
        final Expr source;
        final String root;
        final boolean solved, proved;
        int representative = -1;
        long identityWork;

        TrainingRow(int index, Expr source, String root, LearnedPrimitiveOrdering.Lesson lesson) {
            this.index = index;
            this.source = source;
            this.root = root;
            solved = lesson.solved();
            proved = solved && !lesson.rules().isEmpty();
        }
        Lesson receipt() {
            return new Lesson(index, root, solved, proved, representative >= 0, representative, identityWork);
        }
    }

    private static final class Group {
        final List<TrainingRow> rows = new ArrayList<>();
        int failureRows;
    }

    private static final class IdentityCost implements ExpressionIdentity.Work {
        long units;
        public void chargeIdentity(long work) { units = Math.addExact(units, work); }
        public void checkIdentityScratch(long references, long characters) {}
        public void retainedReferences(RetainedGraph.Visitor visitor) {}
    }

    private final CheckedSchemaTaskSolver nativeSolver;
    private final LearnedPrimitiveOrdering ordered;
    private final Set<String> supported;
    private final long loadWork;

    private ProofSupportedOrdering(EvolutionGenome genome, Model model) {
        ordered = LearnedPrimitiveOrdering.load(genome, model.ordering());
        nativeSolver = TypedLearnedMoveInventory.primitives(genome).newTaskSolver();
        var admitted = new HashSet<String>();
        long work = 2;
        for (var entry : model.support().entrySet()) {
            // Read and validate the class and its counters, compare the two bounds, build the decision set.
            work = Math.addExact(work, entry.getKey().length() + 6L);
            if (entry.getValue().qualifies()) admitted.add(entry.getKey());
        }
        supported = Set.copyOf(admitted);
        loadWork = Math.addExact(ordered.loadWork() + nativeSolver.preparationWork(), work + admitted.size());
    }

    public static ProofSupportedOrdering load(EvolutionGenome genome, Model model) {
        return new ProofSupportedOrdering(genome, model);
    }
    public long loadWork() { return loadWork; }
    public long orderingLoadWork() { return ordered.loadWork(); }

    public static Fit fit(EvolutionGenome genome, List<CheckedSchemaTaskSolver.Task> tasks) {
        var snapshot = List.copyOf(tasks);
        for (var task : snapshot) {
            if (task.goal().objective() != NativeNodeCountObjective.INSTANCE)
                throw new IllegalArgumentException("native node-count lessons required");
        }
        var ordering = LearnedPrimitiveOrdering.fit(genome, snapshot);
        var training = groupRows(snapshot, ordering);
        var identities = new IdentityCost();
        var support = new TreeMap<String,Support>();
        long work = training.work();
        for (var entry : training.groups().entrySet()) {
            var counted = countSupport(entry.getValue(), identities, work);
            var bounds = counted.support();
            support.put(entry.getKey(), bounds);
            work = Math.addExact(counted.work(), (bounds.exact() ? 8L : 7L) + entry.getKey().length());
        }
        var lessons = training.rows().stream().map(TrainingRow::receipt).toList();
        return new Fit(new Model(ordering.model(), support), ordering,
            Math.addExact(work + 2L * training.rows().size(), identities.units), lessons);
    }

    private record TrainingGroups(List<TrainingRow> rows, Map<String,Group> groups, long work) {}
    private record CountedSupport(Support support, long work) {}

    private static TrainingGroups groupRows(List<CheckedSchemaTaskSolver.Task> snapshot,
            LearnedPrimitiveOrdering.Fit ordering) {
        var rows = new ArrayList<TrainingRow>();
        var groups = new TreeMap<String,Group>();
        long work = 4L + 2L * snapshot.size();
        for (int i = 0; i < snapshot.size(); i++) {
            var source = snapshot.get(i).source();
            var row = new TrainingRow(i, source, root(source), ordering.lessons().get(i));
            rows.add(row);
            work = Math.addExact(work, 6 + keyWork(source));
            if (row.proved || !row.solved) {
                var group = groups.computeIfAbsent(row.root, key -> new Group());
                group.rows.add(row);
                if (!row.solved) group.failureRows = Math.incrementExact(group.failureRows);
                work = Math.addExact(work, 3);
            }
        }
        return new TrainingGroups(rows, groups, work);
    }

    private static CountedSupport countSupport(Group group, IdentityCost identities, long work) {
        var successes = new HashMap<Shape,List<TrainingRow>>();
        int proved = 0;
        // The number of failed rows bounds the number of different failed sources.
        for (var row : group.rows) {
            work = Math.addExact(work, 1);
            if (row.proved && firstSource(row, successes, identities)) proved++;
            if (proved >= 2 && proved > group.failureRows) break;
        }
        boolean exact = proved < 2 || proved <= group.failureRows;
        int failures = group.failureRows;
        if (exact) {
            failures = 0;
            var failed = new HashMap<Shape,List<TrainingRow>>();
            for (var row : group.rows) {
                work = Math.addExact(work, 1);
                if (!row.solved && firstSource(row, failed, identities)) failures++;
            }
        }
        return new CountedSupport(new Support(proved, failures, exact), work);
    }

    /** The native equality test runs only in the sub-bucket with compatible immediate children. */
    private static boolean firstSource(TrainingRow row, Map<Shape,List<TrainingRow>> seen, IdentityCost cost) {
        long before = cost.units;
        Shape shape;
        if (row.source instanceof BinaryExpr binary) {
            shape = new Shape(row.root, root(binary.left()), root(binary.right()));
            cost.chargeIdentity(3 + keyWork(binary.left()) + keyWork(binary.right()));
        } else {
            shape = new Shape(row.root, null, null);
            cost.chargeIdentity(1);
        }
        cost.chargeIdentity(2);
        var bucket = seen.computeIfAbsent(shape, key -> new ArrayList<>());
        for (var earlier : bucket) {
            cost.chargeIdentity(1);
            if (ExpressionIdentity.same(cost, row.source, earlier.source)) {
                row.representative = earlier.index;
                row.identityWork = cost.units - before;
                return false;
            }
        }
        cost.chargeIdentity(2);
        bucket.add(row);
        row.representative = row.index;
        row.identityWork = cost.units - before;
        return true;
    }

    private static boolean validRoot(String root) {
        return switch (root) {
            case "ADD", "SUB", "MUL", "DIV", "POW", "VARIABLE", "NUMBER" -> true;
            default -> root.startsWith("FUNCTION:") && !root.substring("FUNCTION:".length()).isBlank();
        };
    }

    private static String root(Expr expression) {
        return switch (expression) {
            case BinaryExpr binary -> binary.operator().name();
            case FunctionExpr function -> "FUNCTION:" + function.name();
            case NumberExpr ignored -> "NUMBER";
            case VariableExpr ignored -> "VARIABLE";
        };
    }

    private static long keyWork(Expr expression) {
        // Binary and leaf keys are fixed symbols. Named functions also pay for constructing and hashing the text.
        return expression instanceof FunctionExpr f ? 2L * ("FUNCTION:".length() + f.name().length()) : 0;
    }

    public PrimitiveMethodSelector.Result solve(CheckedSchemaTaskSolver.Task task) { return run(task, null); }

    public PrimitiveMethodSelector.Result solveForced(CheckedSchemaTaskSolver.Task task, Method method) {
        return run(task, Objects.requireNonNull(method));
    }

    private PrimitiveMethodSelector.Result run(CheckedSchemaTaskSolver.Task task, Method forced) {
        long work = 1;
        Method method = Method.SHARED;
        if (task.goal().objective() == NativeNodeCountObjective.INSTANCE && !RetainedOperation.isObserved()) {
            work += 2 + keyWork(task.source());
            boolean admit = supported.contains(root(task.source()));
            method = forced == null ? (admit ? Method.ORDERED : Method.SHARED) : forced;
        }
        var remaining = CostAwareTacticRouter.remaining(task, work);
        var answer = method == Method.ORDERED ? ordered.solve(remaining) : nativeSolver.solveWithSharedNodeReceipts(remaining).evidence();
        return new PrimitiveMethodSelector.Result(work, method, answer, task.budget().totalWork(), task.goal().maximumOutputScore());
    }
}
