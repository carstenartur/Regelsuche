package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class SingleSeriesCandidateContractTest {
    @Test void groupedCallsRejectScalarProviderBeforeAnyCallbackWork() {
        var calls = new AtomicInteger();
        var provider = provider(calls, true);
        var x = rows();
        var y = values(x);
        long[] groups = new long[x.length];
        for (int i = 0; i < groups.length; i++) groups[i] = i / 16;
        var failure = assertThrows(IllegalArgumentException.class,
                () -> ScientificEquationSearch.discoverWithOptions(x, y, groups,
                        EquationSearchOptions.standard(), List.of(provider), EquationCandidateBudget.standard()));
        assertTrue(failure.getMessage().contains("single-series"));
        assertEquals(0, calls.get());
    }

    @Test void scalarAndOrdinaryGroupedCallsRetainTheirDeclaredContract() {
        var calls = new AtomicInteger();
        var x = rows();
        var y = values(x);
        ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(),
                List.of(provider(calls, true)), EquationCandidateBudget.standard());
        assertEquals(1, calls.get());
        long[] groups = new long[x.length];
        for (int i = 0; i < groups.length; i++) groups[i] = i / 16;
        ScientificEquationSearch.discoverWithOptions(x, y, groups, EquationSearchOptions.standard(),
                List.of(provider(calls, false)), EquationCandidateBudget.standard());
        assertEquals(2, calls.get());
    }

    private static EquationCandidateProvider provider(AtomicInteger calls, boolean scalar) {
        return new EquationCandidateProvider() {
            @Override public String id() { return "series_contract"; }
            @Override public boolean requiresSingleSeries() { return scalar; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                calls.incrementAndGet();
                return List.of();
            }
        };
    }

    private static double[][] rows() {
        var x = new double[64][1];
        for (int i = 0; i < x.length; i++) x[i][0] = i / 16.0;
        return x;
    }

    private static double[] values(double[][] x) {
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) y[i] = 2 + x[i][0];
        return y;
    }
}
