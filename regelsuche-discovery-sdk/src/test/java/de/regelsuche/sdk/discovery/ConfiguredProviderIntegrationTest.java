package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.discovery.scientific.ActiveEquationExperiments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;

import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.discovery.scientific.EquationProviderPlan;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchRun;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConfiguredProviderIntegrationTest {
    @Test void typedPortfolioReachesActiveSdkAndPreservesThePurchasedOffer() {
        var x = new double[32][1];
        var y = new double[32];
        for (int i = 0; i < x.length; i++) { x[i][0] = .5 + i / 32.; y[i] = 2 + 3 * x[i][0]; }
        var providers = EquationProviderPlan.named("additive-knots");
        var direct = RegelsucheDiscovery.discoverConfiguredEquations(x, y, new EquationSearchConfiguration(EquationSearchOptions.standard(), providers));
        var options = new ActiveEquationExperiments.Options(new EquationSearchConfiguration(EquationSearchOptions.standard(), providers), .05, 8, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 4);
        var offer = new ActiveEquationExperiments.Offer(new double[]{1.25}, 1, .01);
        var active = RegelsucheDiscovery.runEquationExperiment(x, y, List.of(), 0, options,
                ignored -> { throw new AssertionError("no purchase allowed"); });
        assertEquals(providers.canonical(), active.searchHistory().getFirst().configuration().orElseThrow());
        assertEquals(direct.evidence().generations(), active.searchHistory().getFirst().generations());
        assertEquals(direct.evidence().optionalWork(), active.searchHistory().getFirst().optionalWork());
        var confirmed = RegelsucheDiscovery.runEquationExperimentUntilConfirmed(x, y, List.of(offer), 1,
                options, paid -> {
                    assertSame(offer, paid);
                    return 5.755;
                }, .01);
        assertEquals(1, confirmed.result().spent());
        assertEquals(1, confirmed.result().searchHistory().size());
        assertEquals(5.75, confirmed.confirmedPrediction().orElseThrow(), 1e-8);
    }

    @Test void sdkAndActiveExperimentDelegateTheSameProviderConfiguration() {
        var x = new double[24][1];
        var y = new double[24];
        for (int i = 0; i < x.length; i++) { x[i][0] = .5 + i / 24.; y[i] = 2 + 3 * x[i][0]; }
        var configuration = EquationProviderConfiguration.bidirectional();
        var direct = RegelsucheDiscovery.discoverConfiguredEquations(x, y, new EquationSearchConfiguration(EquationSearchOptions.standard(), configuration));
        var options = new ActiveEquationExperiments.Options(new EquationSearchConfiguration(EquationSearchOptions.standard(), configuration), .05, 8, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 4);
        var active = RegelsucheDiscovery.runEquationExperiment(x, y, List.of(), 0, options, ignored -> 0);
        assertEquals(configuration.canonical(), active.searchHistory().getFirst().configuration().orElseThrow());
        assertEquals(direct.evidence().generations(), active.searchHistory().getFirst().generations());
        assertEquals(direct.evidence().optionalWork(), active.searchHistory().getFirst().optionalWork());
        assertFalse(active.searchHistory().getFirst().generations().isEmpty());
        assertEquals(direct.result().diagnostics(), direct.evidence().diagnostics());
        assertThrows(IllegalArgumentException.class, () -> new EquationSearchRun(direct.result(), EquationSearchEvidence.empty()));
    }
}
