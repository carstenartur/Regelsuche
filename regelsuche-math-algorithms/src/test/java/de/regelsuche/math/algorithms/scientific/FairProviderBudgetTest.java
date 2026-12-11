package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class FairProviderBudgetTest {
    private static final ScientificFormula USEFUL = input(0).sin().exp();

    @Test void laterUsefulProviderRecoversAfterRealEvaluationStarvationInEitherOrder() {
        var allowance = budget(16, 2_000);
        for (boolean reverse : List.of(false, true)) {
            var sequential = search(allowance, orderedProviders(reverse), Optional.empty());
            var fair = search(allowance.withAllocation(EquationCandidateBudget.Allocation.FAIR),
                    orderedProviders(reverse), Optional.empty());
            assertEquals(reverse, hasUseful(sequential.result));
            assertTrue(hasUseful(fair.result));
            assertTrue(evaluations(sequential) <= allowance.maxEvaluations());
            assertTrue(evaluations(fair) <= allowance.maxEvaluations());
            assertTrue(proposed(fair) <= allowance.maxCandidates());
            assertTrue(stage(fair, "provider_irrelevant").evaluations() <= 1_000);
            assertTrue(stage(fair, "provider_useful").evaluations() <= 1_000);
            var recovered = fair.result.models().stream().filter(m -> m.family().equals("provider_useful")).findFirst().orElseThrow();
            for (double[] row : rows()) assertEquals(USEFUL.applyAsDouble(row), recovered.predict(row), 1e-12);
        }
    }

    @Test void duplicateAttemptsCannotConsumeALaterProvidersCandidateReservation() {
        var providers = List.of(provider("a", Collections.nCopies(20, input(0))),
                provider("b", List.of(USEFUL)));
        var sequential = search(budget(4, 20_000), providers, Optional.empty());
        var fair = search(budget(4, 20_000).withAllocation(EquationCandidateBudget.Allocation.FAIR), providers, Optional.empty());
        assertEquals(4, proposed(sequential));
        assertTrue(sequential.result.models().stream().noneMatch(m -> m.family().equals("provider_b")));
        assertEquals(2, stage(fair, "provider_a").proposed());
        assertEquals(1, stage(fair, "provider_b").accepted());
        assertEquals(3, proposed(fair));
    }

    @Test void stableIdRemaindersAndZeroSharesAreIndependentOfProviderOrder() {
        for (var order : List.of(List.of("c", "b", "a"), List.of("a", "c", "b"))) {
            var contexts = new LinkedHashMap<String, EquationCandidateBudget>();
            var providers = order.stream().map(id -> observing(id, List.of(USEFUL), contexts)).toList();
            var result = search(budget(1, 3_002).withAllocation(EquationCandidateBudget.Allocation.FAIR), providers, Optional.empty());
            assertEquals(List.of("a"), new ArrayList<>(contexts.keySet()));
            assertEquals(1, contexts.get("a").maxCandidates());
            assertEquals(1_001, contexts.get("a").maxEvaluations());
            assertEquals(1, proposed(result));
            assertEquals(EquationSearchDiagnostics.Termination.CANDIDATE_LIMIT, result.result.termination());
        }
    }

    @Test void unusedReservationsAreNotTransferredOrUsedToRestartProviders() {
        var contexts = new LinkedHashMap<String, EquationCandidateBudget>();
        var calls = new AtomicInteger();
        var empty = observing("a", List.of(), contexts);
        EquationCandidateProvider busy = new EquationCandidateProvider() {
            @Override public String id() { return "b"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                calls.incrementAndGet();
                contexts.put(id(), context.budget());
                return irrelevant();
            }
        };
        var result = search(budget(16, 2_000).withAllocation(EquationCandidateBudget.Allocation.FAIR), List.of(empty, busy), Optional.empty());
        assertEquals(1, calls.get());
        assertEquals(8, contexts.get("b").maxCandidates());
        assertEquals(1_000, contexts.get("b").maxEvaluations());
        assertTrue(evaluations(result) <= 1_000);
        assertEquals(0, stage(result, "provider_a").evaluations());
        assertEquals(EquationSearchDiagnostics.Termination.COMPLETED, result.result.termination());
    }

    @Test void zeroEvaluationSharesSkipOnlyTheUnfundedStages() {
        var contexts = new LinkedHashMap<String, EquationCandidateBudget>();
        var providers = List.of("c", "b", "a").stream().map(id -> observing(id, List.of(), contexts)).toList();
        var result = search(budget(12, 2).withAllocation(EquationCandidateBudget.Allocation.FAIR), providers, Optional.empty());
        assertEquals(List.of("b", "a"), new ArrayList<>(contexts.keySet()));
        assertEquals(1, contexts.get("a").maxEvaluations());
        assertEquals(1, contexts.get("b").maxEvaluations());
        assertEquals(0, evaluations(result));
        assertEquals(EquationSearchDiagnostics.Termination.COMPLETED, result.result.termination());
    }

    @Test void fairReservationsAndFeedbackCannotDependOnHoldoutLabels() {
        var x = rows();
        var y = values(x);
        var changed = y.clone();
        int[][] folds = ValidationDesign.split(x);
        for (int fold = 1; fold < folds.length; fold++) for (int row : folds[fold]) changed[row] += 100 + row;
        var contexts = new ArrayList<EquationCandidateContext>();
        var feedback = new ArrayList<EquationCandidateFeedback>();
        EquationCandidateProvider observing = new EquationCandidateProvider() {
            @Override public String id() { return "useful"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                contexts.add(context);
                return List.of(USEFUL);
            }
            @Override public void observe(EquationCandidateFeedback result) { feedback.add(result); }
        };
        var providers = List.of(provider("irrelevant", irrelevant()), observing);
        var allowance = budget(16, 2_000).withAllocation(EquationCandidateBudget.Allocation.FAIR);
        ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), providers, allowance);
        ScientificEquationSearch.discoverWithOptions(x, changed, EquationSearchOptions.standard(), providers, allowance);
        assertEquals(2, contexts.size());
        assertEquals(contexts.get(0).budget(), contexts.get(1).budget());
        assertArrayEquals(contexts.get(0).targets(), contexts.get(1).targets());
        assertEquals(contexts.get(0).seeds().stream().map(ScientificFormula::expression).toList(),
                contexts.get(1).seeds().stream().map(ScientificFormula::expression).toList());
        assertEquals(feedback.get(0).fit().evaluations(), feedback.get(1).fit().evaluations());
        assertEquals(feedback.get(0).fit().fittingNmse(), feedback.get(1).fit().fittingNmse());
        assertEquals(feedback.get(0).fit().model().orElseThrow().expression(), feedback.get(1).fit().model().orElseThrow().expression());
    }

    @Test void failedCallbacksAndObserversDoNotStealAnotherReservationOrExposeMessages() {
        var contexts = new LinkedHashMap<String, EquationCandidateBudget>();
        EquationCandidateProvider broken = new EquationCandidateProvider() {
            @Override public String id() { return "broken"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                throw new IllegalStateException("private credential");
            }
        };
        EquationCandidateProvider observer = new EquationCandidateProvider() {
            @Override public String id() { return "observer"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return List.of(input(0)); }
            @Override public void observe(EquationCandidateFeedback feedback) { throw new IllegalStateException("private credential"); }
        };
        var result = search(budget(12, 3_000).withAllocation(EquationCandidateBudget.Allocation.FAIR),
                List.of(broken, observer, observing("useful", List.of(USEFUL), contexts)), Optional.empty());
        assertTrue(hasUseful(result.result));
        assertEquals(1, stage(result, "provider_broken").rejections().get(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE));
        assertEquals(1, stage(result, "provider_observer").rejections().get(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE));
        assertEquals(1, stage(result, "provider_observer").accepted());
        assertEquals(1_000, contexts.get("useful").maxEvaluations());
        assertTrue(evaluations(result) <= 2_000);
        assertFalse(result.diagnostics.toString().contains("private credential"));
    }

    @Test void cancellationPreservesInterruptAndSkipsAllLaterReservations() {
        var calls = new AtomicInteger();
        EquationCandidateProvider cancelled = new EquationCandidateProvider() {
            @Override public String id() { return "cancelled"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                Thread.currentThread().interrupt();
                return List.of(USEFUL);
            }
        };
        EquationCandidateProvider later = new EquationCandidateProvider() {
            @Override public String id() { return "later"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                calls.incrementAndGet();
                return List.of(USEFUL);
            }
        };
        try {
            var result = search(budget(12, 3_000).withAllocation(EquationCandidateBudget.Allocation.FAIR),
                    List.of(cancelled, later), Optional.of(budget(12, 3_000)));
            assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, result.result.termination());
            assertEquals(0, calls.get());
            assertEquals(0, evaluations(result));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    @Test void bothExplicitAndOptionalRecursiveStagesReceiveProtectedShares() {
        var allowance = budget(24, 6_000).withAllocation(EquationCandidateBudget.Allocation.FAIR);
        var contexts = new LinkedHashMap<String, EquationCandidateBudget>();
        var fair = search(allowance, List.of(observing("irrelevant", irrelevant(), contexts), new RecursiveFormulaSearch()),
                Optional.of(budget(500, 900_000)));
        assertEquals(8, contexts.get("irrelevant").maxCandidates());
        assertEquals(2_000, contexts.get("irrelevant").maxEvaluations());
        assertEquals(2, fair.diagnostics.stages().stream().filter(s -> s.generator().equals("recursive_formula") && s.level() == 0).count());
        assertTrue(fair.diagnostics.stages().stream().filter(s -> s.generator().equals("recursive_formula")).mapToLong(EquationSearchDiagnostics.Stage::proposed).sum() > 0);
        assertTrue(proposed(fair) <= allowance.maxCandidates());
        assertTrue(evaluations(fair) <= allowance.maxEvaluations());
        assertTrue(stage(fair, "provider_irrelevant").evaluations() <= 2_000);
    }

    @Test void oldBudgetConstructorAndStandardRemainSequentialAndDefaultPortfolioSurvives() {
        var old = budget(16, 2_000);
        assertEquals(EquationCandidateBudget.Allocation.SEQUENTIAL, old.allocation());
        assertEquals(EquationCandidateBudget.Allocation.SEQUENTIAL, EquationCandidateBudget.standard().allocation());
        assertEquals(old, old.withAllocation(EquationCandidateBudget.Allocation.FAIR).withAllocation(EquationCandidateBudget.Allocation.SEQUENTIAL));
        assertThrows(NullPointerException.class, () -> old.withAllocation(null));
        var x = rows();
        var y = values(x);
        var baseline = ScientificEquationSearch.discover(x, y);
        var fair = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), orderedProviders(false),
                old.withAllocation(EquationCandidateBudget.Allocation.FAIR));
        var expressions = fair.ranked().stream().map(r -> r.model().expression()).toList();
        assertTrue(expressions.containsAll(baseline.ranked().stream().map(r -> r.model().expression()).toList()));
        assertTrue(EquationSearchOptions.standard().recursiveSearch().isEmpty());
    }

    @Test void childLedgerChargesSharedGlobalLimitsWithoutPropagatingLocalExhaustion() {
        var global = new FormulaSearchWork(budget(3, 10));
        var first = global.reserve(1, 4);
        var later = global.reserve(2, 6);
        assertThrows(IllegalArgumentException.class, () -> global.reserve(0, 1));
        assertTrue(first.candidate());
        assertTrue(first.evaluate(3));
        assertFalse(first.evaluate(2));
        assertTrue(first.exhausted());
        assertFalse(global.exhausted());
        assertThrows(IllegalStateException.class, () -> global.reserve(0, 0));
        assertTrue(later.candidate());
        assertTrue(later.evaluate(6));
        assertEquals(9, global.evaluations());
        assertEquals(2, global.candidates());
        assertEquals(EquationSearchDiagnostics.Termination.COMPLETED, global.termination());
        assertThrows(IllegalArgumentException.class, () -> later.evaluate(-1));
        assertEquals(9, global.evaluations());
    }

    private record Run(EquationCandidatePipeline.Result result, EquationSearchDiagnostics diagnostics) {}

    private static Run search(EquationCandidateBudget budget, List<EquationCandidateProvider> providers,
                              Optional<EquationCandidateBudget> recursive) {
        var diagnostics = new SearchDiagnostics(true);
        var x = rows();
        var result = EquationCandidatePipeline.fit(List.of(), x, values(x), recursive, providers, budget, diagnostics);
        return new Run(result, diagnostics.snapshot(result.termination()));
    }

    private static EquationCandidateBudget budget(int candidates, long evaluations) {
        return new EquationCandidateBudget(candidates, 63, 12, 12, 0, evaluations, 12, 2, 31);
    }

    private static double[][] rows() {
        var x = new double[32][1];
        for (int i = 0; i < x.length; i++) x[i][0] = -1.5 + 3.0 * i / (x.length - 1);
        return x;
    }

    private static double[] values(double[][] x) { return ScientificFormulaFitTest.values(USEFUL, x); }

    private static List<ScientificFormula> irrelevant() {
        var proposals = new ArrayList<ScientificFormula>();
        for (int exponent = 2; exponent <= 20; exponent++) proposals.add(input(0).pow(literal(exponent)));
        return proposals;
    }

    private static List<EquationCandidateProvider> orderedProviders(boolean reverse) {
        var providers = new ArrayList<EquationCandidateProvider>(List.of(provider("irrelevant", irrelevant()), provider("useful", List.of(USEFUL))));
        if (reverse) Collections.reverse(providers);
        return providers;
    }

    private static EquationCandidateProvider provider(String id, List<ScientificFormula> proposals) {
        return observing(id, proposals, new LinkedHashMap<>());
    }

    private static EquationCandidateProvider observing(String id, List<ScientificFormula> proposals,
                                                        Map<String, EquationCandidateBudget> contexts) {
        return new EquationCandidateProvider() {
            @Override public String id() { return id; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                contexts.put(id, context.budget());
                return proposals;
            }
        };
    }

    private static boolean hasUseful(EquationCandidatePipeline.Result result) {
        return result.models().stream().anyMatch(m -> m.family().equals("provider_useful"));
    }

    private static EquationSearchDiagnostics.Stage stage(Run result, String id) {
        return result.diagnostics.stages().stream().filter(s -> s.generator().equals(id)).findFirst().orElseThrow();
    }

    private static long evaluations(Run result) {
        return result.diagnostics.stages().stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
    }

    private static long proposed(Run result) {
        return result.diagnostics.stages().stream().mapToLong(EquationSearchDiagnostics.Stage::proposed).sum();
    }
}
