package de.regelsuche.benchmark;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.math.algorithms.equivalence.ExactPolynomialAnalysis;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.SearchHeuristic;
import de.regelsuche.search.strategy.BestFirstSearchStrategy;
import de.regelsuche.search.strategy.BestFirstSearchStrategy.IdentityPolicy;
import de.regelsuche.search.strategy.SearchProblem;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.transform.AstRewriteTransformationEngines;
import de.regelsuche.transform.DifferenceOfSquaresPreparationOperator;
import de.regelsuche.transform.HypothesisTransformationEngine;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Public bounded control: correctness-preserving identities need not improve finite-budget discovery. */
class BestFirstIdentityTradeoffTest {
    @Test void retainsTheDeclaredHistoricalBudgetTradeoff() {
        var fixture = HistoricalRediscoveryCorpus.load().cases().stream()
                .filter(c -> c.id().equals("sophie-germain")).findFirst().orElseThrow();
        String source = ExpressionFormatter.format(new ExpressionParser().parseTerm(fixture.source()));
        var matcher = new HistoricalRediscoveryMatch();
        for (var policy : List.of(IdentityPolicy.EXACT_STATE_V1, IdentityPolicy.APPLICATION_HISTORY_V1,
                IdentityPolicy.CONTINUATION_QUOTIENT_V1)) {
            var engine = new HypothesisTransformationEngine(
                AstRewriteTransformationEngines.production(AstRewriteTransformationEngine.defaultRules(), 128,
                    Math.max(200, fixture.maxCandidatesPerState() * 2)),
                List.of(new DifferenceOfSquaresPreparationOperator(8)), 16);
            var problem = new SearchProblem(source, engine, new ExpressionScorer(), new ExpressionCanonicalizer(),
                new SearchHeuristic(fixture.searchMaxDepth(), fixture.searchMaxVisitedStates(), 1,
                    fixture.maxExpandingSteps(), fixture.maxCandidatesPerState(), fixture.beamWidth()));
            var run = new BestFirstSearchStrategy(policy).searchWithExecutionDiagnostics(problem);
            var match = matcher.find(fixture, fixture.target(), run.search().states());
            System.out.println("IDENTITY_TRADEOFF policy=" + policy + " states=" + run.search().states().size()
                + " reached=" + match.isPresent() + " depth=" + match.map(s -> s.depth()).orElse(-1));
            assertNull(problem.target(), "Generation and search must receive no historical target");
            assertTrue(run.search().states().size() <= fixture.searchMaxVisitedStates());
            if (policy == IdentityPolicy.EXACT_STATE_V1) {
                assertTrue(match.isEmpty(), "The conservative default retains the observed finite-budget miss");
                assertEquals(fixture.searchMaxVisitedStates(), run.search().states().size());
            } else {
                var state = match.orElseThrow();
                assertEquals(2, state.depth());
                assertNotEquals(source, state.expression());
                assertEquals(state.depth(), state.transformations().size());
                var reference = new HypothesisTransformationEngine(
                    AstRewriteTransformationEngines.reference(AstRewriteTransformationEngine.defaultRules(), 128,
                        Math.max(200, fixture.maxCandidatesPerState() * 2)),
                    List.of(new DifferenceOfSquaresPreparationOperator(8)), 16);
                for (int i = 0; i < state.depth(); i++) {
                    var step = state.transformations().get(i);
                    assertEquals(state.path().get(i + 1), step.transformedExpression());
                    assertTrue(reference.transform(state.path().get(i)).contains(step),
                        "A separately constructed reference matcher must replay every retained edge");
                }
                var polynomial = new ExactPolynomialAnalysis();
                assertEquals(polynomial.normalForm(source), polynomial.normalForm(state.expression()));
            }
        }
    }
}
