package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class EquationCandidateSeriesContractTest {
    @Test void groupedGraphsRejectSingleSeriesProvidersBeforeAnyProviderWork() {
        var calls = new AtomicInteger();
        var x = rows();
        var y = values(x);
        var series = new long[x.length];
        for (int i = 0; i < series.length; i++) series[i] = i / 16;
        var provider = provider(calls, true);
        assertThrows(IllegalArgumentException.class, () -> ScientificEquationSearch.discoverWithOptions(
                x, y, series, EquationSearchOptions.standard(), List.of(provider), EquationCandidateBudget.standard()));
        assertEquals(0, calls.get());
    }

    @Test void ungroupedGraphsAndOrdinaryGroupedProvidersRemainAvailable() {
        var calls = new AtomicInteger();
        var x = rows();
        var y = values(x);
        var graph = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(),
                List.of(provider(calls, true)), EquationCandidateBudget.standard());
        assertTrue(graph.best().isPresent());
        var series = new long[x.length];
        for (int i = 0; i < series.length; i++) series[i] = i / 16;
        var grouped = ScientificEquationSearch.discoverWithOptions(x, y, series, EquationSearchOptions.standard(),
                List.of(provider(calls, false)), EquationCandidateBudget.standard());
        assertTrue(grouped.best().isPresent());
        assertEquals(2, calls.get());
    }

    private static EquationCandidateProvider provider(AtomicInteger calls, boolean singleSeries) {
        return new EquationCandidateProvider() {
            @Override public String id() { return "series_contract"; }
            @Override public boolean requiresSingleSeries() { return singleSeries; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                calls.incrementAndGet();
                return List.of(ScientificFormula.input(0));
            }
        };
    }

    private static double[][] rows() {
        var x = new double[64][1];
        for (int i = 0; i < x.length; i++) x[i][0] = 0.1 + i * 0.03;
        return x;
    }

    private static double[] values(double[][] x) {
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = 2 + 3 * x[i][0];
        return y;
    }
}
