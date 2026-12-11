package de.regelsuche.search.strategy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.SearchHeuristic;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.transform.OccurrenceAwareAstRewriteTransformationEngine;
import de.regelsuche.transform.Transformation;
import de.regelsuche.transform.TransformationEngine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class BeamPendingCandidatesTest {
    private static final String ROOT = "(x + 0) * 1";
    private static final Set<String> RULES = Set.of("ast_add_zero_right", "ast_multiply_one_right");

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4})
    void identicalPendingCandidatesDoNotSpendAnotherAdmissionSlot(int copies) {
        assertSameSuccessors(copies, 2, 8);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4})
    void identicalPendingCandidatesDoNotOccupyAnotherBeamSlot(int copies) {
        assertSameSuccessors(copies, 10, 2);
    }

    @ParameterizedTest
    @CsvSource({"1,2,8", "2,2,8", "4,2,8", "1,10,2", "2,10,2", "4,10,2"})
    void historicalControlRetainsItsOriginalAdmissionAndWidthBehavior(int copies, int limit, int width) {
        var states = BeamSearchStrategy.withHistoricalCanonicalIdentity().search(problem(copies, limit, width));
        assertEquals(copies == 1 ? List.of(ROOT, "x * 1", "x + 0") : List.of(ROOT, "x * 1"),
                states.stream().map(SearchState::expression).toList());
        replay(states, false);
    }

    @Test
    void differentPrimitivePathsToTheSameSyntaxRemainSeparate() {
        var problem = new SearchProblem(ROOT, engine(true), new ExpressionScorer(), new ExpressionCanonicalizer(),
                new SearchHeuristic(2, 20, 1, 0, 8, 8));
        var states = new BeamSearchStrategy().search(problem);
        var arrivals = states.stream().filter(state -> state.expression().equals("x")).toList();
        assertEquals(2, arrivals.size());
        assertEquals(Set.of(List.of(ROOT, "x * 1", "x"), List.of(ROOT, "x + 0", "x")),
                Set.copyOf(arrivals.stream().map(SearchState::path).toList()));
        assertNotEquals(arrivals.getFirst(), arrivals.getLast());
        replay(states, true);
    }

    private static void assertSameSuccessors(int copies, int limit, int width) {
        var expected = new BeamSearchStrategy().search(problem(1, limit, width));
        var actual = new BeamSearchStrategy().search(problem(copies, limit, width));
        assertEquals(List.of(ROOT, "x * 1", "x + 0"), actual.stream().map(SearchState::expression).toList());
        assertEquals(expected, actual, "Repeated identical proposals must preserve the same admitted states and paths");
        assertEquals(actual.get(1).canonicalHash(), actual.get(2).canonicalHash(),
                "Different exact syntax with the same mathematical value must still occupy separate slots");
        replay(actual, false);
    }

    private static SearchProblem problem(int copies, int limit, int width) {
        var producer = engine(false);
        TransformationEngine repeated = expression -> {
            var moves = new ArrayList<>(producer.transform(expression));
            moves.sort(Comparator.comparing(Transformation::rule));
            if (!expression.equals(ROOT) || moves.isEmpty()) return moves;
            var result = new ArrayList<Transformation>();
            for (int copy = 1; copy < copies; copy++) result.add(moves.getFirst());
            result.addAll(moves);
            return result;
        };
        return new SearchProblem(ROOT, repeated, new ExpressionScorer(), new ExpressionCanonicalizer(),
                new SearchHeuristic(1, 20, 1, 0, limit, width));
    }

    private static AstRewriteTransformationEngine engine(boolean occurrenceAware) {
        var rules = AstRewriteTransformationEngine.defaultRules().stream().filter(rule -> RULES.contains(rule.id())).toList();
        return occurrenceAware ? new OccurrenceAwareAstRewriteTransformationEngine(rules)
                : new AstRewriteTransformationEngine(rules);
    }

    private static void replay(List<SearchState> states, boolean occurrenceAware) {
        var independent = engine(occurrenceAware);
        for (var state : states) {
            var replayed = new ArrayList<Transformation>();
            for (int index = 0; index < state.transformations().size(); index++) {
                var step = state.transformations().get(index);
                var fresh = independent.transform(state.path().get(index)).stream().filter(step::equals).findFirst().orElseThrow();
                assertEquals(state.path().get(index + 1), fresh.transformedExpression());
                assertTrue(RULES.contains(fresh.rule()));
                replayed.add(fresh);
            }
            state.recordedExecution().orElseThrow().requireReplay(ROOT, replayed);
        }
    }
}
