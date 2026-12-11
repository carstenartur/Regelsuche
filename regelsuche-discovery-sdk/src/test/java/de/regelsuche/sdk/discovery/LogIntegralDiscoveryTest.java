package de.regelsuche.sdk.discovery;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.LogIntegralEquationCandidates;
import de.regelsuche.math.algorithms.scientific.ScientificAntiderivatives;
import java.util.List;
import org.junit.jupiter.api.Test;

class LogIntegralDiscoveryTest {
    @Test void boundedIntegrationExposesBothConstantsAndTheNegativeRealBranch() {
        var result = RegelsucheDiscovery.integrateEquation(input(0).pow(literal(-2)), 2);
        assertEquals(ScientificAntiderivatives.Status.SUPPORTED, result.status());
        var primitive = result.primitive().orElseThrow();
        assertEquals(2, primitive.freedoms().size());
        assertEquals(2 - Math.log(2), primitive.formula(3, 0.5).applyAsDouble(new double[]{-2}), 1e-12);
        assertEquals(ScientificAntiderivatives.Status.LIMIT_EXCEEDED,
                RegelsucheDiscovery.integrateEquation(input(0), 1,
                        new ScientificAntiderivatives.Limits(16, 32, 8, 0)).status());
    }

    @Test void centralFacadeReturnsAnOriginalGraphCandidateWithIndependentPredictions() {
        var x = rows();
        var y = values(x);
        var provider = RegelsucheDiscovery.logIntegralCandidateProvider();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EquationSearchOptions.standard(),
                List.of(provider), budget());
        var candidate = result.ranked().stream()
                .filter(row -> row.model().family().equals("provider_" + provider.id()))
                .filter(row -> row.interiorNmse() < 1e-12 && row.edgeNmse() < 1e-12)
                .findFirst().orElseThrow();
        for (double point : new double[]{0.2, 0.91, 2.67, 3.2}) {
            assertEquals(source(point), candidate.model().predict(new double[]{point}), 1e-6);
        }
        assertTrue(provider.lastResult().orElseThrow().diagnostics().evaluations() > 0);
    }

    @Test void groupedEntryRejectsBeforeTheScalarProviderIsInvoked() {
        var x = rows();
        var y = values(x);
        var groups = new long[x.length];
        for (int i = 0; i < groups.length; i++) groups[i] = i / 16;
        var provider = RegelsucheDiscovery.logIntegralCandidateProvider();
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.discoverEquationsWithOptions(
                x, y, groups, EquationSearchOptions.standard(), List.of(provider), budget()));
        assertTrue(provider.lastResult().isEmpty());
    }

    @Test void disabledInnerSearchKeepsOrdinaryRankedExpressions() {
        var x = rows();
        var y = values(x);
        var original = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EquationSearchOptions.standard());
        var provider = RegelsucheDiscovery.logIntegralCandidateProvider(
                new LogIntegralEquationCandidates.Limits(512, 0, 8, 300_000, 20_000, 2_000_000, 2_000_000));
        var disabled = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EquationSearchOptions.standard(),
                List.of(provider), budget());
        assertEquals(original.ranked().stream().map(row -> row.model().expression()).toList(),
                disabled.ranked().stream().map(row -> row.model().expression()).toList());
        assertEquals(0, provider.lastResult().orElseThrow().diagnostics().evaluations());
    }

    private static EquationCandidateBudget budget() {
        return new EquationCandidateBudget(128, 95, 16, 20, 16, 2_000_000, 32, 4, 6817);
    }

    private static double[][] rows() {
        var x = new double[96][1];
        for (int i = 0; i < x.length; i++) x[i][0] = 0.4 + 2.0 * i / (x.length - 1);
        return x;
    }

    private static double[] values(double[][] x) {
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) y[i] = source(x[i][0]);
        return y;
    }

    private static double source(double x) { return Math.exp(0.11 * x * x * x - 0.27 * x); }
}
