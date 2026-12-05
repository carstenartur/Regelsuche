package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ScientificSimpleExponentTest {
    @Test
    void aNoisySignedPowerLawTransfersAcrossScalesAndKeepsItsZeroAndPole() {
        var random = new SplittableRandom(528913);
        double[][] x = new double[360][2];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = random.nextDouble(-3, 3);
            x[i][1] = (random.nextBoolean() ? 1 : -1) * random.nextDouble(.5, 3);
            y[i] = law(x[i]) * (1 + random.nextDouble(-.002, .002));
        }
        var options = EquationSearchOptions.standard().withSimpleExponentHypotheses();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        var model = result.relativeErrorSelection().orElseThrow().model();
        assertEquals("simple_power_product", model.family());
        for (int i = 0; i < 80; i++) {
            double[] point = {random.nextDouble(-30, 30), (i % 2 == 0 ? -1 : 1) * random.nextDouble(.04, .5)};
            assertEquals(law(point), model.predict(point), .001 * Math.abs(law(point)));
        }
        assertEquals(0, model.predict(new double[]{0, -2}), 0);
        assertFalse(Double.isFinite(model.predict(new double[]{2, 0})));
        assertTrue(model.expression().contains("sign("));
    }

    private static double law(double[] input) {
        double divisor = Math.cbrt(input[1]);
        return -2.75 * Math.cbrt(input[0]) / (divisor * divisor);
    }
}
