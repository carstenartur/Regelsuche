package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ComposedCoordinateDiscoveryTest {
    @Test
    void fitsModulatedInverseRootOfTrigonometricCoordinateAndExecutesOnNewPoints() {
        var random = new Random(130819);
        double[][] x = new double[240][];
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            x[i] = random.doubles(3, -3, 3).toArray();
            y[i] = response(x[i]);
        }
        var options = EquationSearchOptions.standard();
        assertFalse(options.structures().contains(EquationSearchOptions.Structure.COMPOSED_COORDINATE_LAWS));
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options.withComposedCoordinateLaws());
        var chosen = result.relativeErrorSelection().orElseThrow().model();
        assertEquals("composed_coordinate", chosen.family());
        var prepared = RegelsucheDiscovery.prepareEquation(chosen).newEvaluator();
        for (int i = 0; i < 160; i++) {
            double[] next = random.doubles(3, -7, 7).toArray();
            assertEquals(response(next), chosen.predict(next), 5e-12);
            assertEquals(Double.doubleToLongBits(chosen.predict(next)), Double.doubleToLongBits(prepared.applyAsDouble(next)));
        }
    }

    @Test
    void preservesNegativeRootAndItsRealDomainWhenExtrapolating() {
        var random = new Random(240613);
        double[][] x = new double[180][];
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            x[i] = new double[]{random.nextDouble(-1, 1), random.nextDouble(1, 3)};
            double ratio = x[i][0] / x[i][1];
            y[i] = -Math.sqrt(4 - 2.3 * ratio * ratio);
        }
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y,
                EquationSearchOptions.standard().withComposedCoordinateLaws());
        var model = result.ranked().stream().map(r -> r.model()).filter(m -> m.family().equals("composed_coordinate"))
                .filter(m -> Math.abs(m.predict(new double[]{1.7, 1.4}) + Math.sqrt(4 - 2.3 * Math.pow(1.7 / 1.4, 2))) < 1e-10)
                .findFirst().orElseThrow();
        assertTrue(Double.isNaN(model.predict(new double[]{12, 1})));
        assertFalse(Double.isFinite(model.predict(new double[]{1, 0})));
    }

    @Test
    void identifiesAProductFromNonzeroRowsAndKeepsTheCompatibleZeroMeasurements() {
        var random = new Random(120225);
        double[][] x = new double[240][];
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            x[i] = new double[]{random.nextDouble(-3, 3), i % 5 == 0 ? 0 : random.nextDouble(-3, 3)};
            y[i] = x[i][1] * Math.sqrt(2.5 + x[i][0] * x[i][0]);
        }
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y,
                EquationSearchOptions.standard().withComposedCoordinateLaws());
        for (var selection : java.util.List.of(result.best(), result.relativeErrorSelection())) {
            var model = selection.orElseThrow().model();
            assertEquals("composed_coordinate", model.family());
            assertEquals(0.0, model.predict(new double[]{9, 0}), 0.0);
            assertEquals(3.5 * Math.sqrt(2.5 + 5.7 * 5.7), model.predict(new double[]{5.7, 3.5}), 1e-12);
        }
    }

    private static double response(double[] x) {
        return x[2] / Math.sqrt(1.7 + .43 * Math.cos(x[0] + x[1]));
    }
}
