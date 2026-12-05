package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ScientificTwoPowerProductTest {
    @Test
    void signedMonomialsAndTheirReciprocalTransferToFreshInputs() {
        var random = new SplittableRandom(584927);
        double[][] train = settings(random, 420, 1.8);
        double[][] external = settings(random, 160, 3.5);
        var options = EquationSearchOptions.standard().withImplicitPowerRelations();
        for (boolean inverse : new boolean[]{false, true}) {
            double[] targets = Arrays.stream(train).mapToDouble(row -> law(row, inverse)).toArray();
            var selected = RegelsucheDiscovery.discoverEquationsWithOptions(train, targets, options)
                    .relativeErrorSelection().orElseThrow().model();
            assertEquals("two_power_products", selected.family());
            for (double[] row : external) {
                double expected = law(row, inverse);
                assertEquals(expected, selected.predict(row), Math.abs(expected) * 1e-8);
            }
            assertFalse(Double.isFinite(selected.predict(new double[]{1, 0.75, 0, 1})));
            double[] zero = {0, 1, 2, .5};
            assertEquals(law(zero, inverse), selected.predict(zero), 1e-8);
        }
    }

    private static double[][] settings(SplittableRandom random, int count, double extent) {
        double[][] rows = new double[count][4];
        for (var row : rows) {
            row[0] = random.nextDouble(-extent, extent);
            row[1] = random.nextDouble(.55, 2.3);
            row[2] = random.nextDouble(.6, 2.2);
            row[3] = random.nextDouble(.65, 1.9);
        }
        return rows;
    }

    private static double law(double[] x, boolean inverse) {
        double value = 1.7 * x[0] * x[1] / x[2] - .83 * x[3] * x[3] / x[1];
        return inverse ? 1 / value : value;
    }
}
