package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.RegelsucheDiscovery.conditionWaveform;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ConditionedWaveformTest {
    @Test
    void aFrequencyPriorDominatesUnresolvedPrefixesAndYieldsToPreciseLongSignals() {
        double[] t = java.util.stream.IntStream.range(0, 20).mapToDouble(i -> 0.15 * i).toArray();
        double[] y = Arrays.stream(t).map(x -> 0.8 * Math.cos(4.05 * x + 0.7) + 0.2).toArray();
        var precise = RegelsucheDiscovery.fitWaveformWithPrior(t, y, true, 1, 9, 80, 3.4, 0.5, 0.001).orElseThrow();
        assertEquals(4.05, precise.tone().angularFrequency(), 1e-4);
        var shortFit = RegelsucheDiscovery.fitWaveformWithPrior(Arrays.copyOf(t, 4), Arrays.copyOf(y, 4),
                true, 1, 9, 80, 3.4, 0.5, 0.001).orElseThrow();
        assertEquals(3.4, shortFit.tone().angularFrequency());
        var noisy = RegelsucheDiscovery.fitWaveformWithPrior(t, y, true, 1, 9, 80, 3.4, 0.05, 10).orElseThrow();
        assertEquals(3.4, noisy.tone().angularFrequency(), 0.01);
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.fitWaveformWithPrior(
                t, y, true, 1, 9, 80, Double.NaN, 0.5, 0.1));
    }

    @Test
    void recoversEachRunsStartConditionsAndCalibratesWithoutMutatingItsPrefix() {
        for (boolean intercept : new boolean[]{false, true}) {
            double offset = intercept ? -0.7 : 0;
            double[] times = {1e9, 1e9 + 0.12, 1e9 + 0.5, 1e9 + 1.3, 1e9 + 1.7};
            double[] untouched = times.clone();
            for (double phase : new double[]{0.9, -1.3}) {
                double[] values = Arrays.stream(times)
                        .map(t -> offset + 1.8 * Math.cos(3.4 * (t - times[0]) + phase)).toArray();
                double[] originalValues = values.clone();
                var wave = conditionWaveform(3.4, times, values, intercept).orElseThrow();
                assertEquals(3.4, wave.tone().angularFrequency());
                assertEquals(times[0], wave.tone().reference());
                assertEquals(phase, wave.tone().phase(), 1e-12);
                assertEquals(1.8, wave.tone().amplitude(), 1e-12);
                assertEquals(offset, wave.offset(), 1e-12);
                assertEquals(offset + 1.8 * Math.cos(3.4 * 16 + phase), wave.predict(times[0] + 16), 1e-12);
                assertArrayEquals(originalValues, values);
                assertArrayEquals(untouched, times);
            }
        }
    }

    @Test
    void estimatesAnUnknownFrequencyFromIrregularPrefixTimesAndKeepsTheSpecifiedBand() {
        double[] t = {0, 0.13, 0.31, 0.44, 0.61, 0.78, 0.95, 1.21, 1.45, 1.76};
        double[] y = Arrays.stream(t).map(v -> -0.38 + 0.84 * Math.sin(6.371 * v + 0.83)).toArray();
        var wave = RegelsucheDiscovery.fitWaveform(t, y, true, 2, 10, 80).orElseThrow();
        assertEquals(6.371, wave.tone().angularFrequency(), 1e-7);
        assertEquals(-0.38 + 0.84 * Math.sin(6.371 * 9 + 0.83), wave.predict(9), 1e-7);
        var narrow = RegelsucheDiscovery.fitWaveform(t, y, true, 4.0, 4.1, 1).orElseThrow();
        assertTrue(narrow.tone().angularFrequency() >= 4 && narrow.tone().angularFrequency() <= 4.1);
        assertTrue(RegelsucheDiscovery.fitWaveform(t, new double[t.length], false, 2, 10, 80).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.fitWaveform(t, y, true, 1, 0, 2));
    }

    @Test
    void distinguishesUnresolvedPhaseFromInvalidDataAndAcceptsAConstantOffset() {
        assertTrue(conditionWaveform(2 * Math.PI, new double[]{0, 1, 2, 3}, new double[4], true).isEmpty());
        assertTrue(conditionWaveform(2, new double[]{0, 1}, new double[2], true).isEmpty());
        assertTrue(conditionWaveform(2, new double[]{0, 1}, new double[2], false).isPresent());
        assertTrue(conditionWaveform(Double.NaN, new double[0], new double[0], false).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> conditionWaveform(1, new double[2], new double[1], true));
        assertThrows(IllegalArgumentException.class, () -> conditionWaveform(1, new double[]{1, 1}, new double[2], false));
        assertThrows(IllegalArgumentException.class, () -> conditionWaveform(1, new double[]{1}, new double[]{Double.NaN}, false));
        var flat = conditionWaveform(1, new double[]{0, 1, 2, 3}, new double[]{4, 4, 4, 4}, true).orElseThrow();
        assertEquals(4, flat.predict(120));
        assertEquals(0, flat.tone().amplitude());
    }
}
