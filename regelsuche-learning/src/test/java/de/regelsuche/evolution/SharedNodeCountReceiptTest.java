package de.regelsuche.evolution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.retention.RetainedGraph;
import de.regelsuche.retention.RetainedOperation;
import de.regelsuche.search.moves.MoveSearch;
import de.regelsuche.search.moves.NativeNodeCountObjective;
import de.regelsuche.search.moves.TypedMoveSearch;
import de.regelsuche.search.moves.TypedSourceOnlySearch;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SharedNodeCountReceiptTest {
    @Test void chargesConstructionPublicationReadsAndInterveningExpressions() {
        var root = state("x*(y+2)");
        var other = state("t");
        var equal = state("x*(y+2)");
        var receipt = new SharedNodeCountReceipt();
        assertEquals(new TypedSourceOnlySearch.Score(5, 7), receipt.assess(root));
        assertEquals(new TypedSourceOnlySearch.Score(5, 1), receipt.evaluate(root));
        assertEquals(new TypedSourceOnlySearch.Score(1, 2), receipt.assess(other));
        assertEquals(new TypedSourceOnlySearch.Score(5, 7), receipt.evaluate(root));
        assertEquals(new TypedSourceOnlySearch.Score(5, 7), receipt.evaluate(equal));
        assertEquals(new TypedSourceOnlySearch.Score(5, 1), receipt.evaluate(equal));
        assertEquals(new TypedSourceOnlySearch.Score(5, 8), new SharedNodeCountReceipt().evaluate(root));
    }

    @Test void exactBudgetLeavesFiveUnitsForDispatchAndFreshWitnessReplay() {
        // Previously published case E9, with the variable names and stage order preserved.
        String expression = "((h+110010)-(b*(f*q+k*q)+a*(e*p+j*p)+c*(g*r+l*r)))^2";
        var task = task(expression, CheckedSchemaTaskSolver.Goal.atMostNodes(29), 256);
        var nativeSolver = TypedLearnedMoveInventory.primitives(TraceStrategyTransferExample.inventory()).newTaskSolver();
        var previous = nativeSolver.solveWithSharedNodeCounts(task);
        assertTrue(previous.solved());
        assertEquals(256, previous.evidence().totalWork());
        var exact = nativeSolver.solveWithSharedNodeReceipts(CostAwareTacticRouter.remaining(task, 5));
        assertTrue(exact.solved());
        assertEquals(239, exact.evidence().queryWork());
        assertEquals(12, exact.evidence().replayWork());
        assertEquals(previous.evidence().witness(), exact.evidence().witness());
        var shortBudget = nativeSolver.solveWithSharedNodeReceipts(CostAwareTacticRouter.remaining(task, 6));
        assertFalse(shortBudget.solved());
    }

    @Test void preservesCustomScoresObservedScratchAndProofOfExhaustion() {
        var session = new TypedLearnedMoveInventory.SearchSession(List.of(), List.of(),
            (state, move, context) -> { throw new AssertionError("unexpected move"); });
        var solver = new CheckedSchemaTaskSolver(session, null);
        var goals = List.of(CheckedSchemaTaskSolver.Goal.atMostNodes(1), new CheckedSchemaTaskSolver.Goal(
            state -> new TypedSourceOnlySearch.Score(31, 2), 1));
        for (var goal : goals) {
            var task = task("x+y", goal, 4096);
            var normal = solver.solve(task);
            var result = solver.solveWithSharedNodeReceipts(task);
            assertEquals(normal.evidence().outputScore(), result.evidence().outputScore());
            assertEquals(MoveSearch.Outcome.BOUNDED_EXHAUSTED, result.evidence().search().outcome());
            assertTrue(result.evidence().search().completeBoundedRelation());
            if (goal.objective() != NativeNodeCountObjective.INSTANCE)
                assertEquals(normal.evidence().totalWork(), result.evidence().totalWork());
            try (var scope = RetainedOperation.open(new RetainedOperation.Sink() {
                @Override public void executionWork(long units) {}
                @Override public void validationWork(long units) {}
                @Override public void checkpoint() {}
                @Override public void retainedReferences(RetainedGraph.Visitor visitor) {}
            })) {
                assertEquals(solver.solve(task).evidence().totalWork(), solver.solveWithSharedNodeReceipts(task).evidence().totalWork());
            }
        }
    }

    private static TypedMoveSearch.State state(String expression) {
        return new TypedMoveSearch.State(new ExpressionParser().parseExactTerm(expression).expression(),
            0, 0, "", List.of(), Set.of(), 0);
    }

    private static CheckedSchemaTaskSolver.Task task(String expression, CheckedSchemaTaskSolver.Goal goal, long cap) {
        return new CheckedSchemaTaskSolver.Task(state(expression).expression(), List.of(), goal,
            new MoveSearch.Budget(32, 32, 200_000, 512, cap));
    }
}
