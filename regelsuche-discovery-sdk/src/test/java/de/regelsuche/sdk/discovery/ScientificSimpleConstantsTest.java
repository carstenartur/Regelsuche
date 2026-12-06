package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ScientificSimpleConstantsTest {
    @Test
    void aValidatedUnitScaleRecoversAFreshRootLawAndRetainsTheFreeHypothesis() {
        var random = new SplittableRandom(471627);
        double[][] inputs = new double[300][2];
        for (double[] row : inputs) {
            row[0] = random.nextDouble(.15, 4);
            row[1] = random.nextDouble(.15, 2.5);
        }
        double[] targets = new double[inputs.length];
        for (int i = 0; i < targets.length; i++) {
            targets[i] = Math.sqrt(inputs[i][0]) * inputs[i][1] * (1 + random.nextDouble(-5e-7, 5e-7));
        }
        var standard = EquationSearchOptions.standard();
        var free = RegelsucheDiscovery.discoverEquationsWithOptions(inputs, targets, standard)
                .relativeErrorSelection().orElseThrow().model();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(inputs, targets, standard.withSimpleConstants());
        var bound = result.validatedSimpleConstants().orElseThrow();
        assertSame(bound, result.relativeErrorSelection().orElseThrow());
        assertTrue(result.ranked().stream().anyMatch(r -> r.model().expression().equals(free.expression())));
        assertNotEquals(free.expression(), bound.model().expression());
        assertEquals(12, bound.model().predict(new double[]{9, 4}), 1e-13);
        assertTrue(EquationSearchOptions.broadSearch().structures().contains(EquationSearchOptions.Structure.SIMPLE_CONSTANTS));
    }
}
