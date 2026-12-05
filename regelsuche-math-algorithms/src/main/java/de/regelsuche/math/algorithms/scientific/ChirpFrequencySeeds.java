package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;

/** Estimates a linear frequency law from local periodograms on irregular measurement coordinates. */
final class ChirpFrequencySeeds {
    private ChirpFrequencySeeds() {}

    /** Each pair is a midpoint angular frequency and its slope with respect to z in [-1, 1]. */
    static double[][] estimate(double[] z, double[] detrended, double stationaryOmega, double maxOmega) {
        var seeds = new ArrayList<double[]>(2);
        Window left = measure(z, detrended, true);
        Window right = measure(z, detrended, false);
        if (left != null && right != null) {
            double acceleration = (right.omega - left.omega) / (right.midpoint - left.midpoint);
            double omega = left.omega - acceleration * left.midpoint;
            if (omega > 0 && omega < maxOmega) {
                // A local periodogram averages each half. Keep the initial frequencies at both ends resolvable.
                double limit = 0.99 * Math.min(omega, maxOmega - omega);
                seeds.add(new double[] {omega, Math.clamp(acceleration, -limit, limit)});
            }
        }
        if (stationaryOmega > 0 && stationaryOmega <= maxOmega) {
            seeds.add(new double[] {stationaryOmega, 0});
        }
        return seeds.toArray(double[][]::new);
    }

    private record Window(double midpoint, double omega) {}

    private static Window measure(double[] z, double[] y, boolean left) {
        int count = 0;
        for (double coordinate : z) {
            if ((coordinate < 0) == left) count++;
        }
        if (count < 16) return null;
        double[][] coordinates = new double[count][1];
        double[] response = new double[count];
        int index = 0;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < z.length; i++) {
            if ((z[i] < 0) == left) {
                coordinates[index][0] = z[i];
                response[index++] = y[i];
                min = Math.min(min, z[i]);
                max = Math.max(max, z[i]);
            }
        }
        double span = max - min;
        if (span < 0.5 || Arrays.stream(coordinates).mapToDouble(row -> row[0]).distinct().count() < 12) return null;
        double omega = HarmonicFrequencySearch.estimate(coordinates, response, 0);
        // Partial waves are confounded with a residual trend. Require at least three quarters of a cycle.
        if (!(omega * span >= 1.5 * Math.PI)) return null;
        return new Window((min + max) / 2, omega);
    }
}
