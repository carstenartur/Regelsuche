package de.regelsuche.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.assumption.AssumptionSignature;
import de.regelsuche.benchmark.CandidateIndependentReusableMacroAdapter.EvaluationTask;
import de.regelsuche.benchmark.CandidateIndependentReusableMacroAdapter.SearchRun;
import de.regelsuche.benchmark.CandidateIndependentMacroReplayAdapter.ReplayTrace;
import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.math.algorithms.equivalence.RationalFunctionNormalFormEquivalenceService;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.SearchHeuristic;
import de.regelsuche.search.strategy.BestFirstSearchStrategy;
import de.regelsuche.search.strategy.BestFirstSearchStrategy.IdentityPolicy;
import de.regelsuche.search.strategy.SearchProblem;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.transform.AstRewriteTransformationEngines;
import de.regelsuche.transform.RewriteRule;
import de.regelsuche.transform.TransformationEngine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MacroSearchIdentityCompatibilityTest {
    @Test
    void ordinaryAndHistoricalAdaptersFollowSeparateDirectSearches() throws Exception {
        var mapping = frozenPrimitiveMapping();
        for (EvaluationTask task : List.of(
                task("x", "1", "x+1", 1600), task("y", "2", "y+2", 1600))) {
            SearchRun current = new CandidateIndependentReusableMacroAdapter(mapping).baseline(task).run();
            SearchRun historical = CandidateIndependentReusableMacroAdapter.historicalReplay(mapping).baseline(task).run();
            assertMatchesReference(task, mapping, IdentityPolicy.EXACT_STATE_V1, current);
            assertMatchesReference(task, mapping, IdentityPolicy.APPLICATION_HISTORY_V1, historical);
            assertEquals(current, new CandidateIndependentMacroUtilityEvaluator(mapping).baseline(task).run());
            assertNotEquals(current, historical, "The original and current controllers explore different bounded paths");
            assertFalse(current.success());
            assertFalse(historical.success());
        }
    }

    @Test
    void explicitHistoricalReplayDoesNotIncreaseTheTaskBudget() throws Exception {
        var mapping = frozenPrimitiveMapping();
        EvaluationTask task = task("x", "1", "x+1", 5);
        for (var adapter : List.of(new CandidateIndependentReusableMacroAdapter(mapping),
                CandidateIndependentReusableMacroAdapter.historicalReplay(mapping))) {
            SearchRun result = adapter.baseline(task).run();
            assertEquals(5, result.expandedStates());
            assertTrue(result.budgetExhausted());
            assertFalse(result.success());
        }
    }

    @Test
    void cachedBaselineCannotCrossTheSearchIdentityBoundary() throws Exception {
        var mapping = frozenPrimitiveMapping();
        var current = new CandidateIndependentReusableMacroAdapter(mapping);
        var historical = CandidateIndependentReusableMacroAdapter.historicalReplay(mapping);
        var formation = current.form(List.of(
            new ReplayTrace("one", "(x+1)^2", "x^2+2*x+1",
                List.of("ast_power_expand", "ast_distribute", "ast_collect_like_terms"), List.of()),
            new ReplayTrace("two", "(y+2)^2", "y^2+4*y+4",
                List.of("ast_power_expand", "ast_distribute", "ast_collect_like_terms"), List.of())));
        assertEquals(CandidateIndependentReusableMacroAdapter.FormationStatus.SELECTED, formation.status());
        EvaluationTask task = task("x", "1", "x+1", 1600);
        var currentBaseline = current.baseline(task);
        var historicalBaseline = historical.baseline(task);
        assertThrows(IllegalArgumentException.class, () -> current.evaluate(task, formation, historicalBaseline));
        assertThrows(IllegalArgumentException.class, () -> historical.evaluate(task, formation, currentBaseline));
    }

    private static EvaluationTask task(String variable, String root, String target, int states) {
        String square = root.equals("1") ? "1" : "4";
        return new EvaluationTask("domain-" + variable, "((" + variable + "^2-" + square + ")/("
            + variable + "-" + root + "))+0", target, List.of(variable + " != " + root), 7, states);
    }

    private static void assertMatchesReference(EvaluationTask task, Map<String, List<String>> mapping,
            IdentityPolicy policy, SearchRun actual) {
        TransformationEngine reference = referenceEngine(task, mapping);
        var problem = new SearchProblem(task.source(), reference, new ExpressionScorer(),
            new ExpressionCanonicalizer(), new SearchHeuristic(task.maxDepth(), task.maxExpandedStates(),
                1, task.maxDepth(), 120, 120)).withTarget(task.target());
        var result = new BestFirstSearchStrategy(policy).searchWithDiagnostics(problem);
        var retained = result.reached() ? result.reachedState() : result.bestState();
        assertEquals(result.reached(), actual.success());
        assertEquals(result.metrics().exploredStates(), actual.expandedStates());
        assertEquals(result.metrics().generatedTransformations(), actual.generatedCandidates());
        assertEquals(retained.path(), actual.path());
        assertEquals(retained.appliedRuleIds(), actual.ruleIds());
        assertTrue(actual.expandedStates() <= task.maxExpandedStates());
    }

    private static TransformationEngine referenceEngine(EvaluationTask task, Map<String, List<String>> mapping) {
        var allowed = mapping.values().stream().flatMap(List::stream).toList();
        var rules = AstRewriteTransformationEngine.defaultRules().stream()
            .filter(rule -> allowed.contains(rule.id())).sorted(Comparator.comparing(RewriteRule::id)).toList();
        var matcher = AstRewriteTransformationEngines.reference(rules, 16, 120);
        var assumptions = AssumptionSignature.ofExpressions(task.assumptions()).normalizedAssumptions();
        var oracle = new RationalFunctionNormalFormEquivalenceService();
        return expression -> matcher.transform(expression).stream()
            .filter(step -> assumptions.containsAll(
                AssumptionSignature.ofExpressions(step.assumptions()).normalizedAssumptions()))
            .filter(step -> oracle.evaluate(expression, step.transformedExpression(), task.assumptions()).status()
                == RationalFunctionNormalFormEquivalenceService.Status.CONFIRMED)
            .toList();
    }

    private static Map<String, List<String>> frozenPrimitiveMapping() throws Exception {
        for (Path root = Path.of("").toAbsolutePath(); root != null; root = root.getParent()) {
            Path path = root.resolve("research/benchmarks/candidate-independent/macro-primitives.json");
            if (Files.isRegularFile(path)) {
                return CandidateIndependentReusableMacroBatchMain.operationRules(
                    CandidateIndependentReusableMacroBatchMain.readObject(path));
            }
        }
        throw new IllegalStateException("frozen primitive profile absent");
    }
}
