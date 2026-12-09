package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RecombinedResponseTest {
    @Test
    void publicOptionReturnsAnExecutableProductWithRefittedRates() {
        var random = new Random(24);
        double[][] rows = new double[128][2];
        double[] targets = new double[rows.length];
        for (int i = 0; i < targets.length; i++) {
            rows[i][0] = random.nextDouble(-1, 1);
            rows[i][1] = random.nextDouble(-1, 1);
            targets[i] = response(rows[i]);
        }
        var original = EquationSearchOptions.standard();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(rows, targets, original.withRecombinedResponses());
        var recovered = result.ranked().stream()
                .filter(row -> row.model().family().equals("recombined_response")).findFirst().orElseThrow().model();
        assertFalse(original.structures().contains(EquationSearchOptions.Structure.RECOMBINED_RESPONSES));
        assertEquals(4, recovered.fittedParameterCount());
        assertTrue(recovered.formula().isPresent());
        for (int i = 0; i < 32; i++) {
            double[] probe = {random.nextDouble(-1.5, 1.5), random.nextDouble(-1.5, 1.5)};
            assertEquals(response(probe), recovered.predict(probe), 0.001);
        }
    }

    private static double response(double[] x) {
        return 0.25 + 1.5 * Math.cos(2.5 * x[0]) * Math.cos(2.25 * x[1]);
    }

    @Test
    void constantAxesAndConstantResponseDoNotCreateTwoUnidentifiedRates() {
        var rows = new double[64][2];
        var targets = new double[64];
        for (int i = 0; i < rows.length; i++) {
            rows[i][0] = i / 64.0;
            targets[i] = 3;
        }
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(rows, targets,
                EquationSearchOptions.standard().withRecombinedResponses());
        assertTrue(result.ranked().stream().noneMatch(r -> r.model().family().equals("recombined_response")));
    }
}
