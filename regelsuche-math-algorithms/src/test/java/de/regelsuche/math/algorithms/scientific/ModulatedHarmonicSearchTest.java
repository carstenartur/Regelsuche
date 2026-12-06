package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class ModulatedHarmonicSearchTest {
    @Test
    void fitsIndependentQuadraturesAndAffineBackgroundOnANestedPhase() {
        check(r -> 0.8 + 0.43 * r[0] - 0.19 * r[2]
                + (1.35 + 0.23 * r[1]) * Math.sin(2.9 * (r[0] - r[2]))
                + (0.29 - 0.31 * r[3]) * Math.cos(2.9 * (r[0] - r[2])));
    }

    @Test
    void fitsDecayOrGrowthOnASeparateControl() {
        check(r -> -1.6 + 0.27 * r[1] + 1.7 * Math.exp(-0.48 * r[3]) * Math.cos(3.17 * r[2] - 0.82));
    }

    @Test
    void resolvesAnAmplitudeWhichAveragesToZero() {
        check(r -> 1.34 - 0.47 * r[3] + 1.8 * r[1] * Math.sin(2.43 * r[0] + 0.19));
    }

    private static void check(ToDoubleFunction<double[]> law) {
        var random = new Random(409617);
        var x = new double[420][4];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i] = row(random, 1.75);
            y[i] = law.applyAsDouble(x[i]);
        }
        var result = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard().withModulatedHarmonics());
        var selected = result.relativeErrorSelection().orElseThrow().model();
        assertEquals("modulated_harmonic", selected.family(), selected::expression);
        assertTrue(selected.formula().isPresent());
        for (int i = 0; i < 150; i++) {
            double[] point = row(random, 2.6);
            assertEquals(law.applyAsDouble(point), selected.predict(point), 2e-10, selected::expression);
        }
    }

    private static double[] row(Random random, double span) {
        return random.doubles(4, -span, span).toArray();
    }
}
