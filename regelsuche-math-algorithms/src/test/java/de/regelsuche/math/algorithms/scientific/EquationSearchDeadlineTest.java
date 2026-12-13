package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class EquationSearchDeadlineTest {
    @Test void expiredInvocationKeepsAValidatedFittingOnlyConstantAndSkipsProviders() {
        double[][] x = inputs();
        double[] y = targets(x);
        var calls = new AtomicInteger();
        EquationCandidateProvider provider = new EquationCandidateProvider() {
            @Override public String id() { return "expired-provider"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext fitting) {
                calls.incrementAndGet();
                throw new AssertionError("expired invocation must not start a provider");
            }
        };
        var run = ScientificEquationSearch.discoverWithEvidence(x, y, EquationSearchOptions.broadSearch(),
                List.of(provider), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()),
                new EquationSearchDeadline(0, () -> 0));
        assertEquals(0, calls.get());
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, run.evidence().termination());
        assertEquals(1, run.result().ranked().size());
        assertEquals("mean", run.result().best().orElseThrow().model().family());
        assertTrue(run.result().interiorValidationRows() > 0);
        assertTrue(run.result().edgeValidationRows() > 0);
        var folds = ValidationDesign.split(x);
        double scale = java.util.Arrays.stream(folds[0]).mapToDouble(i -> Math.abs(y[i])).max().orElseThrow();
        double expected = java.util.Arrays.stream(folds[0]).mapToDouble(i -> y[i] / scale).average().orElseThrow() * scale;
        assertEquals(expected, run.result().best().orElseThrow().model().predict(new double[] {0.5}));
    }

    @Test void deadlineAfterFirstFamilyKeepsItsAccurateFormula() {
        var ticks = new AtomicInteger();
        var deadline = new EquationSearchDeadline(1, () -> ticks.getAndIncrement() < 2 ? 0 : 1_000_000);
        var x = inputs();
        var run = ScientificEquationSearch.discoverWithEvidence(x, targets(x), EquationSearchOptions.broadSearch(),
                List.of(), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()), deadline);
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, run.evidence().termination());
        assertTrue(run.result().ranked().size() > 1);
        var model = run.result().parsimonious().or(run.result()::best).orElseThrow().model();
        for (var row : x) assertEquals(2 * row[0] + 3, model.predict(row), 1e-10);
    }

    @Test void ampleDeadlinePreservesEveryRankedPredictionAndExistingAdaptiveBudgetContract() {
        var x = inputs();
        var options = EquationSearchOptions.standard().withAdaptiveSearch(new EquationSearchBudget(0, 0, 32, 1));
        var ordinary = ScientificEquationSearch.discoverWithOptions(x, targets(x), options);
        var bounded = ScientificEquationSearch.discoverWithEvidence(x, targets(x), options,
                List.of(), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()),
                new EquationSearchDeadline(1000, () -> 0)).result();
        assertEquals(ordinary.diagnostics().termination(), bounded.diagnostics().termination());
        assertEquals(ordinary.ranked().stream().map(r -> r.model().expression()).toList(),
                bounded.ranked().stream().map(r -> r.model().expression()).toList());
        for (int i = 0; i < ordinary.ranked().size(); i++) {
            for (var row : x) assertEquals(Double.doubleToLongBits(ordinary.ranked().get(i).model().predict(row)),
                    Double.doubleToLongBits(bounded.ranked().get(i).model().predict(row)));
        }
    }

    @Test void cancellationKeepsTheInterruptAndValidatedFallback() {
        try {
            Thread.currentThread().interrupt();
            var x = inputs();
            var run = ScientificEquationSearch.discoverWithEvidence(x, targets(x), EquationSearchOptions.standard(),
                    List.of(), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()),
                    EquationSearchDeadline.afterMillis(1000));
            assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, run.evidence().termination());
            assertEquals("mean", run.result().best().orElseThrow().model().family());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test void unlimitedSearchStillHonorsCancellationAndRetainsAValidatedFallback() {
        try {
            Thread.currentThread().interrupt();
            var x = inputs();
            var run = ScientificEquationSearch.discoverWithEvidence(x, targets(x), EquationSearchOptions.standard(),
                    List.of(), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()),
                    EquationSearchDeadline.unlimited());
            assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, run.evidence().termination());
            assertEquals(1, run.result().ranked().size());
            assertEquals("mean", run.result().best().orElseThrow().model().family());
            assertTrue(run.result().interiorValidationRows() > 0);
            assertTrue(run.result().edgeValidationRows() > 0);
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test void feedbackMustNotStartAfterTheSharedAllowanceExpiresDuringFitting() {
        // Sweep deterministic stopping boundaries, including the end of a fit. This
        // does not use sleeps or depend on the speed of a particular machine.
        for (int stopAfter = 0; stopAfter < 40; stopAfter++) {
            var ticks = new AtomicInteger();
            int allowance = stopAfter;
            var deadline = new EquationSearchDeadline(1,
                    () -> ticks.getAndIncrement() <= allowance ? 0 : 1_000_000);
            EquationCandidateProvider provider = new EquationCandidateProvider() {
                @Override public String id() { return "feedback"; }
                @Override public List<ScientificFormula> propose(EquationCandidateContext fitting) {
                    return List.of(ScientificFormula.literal(2));
                }
                @Override public void observe(EquationCandidateFeedback feedback) {
                    assertEquals(EquationSearchDiagnostics.Termination.COMPLETED, deadline.termination(),
                            "feedback started after fitting had observed the stop");
                }
            };
            EquationCandidatePipeline.fitWithWork(List.of(), new double[][] {{0}, {1}, {2}, {3}},
                    new double[] {2, 2, 2, 2}, java.util.Optional.empty(), List.of(provider),
                    EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()),
                    new SearchDiagnostics(true), deadline);
        }
    }

    @Test void durationBoundsAndMonotonicWraparoundAreExplicit() {
        assertThrows(IllegalArgumentException.class, () -> EquationSearchDeadline.afterMillis(-1));
        assertThrows(IllegalArgumentException.class, () -> EquationSearchDeadline.afterMillis(3_600_001));
        var ticks = new AtomicInteger();
        var deadline = new EquationSearchDeadline(1, () -> Long.MAX_VALUE - 500_000 + ticks.getAndIncrement() * 600_000L);
        assertFalse(deadline.stopRequested());
        assertTrue(deadline.stopRequested());
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, deadline.termination());
    }

    @Test void costlyProviderCannotStartAnotherProviderAfterItsSharedDeadline() {
        var clock = new AtomicLong();
        var calls = new AtomicInteger();
        EquationCandidateProvider costly = new EquationCandidateProvider() {
            @Override public String id() { return "first-costly"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext fitting) {
                calls.incrementAndGet();
                clock.set(2_000_000);
                return List.of();
            }
        };
        EquationCandidateProvider later = new EquationCandidateProvider() {
            @Override public String id() { return "second-unstarted"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext fitting) {
                throw new AssertionError("the completed first callback exhausted the shared deadline");
            }
        };
        var x = inputs();
        var run = ScientificEquationSearch.discoverWithEvidence(x, targets(x), EquationSearchOptions.standard(),
                List.of(costly, later), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()),
                new EquationSearchDeadline(1, clock::get));
        assertEquals(1, calls.get());
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, run.evidence().termination());
        var selected = run.result().parsimonious().or(run.result()::best).orElseThrow().model();
        for (var row : x) assertEquals(2 * row[0] + 3, selected.predict(row), 1e-10);
    }

    @Test void explicitCancellationSharesOneLedgerAndRetainsTheCompletedProviderModel() {
        var deadline = EquationSearchDeadline.unlimited();
        var feedbackCalls = new AtomicInteger();
        EquationCandidateProvider provider = new EquationCandidateProvider() {
            @Override public String id() { return "completed"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext fitting) {
                return List.of(ScientificFormula.input(0));
            }
            @Override public Generation generate(EquationCandidateContext fitting, long assigned,
                                                  EquationSearchDeadline received) {
                assertSame(deadline, received);
                return EquationCandidateProvider.super.generate(fitting, assigned, received);
            }
            @Override public void observe(EquationCandidateFeedback feedback, EquationSearchDeadline received) {
                assertSame(deadline, received);
                assertTrue(feedback.fit().model().isPresent());
                feedbackCalls.incrementAndGet();
                received.cancel();
            }
        };
        var x = inputs();
        var run = ScientificEquationSearch.discoverWithEvidence(x, targets(x), EquationSearchOptions.standard(),
                List.of(provider), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()), deadline);
        assertEquals(1, feedbackCalls.get());
        assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, run.evidence().termination());
        var completed = run.result().ranked().stream()
                .filter(row -> row.model().family().equals("provider_completed")).findFirst().orElseThrow();
        assertTrue(completed.interiorNmse() < 1e-20 && completed.edgeNmse() < 1e-20);
        var portable = completed.model().nativeProgram().orElseThrow();
        for (var row : x) assertEquals(completed.model().predict(row), portable.applyAsDouble(row));
        assertTrue(run.result().measurement().isEmpty());
    }

    @Test void timeLimitImmediatelyBeforeFeedbackKeepsTheCompletedFitAndBothHoldoutChecks() {
        var complete = feedbackBoundary(Integer.MAX_VALUE);
        assertEquals(1, complete.feedbackCalls());
        assertTrue(complete.checkpoints() > 0);
        var limited = feedbackBoundary(complete.checkpoints());
        assertEquals(0, limited.feedbackCalls());
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, limited.run().evidence().termination());
        var before = complete.run().result().ranked().stream()
                .filter(row -> row.model().family().equals("provider_boundary")).findFirst().orElseThrow();
        var after = limited.run().result().ranked().stream()
                .filter(row -> row.model().family().equals("provider_boundary")).findFirst().orElseThrow();
        assertEquals(before.interiorNmse(), after.interiorNmse());
        assertEquals(before.edgeNmse(), after.edgeNmse());
        assertEquals(before.selectionScore(), after.selectionScore());
        assertTrue(after.interiorNmse() < 1e-20 && after.edgeNmse() < 1e-20);
        for (var row : inputs()) assertEquals(Double.doubleToLongBits(before.model().predict(row)),
                Double.doubleToLongBits(after.model().predict(row)));
        var validation = limited.run().evidence().stages().stream()
                .filter(stage -> stage.diagnostics().generator().equals("additional_validation")).findFirst().orElseThrow();
        assertEquals(limited.run().result().interiorValidationRows() + limited.run().result().edgeValidationRows(),
                validation.validationPredictions());
        assertTrue(after.model().nativeProgram().isPresent());
    }

    private record FeedbackBoundary(EquationSearchRun run, int checkpoints, int feedbackCalls) {}

    private static FeedbackBoundary feedbackBoundary(int stopAt) {
        var fitting = new java.util.concurrent.atomic.AtomicBoolean();
        var checkpoints = new AtomicInteger();
        var feedbackCalls = new AtomicInteger();
        var deadline = new EquationSearchDeadline(1,
                () -> fitting.get() && checkpoints.incrementAndGet() >= stopAt ? 1_000_000 : 0);
        EquationCandidateProvider provider = new EquationCandidateProvider() {
            @Override public String id() { return "boundary"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                fitting.set(true);
                return List.of(ScientificFormula.input(0));
            }
            @Override public void observe(EquationCandidateFeedback feedback) {
                assertTrue(feedback.fit().model().isPresent());
                feedbackCalls.incrementAndGet();
                fitting.set(false);
            }
        };
        var x = inputs();
        var run = ScientificEquationSearch.discoverWithEvidence(x, targets(x), EquationSearchOptions.standard(),
                List.of(provider), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()), deadline);
        return new FeedbackBoundary(run, checkpoints.get(), feedbackCalls.get());
    }

    @Test void cancellationCanBeRequestedFromAnotherThreadAndNeverClearsAnEarlierCause() throws InterruptedException {
        var deadline = EquationSearchDeadline.unlimited();
        assertEquals(Long.MAX_VALUE, deadline.remainingNanos());
        var canceller = Thread.ofPlatform().start(deadline::cancel);
        canceller.join();
        assertTrue(deadline.stopRequested());
        assertEquals(0, deadline.remainingNanos());
        assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, deadline.termination());
        var expired = EquationSearchDeadline.afterMillis(0);
        assertEquals(0, expired.remainingNanos());
        expired.cancel();
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, expired.termination());
    }

    @Test void expiredFitReportsTimeLimitRatherThanAnEvaluationOrNumericalFailure() {
        var budget = EquationCandidateBudget.standard();
        var result = ScientificFormulaFit.fit("expired", ScientificFormula.input(0),
                new double[][] {{0}, {1}, {2}, {3}}, new double[] {0, 1, 2, 3}, budget,
                new FormulaSearchWork(EquationCandidateWorkBudget.from(budget), EquationSearchDeadline.afterMillis(0)));
        assertEquals(ScientificFormulaFit.Status.TIME_LIMIT, result.status());
        assertTrue(result.model().isEmpty());
        assertEquals(0, result.evaluations());
    }

    @Test void expiredSearchStillRejectsNonfiniteObservations() {
        var x = inputs();
        var y = targets(x);
        y[7] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> ScientificEquationSearch.discoverWithEvidence(x, y,
                EquationSearchOptions.standard(), List.of(), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()),
                EquationSearchDeadline.afterMillis(0)));
        y[7] = 3;
        x[7][0] = Double.POSITIVE_INFINITY;
        assertThrows(IllegalArgumentException.class, () -> ScientificEquationSearch.discoverWithEvidence(x, y,
                EquationSearchOptions.standard(), List.of(), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()),
                EquationSearchDeadline.afterMillis(0)));
    }

    private static double[][] inputs() {
        var x = new double[48][1];
        for (int i = 0; i < x.length; i++) x[i][0] = 0.1 + 2.0 * i / x.length;
        return x;
    }

    private static double[] targets(double[][] x) {
        return java.util.Arrays.stream(x).mapToDouble(row -> 2 * row[0] + 3).toArray();
    }
}
