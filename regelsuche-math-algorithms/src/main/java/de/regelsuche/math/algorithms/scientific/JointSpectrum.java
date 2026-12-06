package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Frequency starts from the windowed fit residual. The input coordinate spans [-1, 1]. */
final class JointSpectrum {
    private static final int MAX_GRID_INTERVALS = 8192;
    private static final int MAX_IRREGULAR_CYCLES = 96;

    private JointSpectrum() {}

    private record Spectrum(double[] power, double angularStep) {}
    record Peak(double frequency, double power) {}

    static double maximumFrequency(int rows, int intervals) {
        return Math.PI * (intervals > 0 ? intervals * .5 : Math.min(MAX_IRREGULAR_CYCLES, rows * .25));
    }

    static List<Peak> peaks(double[] z, double[] residual, int intervals) {
        double[] windowed = new double[z.length];
        double energy = 0;
        for (int i = 0; i < z.length; i++) {
            // The cosine window is zero at -1 and 1 and suppresses distant side lobes.
            windowed[i] = .5 * (1 + Math.cos(Math.PI * z[i])) * residual[i];
            energy += windowed[i] * windowed[i];
        }
        if (!(energy > 0)) return List.of();
        Spectrum spectrum = intervals > 0 ? regular(z, windowed, intervals) : irregular(z, windowed);
        double[] power = spectrum.power;
        var peaks = new ArrayList<Peak>();
        for (int bin = 1; bin + 1 < power.length; bin++) {
            double frequency = bin * spectrum.angularStep;
            if (frequency >= 1.25 * Math.PI && power[bin] > power[bin - 1] && power[bin] >= power[bin + 1]) {
                peaks.add(new Peak(frequency, power[bin]));
            }
        }
        peaks.sort(Comparator.comparingDouble(Peak::power).reversed());
        // Omit a broad scan when even its strongest line is at the scale of periodogram noise.
        if (peaks.isEmpty() || peaks.getFirst().power < 1.5 * Math.log(power.length) * energy) return List.of();
        double floor = Math.max(energy, .001 * peaks.getFirst().power);
        return peaks.stream().filter(p -> p.power >= floor).limit(5).toList();
    }

    /** Ignore small residuals at crossings and average repeat measurements at one coordinate. */
    static boolean repeatedOscillation(double[] z, double[] residual, double residualSse) {
        Integer[] order = java.util.stream.IntStream.range(0, z.length).boxed().toArray(Integer[]::new);
        Arrays.sort(order, Comparator.comparingDouble(i -> z[i]));
        double threshold = .25 * Math.sqrt(residualSse / z.length);
        int lastSign = 0, changes = 0;
        for (int i = 0; i < order.length;) {
            int end = i + 1;
            double sum = residual[order[i]];
            while (end < order.length && z[order[end]] == z[order[i]]) sum += residual[order[end++]];
            double average = sum / (end - i);
            if (Math.abs(average) > threshold) {
                int sign = average > 0 ? 1 : -1;
                if (lastSign != 0 && sign != lastSign && ++changes >= 4) return true;
                lastSign = sign;
            }
            i = end;
        }
        return false;
    }

    /** Detect integer lattice positions; missing observations need not be consecutive or evenly distributed. */
    static int latticeIntervals(double[] z) {
        double[] sorted = z.clone();
        Arrays.sort(sorted);
        double gap = Double.POSITIVE_INFINITY;
        for (int i = 1; i < sorted.length; i++) {
            double delta = sorted[i] - sorted[i - 1];
            if (delta > 0) gap = Math.min(gap, delta);
        }
        double span = sorted[sorted.length - 1] - sorted[0];
        long count = Math.round(span / gap);
        if (count < 2 || count > MAX_GRID_INTERVALS) return 0;
        for (double value : sorted) {
            double index = (value - sorted[0]) / span * count;
            if (Math.abs(index - Math.rint(index)) > 1e-6) return 0;
        }
        return (int) count;
    }

    private static Spectrum regular(double[] z, double[] windowed, int intervals) {
        // Zero padding only interpolates the periodogram for starting estimates. Missing rows
        // retain their actual grid indices and zero weights. Final fits use observed rows only.
        int length = Integer.highestOneBit(2 * intervals) << 1;
        double[] real = new double[length];
        double[] imaginary = new double[length];
        for (int i = 0; i < z.length; i++) real[(int) Math.round((z[i] + 1) * .5 * intervals)] += windowed[i];
        transform(real, imaginary);
        double[] power = new double[length / 2 + 1];
        for (int i = 0; i < power.length; i++) power[i] = real[i] * real[i] + imaginary[i] * imaginary[i];
        return new Spectrum(power, Math.PI * intervals / length);
    }

    /** In-place radix-two forward FFT. */
    private static void transform(double[] real, double[] imaginary) {
        int n = real.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >>> 1;
            while ((j & bit) != 0) {
                j ^= bit;
                bit >>>= 1;
            }
            j ^= bit;
            if (i < j) {
                double swap = real[i];
                real[i] = real[j];
                real[j] = swap;
            }
        }
        for (int size = 2; size <= n; size <<= 1) {
            int half = size / 2;
            double rotation = -2 * Math.PI / size;
            for (int k = 0; k < half; k++) {
                double c = Math.cos(rotation * k), s = Math.sin(rotation * k);
                for (int i = k; i < n; i += size) {
                    int j = i + half;
                    double re = c * real[j] - s * imaginary[j], im = s * real[j] + c * imaginary[j];
                    real[j] = real[i] - re;
                    imaginary[j] = imaginary[i] - im;
                    real[i] += re;
                    imaginary[i] += im;
                }
            }
        }
    }

    private static Spectrum irregular(double[] z, double[] windowed) {
        // Nonuniform Fourier projection at the true times. Increment the phasor between
        // neighboring trial frequencies rather than binning or interpolating the observations.
        double step = Math.PI / 4;
        int bins = Math.min(MAX_IRREGULAR_CYCLES * 4, z.length) + 1;
        double[] re = new double[bins], im = new double[bins];
        for (int i = 0; i < z.length; i++) {
            double c = Math.cos(step * z[i]), s = Math.sin(step * z[i]);
            double wr = windowed[i], wi = 0;
            for (int k = 1; k < bins; k++) {
                double next = wr * c - wi * s;
                wi = wr * s + wi * c;
                wr = next;
                re[k] += wr;
                im[k] += wi;
            }
        }
        double[] power = new double[bins];
        for (int i = 0; i < bins; i++) power[i] = re[i] * re[i] + im[i] * im[i];
        return new Spectrum(power, step);
    }
}
