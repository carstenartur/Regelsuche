package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.KnotInteractionCandidates;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class KnotInteractionDiscoveryTest {
    @Test void sdkFactoryDelegatesToCoreWithoutChangingValidationOrRanking() {
        var random = new SplittableRandom(71233);
        var x = new double[128][2];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = random.nextDouble(-1.5, 1.5); x[i][1] = random.nextDouble(-1.5, 1.5);
            y[i] = .2 + 1.7 * Math.max(0, x[i][0] + .33) * Math.max(0, x[i][1] - .41);
        }
        var budget = new EquationCandidateBudget(128, 127, 24, 24, 30, 20_000_000, 32, 0, 17);
        var options = EquationSearchOptions.standard();
        var sdk = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options,
                List.of(RegelsucheDiscovery.knotInteractionCandidateProvider()), budget);
        var core = ScientificEquationSearch.discoverWithOptions(x, y, options,
                List.of(new KnotInteractionCandidates()), budget);
        assertEquals(core.ranked().stream().map(r -> r.model().expression()).toList(),
                sdk.ranked().stream().map(r -> r.model().expression()).toList());
        assertTrue(sdk.ranked().stream().anyMatch(r -> r.model().family().equals("provider_knot_interactions")
                && r.interiorNmse() < 1e-8 && r.edgeNmse() < 1e-8));
        var disabled = RegelsucheDiscovery.knotInteractionCandidateProvider(new KnotInteractionCandidates.Limits(6, 4, 8, 8, 0));
        var bounded = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options, List.of(disabled), budget);
        assertTrue(bounded.ranked().stream().noneMatch(r -> r.model().family().equals("provider_knot_interactions")));
    }
}
