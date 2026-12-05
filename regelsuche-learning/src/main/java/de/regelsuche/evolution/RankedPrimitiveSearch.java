package de.regelsuche.evolution;

import de.regelsuche.retention.RetainedOperation;
import de.regelsuche.search.moves.MoveContext;
import de.regelsuche.search.moves.MoveProvider;
import de.regelsuche.search.moves.MoveSearch;
import de.regelsuche.search.moves.MoveState;
import de.regelsuche.search.moves.MoveVerifier;
import de.regelsuche.search.moves.NativeNodeCountObjective;
import de.regelsuche.search.moves.SearchContinuationContract;
import de.regelsuche.search.moves.SearchMove;
import de.regelsuche.search.moves.StateValue;
import de.regelsuche.search.moves.TypedMoveSearch;
import de.regelsuche.search.moves.TypedSourceOnlySearch;
import de.regelsuche.search.program.CompiledAstReplayCodec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CancellationException;

/**
 * Optional provider ranking on the ordinary typed frontier. Unlike the greedy ordering,
 * every provider and every occurrence in its bounded batch remains available. Ranking
 * grants no mathematical authority and does not make the primitive batches exhaustive.
 */
public final class RankedPrimitiveSearch {
    private final CheckedSchemaTaskSolver solver;
    private final Map<String, Integer> initial;
    private final Map<String, Integer> unseen;
    private final Map<String, Map<String, Integer>> following;
    private final long preparationWork;

    RankedPrimitiveSearch(CheckedSchemaTaskSolver solver, List<MoveProvider> initial,
            List<MoveProvider> unseen, Map<String, List<MoveProvider>> following) {
        this.solver = Objects.requireNonNull(solver);
        var work = new CheckedSchemaSupport.Work();
        work.add(2);
        this.initial = ranks(initial, work);
        this.unseen = ranks(unseen, work);
        var rows = new HashMap<String, Map<String, Integer>>();
        for (var entry : following.entrySet()) {
            rows.put(entry.getKey(), ranks(entry.getValue(), work));
            work.add(3);
        }
        this.following = Map.copyOf(rows);
        work.add(1L + rows.size());
        preparationWork = work.units;
    }

    private static Map<String, Integer> ranks(List<MoveProvider> order, CheckedSchemaSupport.Work work) {
        var ranks = new HashMap<String, Integer>();
        work.add(1);
        for (int i = 0; i < order.size(); i++) {
            ranks.put(order.get(i).descriptor().id(), i);
            work.add(4);
        }
        work.add(1L + ranks.size());
        return Map.copyOf(ranks);
    }

    /** Additional rank-table construction; acquisition and LearnedPrimitiveOrdering.loadWork remain separate. */
    public long preparationWork() { return preparationWork; }

    /**
     * Query work includes ranking, search and fresh independent replay. Non-node-count goals
     * and native ownership observations retain the ordinary solver's existing fallback.
     * Interruption throws without returning a mathematical result or a complete aborted ledger.
     */
    public TypedSourceOnlySearch.Result solve(CheckedSchemaTaskSolver.Task task) {
        Objects.requireNonNull(task);
        checkInterrupted();
        var result = task.goal().objective() != NativeNodeCountObjective.INSTANCE || RetainedOperation.isObserved()
            ? solver.solve(task).evidence()
            : CompiledAstReplayCodec.withExpressionCache(256, 2_000_000, () -> search(task));
        checkInterrupted();
        return result;
    }

    private TypedSourceOnlySearch.Result search(CheckedSchemaTaskSolver.Task task) {
        var original = solver.scopedTask(task).problem();
        var count = new SubtreeNodeCounts();
        TypedSourceOnlySearch.Objective objective = state -> {
            checkInterrupted();
            var size = count.evaluate(state);
            return new TypedSourceOnlySearch.Score(size.value(), Math.addExact(size.work(), 1));
        };
        TypedMoveSearch.Verifier verifier = (state, move, context) -> {
            checkInterrupted();
            var checked = original.verifier().verify(state, move, context);
            return new MoveVerifier.Verification(checked.accepted(), Math.addExact(checked.work(), 1),
                checked.receipts(), checked.reason());
        };
        var problem = new TypedMoveSearch.Problem(original.source(), original.context(), original.providers(),
            new Ranking(), verifier, original.stateScore(), original.mode(), MoveSearch.Scheduling.STAGED,
            original.budget(), (state, context) -> {
                var size = objective.evaluate(state);
                return new StateValue.Assessment(Math.toIntExact(size.value()), -size.value(), size.work(), 0, Map.of());
            });
        return new TypedSourceOnlySearch().searchUntil(problem, objective, task.goal().maximumOutputScore(),
            SearchContinuationContract.PATH_SENSITIVE);
    }

    /** A query-local counter; the picker drains all provider-ranking work once per state. */
    private final class Ranking implements TypedMoveSearch.TypedPolicy {
        private long work = 1;

        @Override public double providerScore(MoveProvider.Descriptor provider, MoveState state, MoveContext context) {
            checkInterrupted();
            work = Math.addExact(work, 3);
            var order = initial;
            if (state.searchDepth() != 0) {
                order = following.getOrDefault(state.previousRule(), unseen);
                work = Math.addExact(work, 2);
            }
            work = Math.addExact(work, 2);
            return -order.get(provider.id());
        }

        @Override public long contextWork(MoveState state, MoveContext context) {
            checkInterrupted();
            long charged = Math.addExact(work, 1);
            work = 0;
            return charged;
        }

        @Override public double score(SearchMove move, MoveState state, MoveContext context) {
            // The common picker already charges this one per-candidate ordering inspection.
            checkInterrupted();
            return 0;
        }
    }

    private static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("ranked primitive search interrupted");
    }
}
