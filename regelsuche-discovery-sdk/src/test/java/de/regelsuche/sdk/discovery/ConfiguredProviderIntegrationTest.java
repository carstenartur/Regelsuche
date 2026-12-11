package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchRun;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConfiguredProviderIntegrationTest {
    @Test void sdkAndActiveExperimentDelegateTheSameProviderConfiguration() {
        var x = new double[24][1];
        var y = new double[24];
        for (int i = 0; i < x.length; i++) { x[i][0] = .5 + i / 24.; y[i] = 2 + 3 * x[i][0]; }
        var configuration = EquationProviderConfiguration.bidirectional();
        var direct = RegelsucheDiscovery.discoverConfiguredEquations(x, y, EquationSearchOptions.standard(), configuration);
        var options = new ActiveEquationExperiments.Options(EquationSearchOptions.standard(), .05, 8, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 4).withProviders(configuration);
        var active = ActiveEquationExperiments.runConfigured(x, y, List.of(), 0, options, ignored -> 0);
        assertEquals(configuration.canonical(), active.searchHistory().getFirst().configuration().orElseThrow());
        assertEquals(direct.evidence().generations(), active.searchHistory().getFirst().generations());
        assertEquals(direct.evidence().optionalWork(), active.searchHistory().getFirst().optionalWork());
        assertFalse(active.searchHistory().getFirst().generations().isEmpty());
        assertEquals(direct.result().diagnostics(), direct.evidence().diagnostics());
        assertThrows(IllegalArgumentException.class, () -> new EquationSearchRun(direct.result(), EquationSearchEvidence.empty()));
    }
}
