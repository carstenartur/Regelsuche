package de.regelsuche.evolution;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.equivalence.ExactPolynomialAnalysis;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.search.moves.MoveProvider;
import de.regelsuche.search.moves.MoveSearch;
import de.regelsuche.search.moves.SearchMove;
import de.regelsuche.search.moves.TypedMoveSearch;
import de.regelsuche.search.moves.TypedSourceOnlySearch;
import de.regelsuche.transform.RewriteKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class RankedPrimitiveSearchTest {
    private static final long WORK = 20_000;

    private static EvolutionGenome.RewriteGene gene(String id, String source, String target) {
        return new EvolutionGenome.RewriteGene(id, source, target, RewriteKind.SIMPLIFY, false, 0, 8, 32,
            List.of(), List.of(EvolutionGenome.EvidenceObligation.SEMANTIC_VALIDATION,
                EvolutionGenome.EvidenceObligation.COUNTEREXAMPLE_SEARCH,
                EvolutionGenome.EvidenceObligation.PROOF_OR_CERTIFICATE,
                EvolutionGenome.EvidenceObligation.HOLDOUT_EVALUATION));
    }

    private static EvolutionGenome inventory() {
        return TraceStrategyTransferExample.inventory().withRewrites(List.of(
            gene("double-right", "?A+?A", "?A*2"),
            gene("double-left", "?A+?A", "2*?A"),
            gene("cancel-equal", "?A-?A", "0")));
    }

    private static CheckedSchemaTaskSolver.Task task(String source, int depth, long work) {
        return new CheckedSchemaTaskSolver.Task(new ExpressionParser().parseExactTerm(source).expression(), List.of(),
            CheckedSchemaTaskSolver.Goal.atMostNodes(1), new MoveSearch.Budget(depth, depth, work, 64, work));
    }

    private static boolean solved(TypedSourceOnlySearch.Result result) {
        return result.search().outcome() == MoveSearch.Outcome.QUALITY_REACHED && result.outputScore() <= 1
            && result.withinBudget();
    }

    private static LearnedPrimitiveOrdering trained(EvolutionGenome genome) {
        var fit = LearnedPrimitiveOrdering.fit(genome,
            List.of(task("(a+a)-(a*2)", 2, WORK), task("(b+b)-(b*2)", 2, WORK)));
        assertTrue(fit.lessons().stream().allMatch(LearnedPrimitiveOrdering.Lesson::solved));
        return LearnedPrimitiveOrdering.load(genome, fit.model());
    }

    @Test void exploresAnotherRuleAfterTheLearnedFirstRuleLeadsToADeadEnd() {
        var genome = inventory();
        var learned = trained(genome);
        var query = task("(x+x)-(2*x)", 2, WORK);
        long unchangedLoad = learned.loadWork();
        var before = learned.solve(query);
        var exploring = learned.exploring();
        var result = exploring.solve(query);
        assertFalse(solved(before));
        assertTrue(solved(result));
        assertTrue(exploring.preparationWork() > 0);
        assertEquals(unchangedLoad, learned.loadWork());
        assertEquals(before, learned.solve(query));
        assertEquals(new ExpressionParser().parseExactTerm("0").expression(), result.incumbent().expression());
        new ExactPolynomialAnalysis().requireEquivalent(ExpressionFormatter.format(query.source()),
            ExpressionFormatter.format(result.incumbent().expression()));
        assertEquals(2, result.witness().size());
        assertEquals(result.witness().stream().mapToLong(step -> step.verification().work()).sum(), result.replayWork());
        var checker = TypedLearnedMoveInventory.primitives(genome).newTaskSolver().scopedTask(query).problem();
        for (var step : result.witness()) {
            assertEquals(SearchMove.SourceKind.PRIMITIVE, step.move().sourceKind());
            assertTrue(checker.verifier().verify(step.source(), step.move(), checker.context()).accepted());
        }
        assertFalse(result.search().completeBoundedRelation());
        assertEquals(result, learned.exploring().solve(query));
    }

    @Test void retainsLaterOccurrencesFromTheSameProvider() {
        var genome = inventory().withRewrites(List.of(gene("double-left", "?A+?A", "2*?A"),
            gene("cancel-equal", "?A-?A", "0")));
        var ordering = LearnedPrimitiveOrdering.untrained(genome);
        var query = task("((a+a)+(b+b))-((a+a)+(2*b))", 2, WORK);
        assertFalse(solved(ordering.solve(query)));
        var result = ordering.exploring().solve(query);
        assertTrue(solved(result));
        new ExactPolynomialAnalysis().requireEquivalent(ExpressionFormatter.format(query.source()),
            ExpressionFormatter.format(result.incumbent().expression()));
        assertEquals(2, result.witness().size());
        assertTrue(result.search().events().stream().filter(event -> event.source().searchDepth() == 0
            && event.move().ruleId().contains("double-left")).count() > 1);
    }

    @Test void respectsDepthAndWorkIncludingIndependentReplayAndKeepsNegativeControls() {
        var search = trained(inventory()).exploring();
        var query = task("(x+x)-(2*x)", 2, WORK);
        var reference = search.solve(query);
        assertTrue(solved(reference));
        long exact = reference.totalWork();
        assertTrue(reference.replayWork() > 0 && exact > reference.queryWork());
        assertTrue(solved(search.solve(task("(x+x)-(2*x)", 2, exact))));
        assertFalse(solved(search.solve(task("(x+x)-(2*x)", 2, exact - 1))));
        assertFalse(solved(search.solve(task("(x+x)-(2*x)", 1, WORK))));
        assertFalse(solved(search.solve(task("(x+x)-(3*x)", 2, WORK))));
        assertFalse(solved(search.solve(task("(x+x)-(2*x)", 2, 1))));
        assertTrue(search.solve(task("0", 2, WORK)).witness().isEmpty());
    }

    @Test void preservesCustomObjectiveFallback() {
        var genome = inventory();
        var source = task("x+x", 2, WORK);
        var query = new CheckedSchemaTaskSolver.Task(source.source(), List.of(),
            new CheckedSchemaTaskSolver.Goal(state -> new TypedSourceOnlySearch.Score(0, 1), 0), source.budget());
        assertEquals(TypedLearnedMoveInventory.primitives(genome).newTaskSolver().solve(query).evidence(),
            trained(genome).exploring().solve(query));
    }

    @Test void preservesThreadInterruptionBeforeSearchAndAfterCandidateGeneration() {
        var genome = inventory();
        var search = trained(genome).exploring();
        var query = task("(x+x)-(2*x)", 2, WORK);
        try {
            Thread.currentThread().interrupt();
            assertThrows(CancellationException.class, () -> search.solve(query));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
        var inventory = TypedLearnedMoveInventory.primitives(genome);
        var session = inventory.newSearchSession(false, 0, 0);
        var providers = new ArrayList<MoveProvider>();
        for (var original : inventory.primitiveProviders()) {
            providers.add(new TypedMoveSearch.TypedProvider() {
                @Override public Descriptor descriptor() { return original.descriptor(); }
                @Override public Batch candidates(de.regelsuche.search.moves.MoveState state,
                        de.regelsuche.search.moves.MoveContext context) {
                    var batch = original.candidates(state, context);
                    if (!batch.moves().isEmpty()) Thread.currentThread().interrupt();
                    return batch;
                }
            });
        }
        var interruptedSolver = new CheckedSchemaTaskSolver(
            new TypedLearnedMoveInventory.SearchSession(providers, List.of(), session.verifier()), null);
        var interrupted = new RankedPrimitiveSearch(interruptedSolver, providers, providers, Map.of());
        try {
            assertThrows(CancellationException.class, () -> interrupted.solve(query));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
        assertTrue(solved(search.solve(query)));
    }
}
