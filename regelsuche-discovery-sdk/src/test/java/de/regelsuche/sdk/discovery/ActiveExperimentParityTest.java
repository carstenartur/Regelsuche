package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.scientific.ActiveEquationExperiments;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ActiveExperimentParityTest {
    @Test
    void separatingPurchaseAdvancesTheSeedBeforeUniformFallback() {
        var x = new double[60][2];
        var y = new double[60];
        for (int i = 0; i < y.length; i++) {
            double v = i / 15. - 2;
            x[i] = new double[]{v, v};
            y[i] = 1.25 * v + .35;
        }
        var unresolved = new ActiveEquationExperiments.Offer(new double[]{.5, .5}, 1, 1000.);
        var separating = new ActiveEquationExperiments.Offer(new double[]{1, -1}, 1, .01);
        var menu = List.of(unresolved, unresolved, separating, unresolved, unresolved);
        var options = new ActiveEquationExperiments.Options(EquationSearchConfiguration.standard(), .05, 16, 2,
                ActiveEquationExperiments.Policy.DISAGREEMENT_PER_COST, 17);

        var result = RegelsucheDiscovery.runEquationExperiment(x, y, menu, 3, options, paid -> 1.25 * paid.inputs()[0] + .35);

        // Recorded from the original SDK at b178c4c8. Skipping the first draw picks index 0 on round two.
        assertEquals(List.of(2, 1, 0), result.rounds().stream().map(r -> r.menuIndex()).toList());
        assertEquals(List.of(true, false, false), result.rounds().stream().map(r -> r.forecast().isPresent()).toList());
    }

    @Test
    void duplicateMenuReferencesAndSeededPurchasesAgreeAcrossBothEntryPoints() {
        var x = new double[60][2];
        var y = new double[60];
        for (int i = 0; i < y.length; i++) {
            double v = i / 15. - 2;
            x[i] = new double[]{v, v};
            y[i] = 1.25 * v + .35;
        }
        var repeat = new ActiveEquationExperiments.Offer(new double[]{1, -1}, 1, .01);
        var menu = List.of(repeat, new ActiveEquationExperiments.Offer(new double[]{1, -1}, 1, .01), repeat);
        var coreMenu = menu.stream().map(o -> new de.regelsuche.discovery.scientific.ActiveEquationExperiments.Offer(
                o.inputs(), o.cost(), o.absoluteError())).toList();
        for (var policy : ActiveEquationExperiments.Policy.values()) {
            var options = new ActiveEquationExperiments.Options(EquationSearchConfiguration.standard(), .05, 16, 2, policy, 17);
            var paid = new ArrayList<ActiveEquationExperiments.Offer>();
            var sdk = RegelsucheDiscovery.runEquationExperiment(x, y, menu, 2, options, offer -> {
                paid.add(offer);
                return 1.6;
            });
            var coreOptions = new de.regelsuche.discovery.scientific.ActiveEquationExperiments.Options(
                    options.search(), .05, 16, 2,
                    de.regelsuche.discovery.scientific.ActiveEquationExperiments.Policy.valueOf(policy.name()), 17);
            var core = de.regelsuche.discovery.scientific.ActiveEquationExperiments.run(
                    x, y, coreMenu, 2, coreOptions, offer -> 1.6);
            assertEquals(core.spent(), sdk.spent());
            assertEquals(core.rounds().size(), paid.size());
            for (int i = 0; i < paid.size(); i++) {
                var a = core.rounds().get(i);
                var b = sdk.rounds().get(i);
                assertEquals(a.menuIndex(), b.menuIndex());
                assertSame(menu.get(a.menuIndex()), paid.get(i));
                assertEquals(a.repeatNoise(), b.repeatNoise());
                assertEquals(a.forecast().map(f -> f.predictions().stream().map(p -> p.value()).toList()),
                        b.forecast().map(f -> f.predictions().stream().map(p -> p.value()).toList()));
            }
            assertEquals(core.equations().ranked().getFirst().model().expression(),
                    sdk.equations().ranked().getFirst().model().expression());
        }
    }
}
