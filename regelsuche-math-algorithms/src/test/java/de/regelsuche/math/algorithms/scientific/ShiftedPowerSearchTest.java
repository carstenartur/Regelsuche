package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ShiftedPowerSearchTest {
    @Test void recoversANonUnitPoleWithAnotherPowerInEitherUnitSystem() {
        for (double[] units : new double[][] {{0, 1}, {120, 1000}}) {
            double[][] x = new double[160][2];
            double[] y = new double[x.length];
            for (int i = 0; i < x.length; i++) {
                double physicalX = 1 + 1.5 * i / (x.length - 1);
                double second = 10 + (i * 41) % 37;
                x[i] = new double[] {units[0] + units[1] * physicalX, second};
                y[i] = 7.33 * Math.pow(second, 1.5) / Math.pow(physicalX + 3.7, 2);
            }
            List<EquationModel> models = ShiftedPowerSearch.fit(x, y);
            var chosen = models.stream().min(Comparator.comparingDouble(m -> trainError(m, x, y))).orElseThrow();
            assertEquals("learned_shift_power_product", chosen.family());
            for (double physicalX : new double[] {0.35, 4, 6.5}) {
                double expected = 7.33 * Math.pow(39, 1.5) / Math.pow(physicalX + 3.7, 2);
                assertEquals(expected, chosen.predict(new double[] {units[0] + units[1] * physicalX, 39}),
                        Math.abs(expected) * 1e-6);
            }
        }
    }

    @Test void reflectsAnUpperEndpointForAFractionalPower() {
        double[][] x = IntStream.range(0, 90).mapToObj(i -> new double[] {2 + 3.0 * i / 89}).toArray(double[][]::new);
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.sqrt(9.7 - x[i][0]);
        var models = ShiftedPowerSearch.fit(x, y);
        assertFalse(models.isEmpty());
        assertEquals(Math.sqrt(9.7 - 6.8), models.getFirst().predict(new double[] {6.8}), 1e-6);
        assertTrue(Double.isNaN(models.getFirst().predict(new double[] {16})));
    }

    @Test void skipsDegenerateOrOutOfBudgetInputs() {
        assertTrue(ShiftedPowerSearch.fit(new double[12][2], new double[12]).isEmpty());
        assertTrue(ShiftedPowerSearch.fit(new double[32][9], new double[32]).isEmpty());
    }

    private static double trainError(EquationModel model, double[][] x, double[] y) {
        double error = 0;
        for (int i = 0; i < y.length; i++) {
            double difference = model.predict(x[i]) - y[i];
            error += difference * difference;
        }
        return error;
    }
}
