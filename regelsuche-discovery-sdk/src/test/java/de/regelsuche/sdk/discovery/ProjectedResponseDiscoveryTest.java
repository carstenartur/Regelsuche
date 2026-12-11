package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ProjectedResponseCandidates;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ProjectedResponseDiscoveryTest {
    @Test void facadeLearnsWeightedResponsesUsingTheSharedCore() {
        var random = new Random(6113);
        var x = new double[144][3];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < 3; j++) x[i][j] = 2 * random.nextDouble() - 1;
            y[i] = .7 + 1.4 * Math.sin(1.3 * x[i][0] - .8 * x[i][1] + .6 * x[i][2] + .1);
        }
        var options = EquationSearchOptions.standard().withSearchDiagnostics();
        var budget = EquationCandidateBudget.standard();
        var provider = RegelsucheDiscovery.projectedResponseCandidateProvider();
        var sdk = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options, List.of(provider), budget);
        var core = ScientificEquationSearch.discoverWithOptions(x, y, options,
                List.of(new ProjectedResponseCandidates(ProjectedResponseCandidates.Limits.standard())), budget);
        assertEquals(core.ranked().stream().map(r -> r.model().expression()).toList(),
                sdk.ranked().stream().map(r -> r.model().expression()).toList());
        assertTrue(sdk.fitRows() < x.length);
        assertTrue(sdk.interiorValidationRows() > 0 && sdk.edgeValidationRows() > 0);
        assertEquals(64, provider.diagnostics().sampledRows());
        assertEquals(.7 + 1.4 * Math.sin(1.3 * 1.2 - .8 * -.9 + .6 * 1.1 + .1),
                sdk.best().orElseThrow().model().predict(new double[]{1.2, -.9, 1.1}), 1e-8);
        var disabled = RegelsucheDiscovery.projectedResponseCandidateProvider(
                new ProjectedResponseCandidates.Limits(64, 32, 2, 0, 0, 0));
        RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options, List.of(disabled), budget);
        assertEquals(ProjectedResponseCandidates.Status.DISABLED, disabled.diagnostics().status());
        assertEquals(0, disabled.diagnostics().localFits());
    }
}
