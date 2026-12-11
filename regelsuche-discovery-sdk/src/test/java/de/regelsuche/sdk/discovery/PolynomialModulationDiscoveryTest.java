package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.PolynomialModulationCandidates;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PolynomialModulationDiscoveryTest {
    private static EquationCandidateBudget budget() {
        return new EquationCandidateBudget(96, 512, 24, 32, 24, 30_000_000, 16, 0, 4721);
    }

    @Test void facadeDelegatesScalarModulationAndKeepsBothHoldouts() {
        var random = new Random(11);
        var x = new double[192][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double t = -1 + 2.0 * (i + .1 * random.nextDouble()) / x.length;
            x[i][0] = t;
            y[i] = .3 + .2 * t + Math.cos(16 * t + 2.7 * t * t * t + .7);
        }
        var options = EquationSearchOptions.standard().withSearchDiagnostics();
        var provider = RegelsucheDiscovery.polynomialModulationCandidateProvider();
        assertTrue(provider.lastResult().isEmpty());
        var sdk = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options, List.of(provider), budget());
        var core = ScientificEquationSearch.discoverWithOptions(x, y, options,
                List.of(new PolynomialModulationCandidates()), budget());
        assertEquals(core.ranked().stream().map(r -> r.model().expression()).toList(),
                sdk.ranked().stream().map(r -> r.model().expression()).toList());
        assertTrue(sdk.fitRows() < x.length);
        assertTrue(sdk.interiorValidationRows() > 0 && sdk.edgeValidationRows() > 0);
        assertFalse(provider.lastResult().orElseThrow().proposals().isEmpty());
        assertTrue(sdk.ranked().stream().anyMatch(r -> r.model().family().equals("provider_polynomial_modulation")
                && r.interiorNmse() < 1e-8 && r.edgeNmse() < 1e-8));
    }

    @Test void groupedSdkCallsRejectTheProviderBeforeNumericalWork() {
        var provider = RegelsucheDiscovery.polynomialModulationCandidateProvider(PolynomialModulationCandidates.Limits.standard());
        var x = new double[96][1];
        var y = new double[96];
        var groups = new long[96];
        for (int i = 0; i < x.length; i++) { x[i][0] = i / 96.0; y[i] = Math.sin(i); groups[i] = i / 32; }
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.discoverEquationsWithOptions(
                x, y, groups, EquationSearchOptions.standard(), List.of(provider), budget()));
        assertTrue(provider.lastResult().isEmpty());
    }
}
