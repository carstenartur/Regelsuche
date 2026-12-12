package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    private static double[][] inputs() {
        var x = new double[48][1];
        for (int i = 0; i < x.length; i++) x[i][0] = 0.1 + 2.0 * i / x.length;
        return x;
    }

    private static double[] targets(double[][] x) {
        return java.util.Arrays.stream(x).mapToDouble(row -> 2 * row[0] + 3).toArray();
    }
}
