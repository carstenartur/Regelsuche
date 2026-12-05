package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Comparator;

/** Additional carrier-frequency scan for data that resolve more than sixteen cycles over the fit interval. */
final class HighFrequencySearch {
    private static final int LOWER_CYCLES = 16;
    private static final int UPPER_CYCLES = 64;

    private HighFrequencySearch() {}

    record Peak(double omega, double maxOmega) {}
    private record Observation(double z, double y) {}

    static Peak estimate(double[] z, double[] residual) {
        if (z.length < 4 * LOWER_CYCLES + 1) return null;
        var observations = new Observation[z.length];
        for (int i = 0; i < z.length; i++) observations[i] = new Observation(z[i], residual[i]);
        Arrays.sort(observations, Comparator.comparingDouble(Observation::z));
        int count = 0;
        for (int left = 0; left < observations.length;) {
            int right = left + 1;
            double sum = observations[left].y;
            while (right < observations.length && observations[right].z == observations[left].z) {
                sum += observations[right++].y;
            }
            observations[count++] = new Observation(observations[left].z, sum / (right - left));
            left = right;
        }
        if (count < 4 * LOWER_CYCLES + 1) return null;
        double span = observations[count - 1].z - observations[0].z;
        double[] gaps = new double[count - 1];
        int changes = 0;
        for (int i = 0; i < gaps.length; i++) {
            gaps[i] = observations[i + 1].z - observations[i].z;
            if ((observations[i].y > 0) != (observations[i + 1].y > 0)) changes++;
        }
        // A lower bound on observed reversals spares trends and poorly observed short arcs a high-band scan.
        if (changes < LOWER_CYCLES) return null;
        Arrays.sort(gaps);
        if (gaps[gaps.length - 1] > span / 8) return null;
        double upperQuartileGap = gaps[3 * (gaps.length - 1) / 4];
        double maximumCycles = Math.min(UPPER_CYCLES, Math.min(count, span / upperQuartileGap) / 4);
        if (maximumCycles <= LOWER_CYCLES) return null;
        double[][] times = new double[count][1];
        double[] response = new double[count];
        for (int i = 0; i < count; i++) {
            times[i][0] = observations[i].z;
            response[i] = observations[i].y;
        }
        double omega = HarmonicFrequencySearch.estimateHigherBand(times, response, maximumCycles);
        double radiansPerCycle = 2 * Math.PI / span;
        return omega > LOWER_CYCLES * radiansPerCycle ? new Peak(omega, maximumCycles * radiansPerCycle) : null;
    }
}
