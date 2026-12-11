package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.AdditiveKnotCandidates;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class AdditiveKnotDiscoveryTest {
    @Test void facadeUsesSharedMathAndOrdinaryHoldoutsForUnknownKnots() {
        var random = new SplittableRandom(8831);
        var x = new double[128][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = random.nextDouble(-2, 2);
            y[i] = .7 - .3 * x[i][0] + 1.4 * Math.abs(x[i][0] + .29);
        }
        var options = EquationSearchOptions.standard().withSearchDiagnostics();
        var budget = EquationCandidateBudget.standard();
        var sdk = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options,
                List.of(RegelsucheDiscovery.additiveKnotCandidateProvider()), budget);
        var core = ScientificEquationSearch.discoverWithOptions(x, y, options,
                List.of(new AdditiveKnotCandidates(AdditiveKnotCandidates.Limits.standard())), budget);
        assertTrue(sdk.fitRows() < x.length);
        assertTrue(sdk.interiorValidationRows() > 0 && sdk.edgeValidationRows() > 0);
        assertEquals(core.ranked().stream().map(r -> r.model().expression()).toList(),
                sdk.ranked().stream().map(r -> r.model().expression()).toList());
        var added = sdk.ranked().stream().filter(r -> r.model().family().equals("provider_additive_knots")).toList();
        assertFalse(added.isEmpty());
        assertTrue(added.stream().anyMatch(r -> r.interiorNmse() < 1e-12 && r.edgeNmse() < 1e-12));
        var disabled = RegelsucheDiscovery.additiveKnotCandidateProvider(new AdditiveKnotCandidates.Limits(12, 4, 16, 0));
        var bounded = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options, List.of(disabled), budget);
        assertFalse(bounded.ranked().stream().anyMatch(r -> r.model().family().equals("provider_additive_knots")));
    }
}
