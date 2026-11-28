package de.regelsuche.evolution;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.search.moves.MoveSearch;
import de.regelsuche.search.moves.SearchMove;
import de.regelsuche.search.moves.TypedSourceOnlySearch;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PrimitiveMethodSelectorTest {
    private static final EvolutionGenome GENOME = TraceStrategyTransferExample.inventory();

    private static CheckedSchemaTaskSolver.Task task(String source, int bound, long cap) {
        return new CheckedSchemaTaskSolver.Task(new ExpressionParser().parseExactTerm(source).expression(),List.of(),
            CheckedSchemaTaskSolver.Goal.atMostNodes(bound),new MoveSearch.Budget(32,32,200_000,512,cap));
    }

    @Test void pairedTrainingPaysForFailureAndActuallyRepeatsTheDerivedChallenges() {
        var lessons = List.of(task("a+0",1,8192),task("b+0",1,8192),task("c*(d-e)+c*e",3,8192));
        var ordering = LearnedPrimitiveOrdering.fit(GENOME,lessons).model();
        var calibration = List.of(task("(x+0)*1",1,8192),task("y+0",1,8192),task("r*(u-v)+r*v",3,8192),
            task("z+q",1,8192));
        var ordinary = PrimitiveMethodSelector.fit(GENOME,ordering,calibration);
        var successes = PrimitiveMethodSelector.fitSuccessfulOnly(GENOME,ordering,calibration);
        assertEquals(ordinary.trials(),successes.trials());
        var failed = ordinary.trials().getLast();
        assertFalse(failed.shared().solved());
        assertFalse(failed.ordered().solved());
        assertTrue(failed.shared().work() > 0 && failed.ordered().work() > 0);
        assertTrue(ordinary.work() > ordinary.trials().stream().mapToLong(r -> r.shared().work() + r.ordered().work()).sum());
        var challenging = PrimitiveMethodSelector.fitWithBudgetChallenges(GENOME,ordering,calibration,2);
        assertEquals(ordinary.trials(),challenging.trials().subList(0,calibration.size()));
        assertTrue(challenging.trials().size() > calibration.size());
        assertTrue(challenging.work() > ordinary.work());
        boolean distinct = false;
        for (var trial : challenging.trials().subList(calibration.size(),challenging.trials().size())) {
            var source = ordinary.trials().get(trial.sourceTrial());
            assertEquals(Math.min(source.shared().work(),source.ordered().work()) + trial.routingReserve(),trial.cap());
            assertTrue(trial.cap() < source.cap());
            distinct |= trial.shared().solved() != trial.ordered().solved();
        }
        assertTrue(distinct,"at least one new paid trial must distinguish the methods");
        var budgetOnly = PrimitiveMethodSelector.fitBudgetOnly(GENOME,ordering,calibration);
        assertTrue(budgetOnly.trials().stream().allMatch(t -> t.features().root() == 0 && t.routingReserve() == 3));
    }

    @Test void bothPaidForcedArmsTraverseTheSameTreeAndRespectTheOriginalCap() {
        var neutral = new LearnedPrimitiveOrdering.Model(GENOME.contentHash(),Map.of());
        var leaf = new PrimitiveMethodSelector.Decision(PrimitiveMethodSelector.Method.SHARED,null,0,null,null);
        var second = new PrimitiveMethodSelector.Decision(null,PrimitiveMethodSelector.Feature.RIGHT,2,leaf,leaf);
        var decision = new PrimitiveMethodSelector.Decision(null,PrimitiveMethodSelector.Feature.LEFT,1,second,second);
        var selector = PrimitiveMethodSelector.load(GENOME,new PrimitiveMethodSelector.Model(neutral,decision));
        var shared = TypedLearnedMoveInventory.primitives(GENOME).newTaskSolver();
        var example = task("x+0",1,8192);
        long exact = shared.solveWithSharedNodeReceipts(example).evidence().totalWork() + 5;
        var within = selector.solve(task("x+0",1,exact));
        assertTrue(within.solved());
        assertEquals(exact,within.totalWork());
        assertEquals(5,within.selectionWork());
        assertFalse(selector.solve(task("x+0",1,exact - 1)).solved());
        for (var method : PrimitiveMethodSelector.Method.values()) {
            var forced = selector.solveForced(example,method);
            assertEquals(within.selectionWork(),forced.selectionWork());
            assertEquals(method,forced.method());
            assertTrue(forced.solved());
            assertTrue(forced.evidence().witness().stream().allMatch(step ->
                step.move().sourceKind() == SearchMove.SourceKind.PRIMITIVE && step.verification().accepted()));
            assertTrue(forced.evidence().replayWork() > 0);
        }
        var custom = new CheckedSchemaTaskSolver.Task(example.source(),List.of(),
            new CheckedSchemaTaskSolver.Goal(s -> new TypedSourceOnlySearch.Score(0,1),0),example.budget());
        assertEquals(PrimitiveMethodSelector.Method.SHARED,selector.solveForced(custom,PrimitiveMethodSelector.Method.ORDERED).method());
        assertFalse(selector.solve(task("x+0",1,1)).solved());
        var tooDeep = new PrimitiveMethodSelector.Decision(null,PrimitiveMethodSelector.Feature.BUDGET,5,decision,leaf);
        assertThrows(IllegalArgumentException.class, () -> PrimitiveMethodSelector.load(GENOME,
            new PrimitiveMethodSelector.Model(neutral,tooDeep)));
        var incompatible = new LearnedPrimitiveOrdering.Model("other",Map.of());
        assertThrows(IllegalArgumentException.class, () -> PrimitiveMethodSelector.load(GENOME,
            new PrimitiveMethodSelector.Model(incompatible,leaf)));
    }
}
