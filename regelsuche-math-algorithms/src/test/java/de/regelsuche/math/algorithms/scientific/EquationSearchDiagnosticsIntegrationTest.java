package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class EquationSearchDiagnosticsIntegrationTest {
    @Test void diagnosticsLeaveExistingCandidatesAndTheirRankingUnchanged() {
        var data = observations();
        var options = EquationSearchOptions.standard().withNestedCoordinateLaws()
                .withInnerCoordinateCoefficients().withSharedSubexpressions();
        var ordinary = ScientificEquationSearch.discoverWithOptions(data.x(), data.y(), options);
        var diagnosed = ScientificEquationSearch.discoverWithOptions(data.x(), data.y(), options.withSearchDiagnostics());
        assertEquals(expressions(ordinary), expressions(diagnosed));
        assertEquals(ordinary.parsimonious().orElseThrow().model().expression(),
                diagnosed.parsimonious().orElseThrow().model().expression());
        assertTrue(ordinary.diagnostics().stages().isEmpty());
        assertFalse(diagnosed.diagnostics().stages().isEmpty());
        var shared = diagnosed.diagnostics().stages().stream()
                .filter(s -> s.generator().equals("shared_coordinate")).findFirst().orElseThrow();
        assertTrue(shared.proposed() > 0);
        assertTrue(shared.rejections().getOrDefault(EquationSearchDiagnostics.Rejection.NONFINITE_SCREEN, 0L) > 0);
    }

    @Test void zeroOptionalBudgetReturnsTheCompletedOrdinaryPortfolio() {
        var data = observations();
        var options = EquationSearchOptions.standard().withSharedSubexpressions();
        var ordinary = ScientificEquationSearch.discoverWithOptions(data.x(), data.y(), options);
        var bounded = ScientificEquationSearch.discoverWithOptions(data.x(), data.y(),
                options.withAdaptiveSearch(new EquationSearchBudget(0, 0, 32, 1)));
        assertEquals(expressions(ordinary), expressions(bounded));
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, bounded.diagnostics().termination());
    }

    @Test void interruptionPreservesTheOrdinaryPortfolioAndTheInterruptFlag() {
        var data = observations();
        var options = EquationSearchOptions.standard().withSharedSubexpressions();
        var ordinary = ScientificEquationSearch.discoverWithOptions(data.x(), data.y(), options);
        try {
            Thread.currentThread().interrupt();
            var cancelled = ScientificEquationSearch.discoverWithOptions(data.x(), data.y(),
                    options.withAdaptiveSearch(EquationSearchBudget.standard()));
            assertEquals(expressions(ordinary), expressions(cancelled));
            assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, cancelled.diagnostics().termination());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test void budgetSurvivesAllExistingOptionCopies() {
        var budget = new EquationSearchBudget(13, 17, 43, 2);
        var options = EquationSearchOptions.standard().withAdaptiveSearch(budget).withOutputPowers()
                .withOuterFunctions().withSignalDiagnostics().withDynamicSignalDiagnostics()
                .withForwardSearch().withSharedSubexpressions().withSeparableConstraints()
                .withTransferSources(List.of()).withRoundedRationalLaws(1e-8).withStableFormulaCandidates();
        assertEquals(budget, options.adaptiveSearch().orElseThrow());
    }

    private static List<String> expressions(EquationSearchResult result) {
        return result.ranked().stream().map(r -> r.model().expression()).toList();
    }

    private record Data(double[][] x, double[] y) {}

    private static Data observations() {
        var random = new Random(73);
        var x = new double[96][2];
        var y = new double[96];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = 0.3 + random.nextDouble() * 2;
            x[i][1] = -1 + random.nextDouble() * 2;
            y[i] = Math.log(x[i][0]) + Math.sin(x[i][1]);
        }
        return new Data(x, y);
    }
}
