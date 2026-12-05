package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class HighFrequencySearchTest {
    private static double[] irregularTimes() {
        int count = 317;
        var random = new Random(181329);
        double[] z = new double[count];
        z[0] = -1;
        for (int i = 1; i < count - 1; i++) z[i] = -1 + 2 * (i + 0.7 * (random.nextDouble() - 0.5)) / (count - 1);
        z[count - 1] = 1;
        // Acquisition order can differ from increasing coordinate order.
        for (int i = count - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            double saved = z[i]; z[i] = z[j]; z[j] = saved;
        }
        return z;
    }

    @Test
    void recoversEighteenTwentyFiveAndThirtyTwoCyclesOnAnIrregularDenseGrid() {
        double[] z = irregularTimes();
        for (int cycles : new int[] {18, 25, 32}) {
            double omega = Math.PI * cycles;
            double[] y = Arrays.stream(z).map(t -> Math.sin(omega * t + 0.34)).toArray();
            var peak = HighFrequencySearch.estimate(z, y);
            assertNotNull(peak);
            assertTrue(peak.maxOmega() >= omega);
            assertEquals(omega, peak.omega(), 1e-6);
        }
    }

    @Test
    void rejectsNonOscillatoryNoiseControlsAndUncoveredIntervals() {
        double[] z = irregularTimes();
        assertNull(HighFrequencySearch.estimate(z, Arrays.stream(z).map(t -> Math.exp(2 * t) - 1.3).toArray()));
        assertNull(HighFrequencySearch.estimate(z, Arrays.stream(z).map(t -> Math.sin(4 * Math.PI * t)).toArray()));
        var random = new Random(9101232);
        assertNull(HighFrequencySearch.estimate(z, Arrays.stream(z).map(t -> random.nextGaussian()).toArray()));
        double[] gapped = Arrays.stream(z).filter(t -> Math.abs(t) >= 0.3).toArray();
        assertNull(HighFrequencySearch.estimate(gapped, Arrays.stream(gapped).map(t -> Math.sin(25 * Math.PI * t)).toArray()));
        double[] repeated = Arrays.stream(z).map(t -> Math.rint(20 * t) / 20).toArray();
        assertNull(HighFrequencySearch.estimate(repeated, Arrays.stream(repeated).map(t -> Math.sin(25 * t)).toArray()));
    }
}
