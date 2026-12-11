package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class BidirectionalEquationDiscoveryTest {
    @Test void facadeDelegatesAndOrdinaryHoldoutsRemainIndependent() {
        var random = new Random(5721);
        var x = new double[144][3];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < 3; j++) x[i][j] = .5 + random.nextDouble();
            y[i] = Math.exp(.3 + 1.4 * Math.sqrt(x[i][0] + x[i][1])) / x[i][2];
        }
        var options = EquationSearchOptions.standard().withSearchDiagnostics();
        var budget = EquationCandidateBudget.standard();
        var provider = RegelsucheDiscovery.bidirectionalEquationCandidateProvider();
        var sdk = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options, List.of(provider), budget);
        var core = ScientificEquationSearch.discoverWithOptions(x, y, options,
                List.of(new BidirectionalEquationCandidates()), budget);
        assertEquals(core.ranked().stream().map(r -> r.model().expression()).toList(),
                sdk.ranked().stream().map(r -> r.model().expression()).toList());
        assertTrue(sdk.fitRows() < x.length);
        assertTrue(sdk.interiorValidationRows() > 0 && sdk.edgeValidationRows() > 0);
        assertEquals(Math.exp(.3 + 1.4 * Math.sqrt(1.7 + 1.6)) / .8,
                sdk.best().orElseThrow().model().predict(new double[]{1.7, 1.6, .8}), 1e-7);
        var disabled = RegelsucheDiscovery.bidirectionalEquationCandidateProvider(
                new BidirectionalEquationCandidates.Limits(32, 16, 16, 2, 4, 0, 0));
        RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options, List.of(disabled), budget);
        assertEquals(BidirectionalEquationCandidates.Status.DISABLED, disabled.diagnostics().status());
        assertEquals(0, disabled.diagnostics().evaluationUnits());
    }
}
