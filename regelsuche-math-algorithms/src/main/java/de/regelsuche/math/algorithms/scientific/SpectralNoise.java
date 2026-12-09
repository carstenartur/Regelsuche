package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.numeric.RadixTwoFourier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.IntStream;

/** Robust FFT floor of the residuals from one sampled series, in response units. */
public final class SpectralNoise {
    private static final int MIN_SAMPLES = 64;
    private static final double LOG_TWO = Math.log(2);

    private SpectralNoise() {}

    /**
     * Gaussian-equivalent noise standard deviation and number of positive-frequency bins used.
     * Zero padding and windowing make neighboring bins dependent. The broadband flag is a
     * screening heuristic for a roughly flat spectrum, not a statistical test of whiteness.
     */
    public record Estimate(double sigma, int bins, boolean broadband) {
        public Estimate {
            if (!(sigma > 0) || !Double.isFinite(sigma) || bins < 1) {
                throw new IllegalArgumentException("Expected a finite positive noise scale and bin count");
            }
        }
    }

    /**
     * Accepts observations in any order on a complete uniform grid. Returns empty for incompatible
     * or nonfinite data, fewer than 64 observations, or an unresolved or unrepresentable scale.
     */
    public static Optional<Estimate> estimate(double[] time, double[] residuals) {
        return estimate(time, residuals, false);
    }

    /**
     * Also accepts missing samples on a regular lattice with at least two thirds of its sites
     * observed. Gaps contribute zero weight. No value is imputed at a held-out position.
     */
    public static Optional<Estimate> estimateOnLattice(double[] time, double[] residuals) {
        return estimate(time, residuals, true);
    }

    private static Optional<Estimate> estimate(double[] time, double[] residuals, boolean gaps) {
        int n = time.length;
        if (n != residuals.length || n < MIN_SAMPLES) return Optional.empty();
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(time[i]) || !Double.isFinite(residuals[i])) return Optional.empty();
        }
        Integer[] order = IntStream.range(0, n).boxed().toArray(Integer[]::new);
        Arrays.sort(order, Comparator.comparingDouble(i -> time[i]));
        int[] sites = lattice(time, order, gaps);
        if (sites == null) return Optional.empty();
        double center = median(residuals, 0, n);
        double[] deviations = new double[n];
        Arrays.setAll(deviations, i -> Math.abs(residuals[i] - center));
        double mad = median(deviations, 0, n);
        if (!(mad > 0) || !Double.isFinite(mad)) return Optional.empty();
        int last = sites[n - 1];
        int length = Integer.highestOneBit(last) << 1;
        double[] real = new double[length];
        double energy = 0;
        for (int i = 0; i < n; i++) {
            double value = (residuals[order[i]] - center) / mad;
            // A single impulse contaminates every Fourier bin. Mask only gross deviations
            // for the spectral estimate, leaving the measured values themselves untouched.
            if (Math.abs(value) > 8) continue;
            double weight = .5 - .5 * Math.cos(2 * Math.PI * sites[i] / last);
            real[sites[i]] = value * weight;
            energy += weight * weight;
        }
        return spectrum(real, energy, mad);
    }

    private static int[] lattice(double[] time, Integer[] order, boolean gaps) {
        int n = order.length;
        double step = Double.POSITIVE_INFINITY;
        for (int i = 1; i < n; i++) {
            step = Math.min(step, time[order[i]] - time[order[i - 1]]);
        }
        if (!(step > 0)) return null;
        int[] indices = new int[n];
        long limit = Math.min(1L << 30, gaps ? 3L * n / 2 : n);
        for (int i = 1; i < n; i++) {
            double distance = (time[order[i]] - time[order[i - 1]]) / step;
            if (distance > limit) return null;
            long index = indices[i - 1] + Math.round(distance);
            if (index >= limit) return null;
            indices[i] = (int) index;
        }
        // Check the whole lattice, including cumulative drift. Scaling avoids overflow
        // when finite endpoints lie at opposite extremes of the floating-point range.
        double start = time[order[0]], end = time[order[n - 1]];
        double factor = Double.isFinite(end - start) ? 1 : .5;
        double span = end * factor - start * factor;
        double tolerance = Math.min(.001, Math.max(1e-6, 8 * Math.ulp(Math.max(Math.abs(start), Math.abs(end))) / step));
        for (int i = 1; i < n; i++) {
            double site = (time[order[i]] * factor - start * factor) / span * indices[n - 1];
            if (Math.abs(site - indices[i]) > tolerance) return null;
        }
        return indices;
    }

    private static Optional<Estimate> spectrum(double[] real, double energy, double mad) {
        if (!(energy > 0)) return Optional.empty();
        double[] imaginary = new double[real.length];
        RadixTwoFourier.forward(real, imaginary);
        // Omit DC and the real-valued Nyquist bin. For white Gaussian noise, ordinary
        // bin power has mean sigma² times the window energy and median near mean * ln(2).
        int count = real.length / 2 - 1;
        double[] power = new double[count];
        double peak = real[count + 1] * real[count + 1];
        for (int i = 1; i <= count; i++) {
            power[i - 1] = real[i] * real[i] + imaginary[i] * imaginary[i];
            peak = Math.max(peak, power[i - 1]);
        }
        double floor = median(power, 0, count) / LOG_TWO;
        double sigma = Math.sqrt(floor / energy) * mad;
        if (!(sigma > 0) || !Double.isFinite(sigma)) return Optional.empty();
        double low = median(power, 0, count / 2);
        double high = median(power, count / 2, count);
        // Reject pronounced spectral tilt and isolated lines above the expected noise maxima.
        boolean broadband = Math.max(low, high) <= 4 * Math.min(low, high)
                && peak <= 2.5 * Math.log(count) * floor;
        return Optional.of(new Estimate(sigma, count, broadband));
    }

    private static double median(double[] values, int first, int end) {
        double[] copy = Arrays.copyOfRange(values, first, end);
        Arrays.sort(copy);
        int middle = copy.length / 2;
        if (copy.length % 2 == 1) return copy[middle];
        double a = copy[middle - 1], b = copy[middle];
        return a < 0 && b > 0 ? (a + b) * .5 : a + (b - a) * .5;
    }
}
