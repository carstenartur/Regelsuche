package de.regelsuche.search.strategy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.SearchHeuristic;
import de.regelsuche.transform.RewriteKind;
import de.regelsuche.transform.Transformation;
import java.util.List;
import java.util.Set;
import java.util.Comparator;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

/** Value equality alone does not determine the remaining exact-syntax transitions. */
class BestFirstSyntaxContinuationTest {
    private static final String ROOT = "(a + b) + (c + 0)";
    private static final String LEFT = "a + (b + (c + 0))";
    private static final String RIGHT = "(a + b) + c";
    private static final String FIRST = "(a + c) + b";
    private static final String SECOND = "a + (b + c)";
    private static final String TARGET = "c + (a + b)";

    @Test void exactSyntaxContinuationSurvivesEqualValueAndEqualApplicationSets() {
        var result = new BestFirstSearchStrategy().searchWithDiagnostics(problem());
        assertTrue(result.reached(), () -> result.states().stream().map(SearchState::expression).toList().toString());
        assertEquals(List.of(ROOT, LEFT, SECOND, TARGET), result.reachedState().path());
        var aliases = result.states().stream().filter(s -> Set.of(FIRST, SECOND).contains(s.expression())).toList();
        assertEquals(2, aliases.size());
        assertEquals(aliases.get(0).canonicalHash(), aliases.get(1).canonicalHash());
        assertEquals(aliases.get(0).appliedRuleApplications(), aliases.get(1).appliedRuleApplications());
    }

    @Test void stateLocalQuotientRetainsTheSamePrimitiveContinuation() {
        var result = new BestFirstSearchStrategy(BestFirstSearchStrategy.IdentityPolicy.CONTINUATION_QUOTIENT_V1)
                .searchWithDiagnostics(problem());
        assertTrue(result.reached());
        assertEquals(List.of(ROOT, LEFT, SECOND, TARGET), result.reachedState().path());
    }

    @Test void historicalControlsExplicitlyReproduceTheirOldCutoff() {
        for (var policy : List.of(BestFirstSearchStrategy.IdentityPolicy.APPLICATION_HISTORY_V1,
                BestFirstSearchStrategy.IdentityPolicy.ARENA_APPLICATION_HISTORY_V1)) {
            assertFalse(new BestFirstSearchStrategy(policy).searchWithDiagnostics(problem()).reached());
        }
    }

    @Test void aStarKeepsItsExactDefaultAndExplicitHistoricalCutoff() {
        var ordinary = new AStarSearchStrategy().searchWithExecutionDiagnostics(problem());
        var current = ordinary.search();
        var explicit = new AStarSearchStrategy(BestFirstSearchStrategy.IdentityPolicy.EXACT_STATE_V1)
                .searchWithDiagnostics(problem());
        assertEquals(BestFirstSearchStrategy.IdentityPolicy.EXACT_STATE_V1, ordinary.policy());
        assertTrue(current.reached());
        assertEquals(List.of(ROOT, LEFT, SECOND, TARGET), current.reachedState().path());
        assertEquals(current.states(), explicit.states());
        assertTrue(current.states().size() <= problem().heuristic().maxVisitedExpressions());
        var historical = new AStarSearchStrategy(BestFirstSearchStrategy.IdentityPolicy.APPLICATION_HISTORY_V1)
                .searchWithDiagnostics(problem());
        assertFalse(historical.reached());
        assertTrue(historical.states().size() <= problem().heuristic().maxVisitedExpressions());
    }

    @Test void pathAwareOrderingRetainsDistinctArrivalsAtTheSameExactExpression() {
        var problem = new SearchProblem(ROOT, expression -> switch (expression) {
            case ROOT -> List.of(move("associate", LEFT), move("remove-zero", RIGHT));
            case LEFT -> List.of(move("remove-zero", SECOND));
            case RIGHT -> List.of(move("associate", SECOND));
            case SECOND -> List.of(move("aa-decoy", FIRST), move("ab-decoy", "b + (a + c)"), move("zz-rotate", TARGET));
            default -> List.of();
        }, new ExpressionScorer(), new ExpressionCanonicalizer(), new SearchHeuristic(4, 30, 1, 4, 2, 10))
                .withTarget(SearchProblem.SearchTarget.syntaxExact(TARGET).withDistanceWeight(0));
        var result = new PathAwareOrder().searchWithDiagnostics(problem);
        assertTrue(result.reached());
        assertEquals(List.of(ROOT, LEFT, SECOND, TARGET), result.reachedState().path());
        assertEquals(2, result.states().stream().filter(s -> s.expression().equals(SECOND)).count());
    }

    private static final class PathAwareOrder extends BestFirstSearchStrategy {
        @Override protected List<Transformation> orderTransformations(SearchProblem problem, SearchState state,
                List<Transformation> moves, boolean target, ToIntFunction<Transformation> distance) {
            moves.sort(Comparator.comparing(t -> state.path().contains(LEFT) && t.transformedExpression().equals(TARGET)
                    ? "0" : t.rule()));
            return moves;
        }
    }

    private static SearchProblem problem() {
        return new SearchProblem(ROOT, expression -> switch (expression) {
            case ROOT -> List.of(move("associate", LEFT), move("remove-zero", RIGHT));
            case LEFT -> List.of(move("remove-zero", SECOND));
            case RIGHT -> List.of(move("associate", FIRST));
            case SECOND -> List.of(move("rotate", TARGET));
            default -> List.of();
        }, new ExpressionScorer(), new ExpressionCanonicalizer(), new SearchHeuristic(4, 20, 1, 4, 10, 10))
                .withTarget(SearchProblem.SearchTarget.syntaxExact(TARGET).withDistanceWeight(0));
    }

    private static Transformation move(String rule, String target) {
        return new Transformation(rule, target, RewriteKind.NORMALIZE, false, 0, true, rule);
    }
}
