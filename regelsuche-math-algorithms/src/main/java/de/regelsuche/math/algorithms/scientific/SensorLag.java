package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.numeric.RadixTwoFourier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.IntStream;

/** Estimate a constant relative delay from two calibration traces, independently of any later event fit. */
public final class SensorLag {
    private static final int MIN_PAIRS = 32;
    private static final int MAX_GRID = 131_072;
    private static final double STRONG_PEAK = .55;
    private static final double MIN_CORRELATION = .30;
    private static final double PEAK_MARGIN = .04;

    private SensorLag() {}

    /**
     * A positive lag means the reference is later. Correlation is signed and evaluated at the
     * winning grid point. Overlap counts valid grid pairs there, not independent observations.
     */
    public record Estimate(double lag, double correlation, int overlap) {
        public Estimate {
            if (!Double.isFinite(lag) || !Double.isFinite(correlation) || Math.abs(correlation) > 1 || overlap < MIN_PAIRS) {
                throw new IllegalArgumentException("Invalid sensor alignment");
            }
        }
    }

    /**
     * Times must use common units and origin. Supports different sampling rates, reversed
     * polarity and unsorted rows. The lag search is symmetric about zero, in time units.
     * Returns empty for insufficient overlap, invalid traces, weak or competing peaks, or
     * a window requiring over 131072 grid points per trace. Use separate calibration data.
     * A peak needs two valid neighboring shifts. At the search boundary a refined
     * estimate outside the limit is rejected, even when its nearest grid point is inside.
     * A lag may include a physical delay and does not by itself establish clock error.
     */
    public static Optional<Estimate> estimate(double[] primaryTime, double[] primary, double[] referenceTime,
                                               double[] reference, double maxAbsLag) {
        if (!(maxAbsLag > 0) || !Double.isFinite(maxAbsLag)) {
            throw new IllegalArgumentException("A finite positive lag limit is required");
        }
        var a = Trace.ordered(primaryTime, primary);
        var b = Trace.ordered(referenceTime, reference);
        if (a == null || b == null) return Optional.empty();
        double step = Math.max(a.pitch, b.pitch);
        double offset = b.start - a.start;
        if (!Double.isFinite(offset)) return Optional.empty();
        var left = a.grid(step);
        var right = b.grid(step);
        if (left == null || right == null) return Optional.empty();
        var result = peak(correlations(left, right), left.length - 1, step, offset, maxAbsLag);
        if (result.isEmpty() || Math.abs(result.get().correlation()) >= STRONG_PEAK) return result;
        // A moderate peak alone is weak evidence. Demand an independent peak search
        // in each half with the same polarity and a lag within two grid intervals.
        return result.filter(estimate -> corroborates(left, right, step, offset, maxAbsLag, estimate));
    }

    private static boolean corroborates(double[] left, double[] right, double step, double offset,
                                         double limit, Estimate estimate) {
        if (Math.min(left.length, right.length) < 2 * MIN_PAIRS) return false;
        for (int half = 0; half < 2; half++) {
            int i = half * left.length / 2, j = half * right.length / 2;
            var a = Arrays.copyOfRange(left, i, (half + 1) * left.length / 2);
            var b = Arrays.copyOfRange(right, j, (half + 1) * right.length / 2);
            var part = peak(correlations(a, b), a.length - 1, step, Math.fma(j - i, step, offset), limit);
            if (part.isEmpty() || part.get().correlation() * estimate.correlation() <= 0
                    || Math.abs(part.get().lag() - estimate.lag()) > 2 * step) return false;
        }
        return true;
    }

    private record Trace(double start, double[] t, double[] y, double pitch) {
        static Trace ordered(double[] time, double[] values) {
            if (time.length != values.length) throw new IllegalArgumentException("One value per time required");
            int n = time.length;
            if (n < MIN_PAIRS) return null;
            var order = IntStream.range(0, n).boxed().toArray(Integer[]::new);
            Arrays.sort(order, Comparator.comparingDouble(i -> time[i]));
            double start = time[order[0]];
            double[] t = new double[n], y = new double[n], intervals = new double[n-1];
            double scale = 0;
            for (int i = 0; i < n; i++) {
                t[i] = time[order[i]] - start;
                y[i] = values[order[i]];
                if (!Double.isFinite(t[i]) || !Double.isFinite(y[i])) return null;
                if (i > 0 && (intervals[i-1] = t[i] - t[i-1]) <= 0) return null;
                scale = Math.max(scale, Math.abs(y[i]));
            }
            if (scale == 0) return null;
            // A rounded division can turn a straight ramp with a large DC component
            // into a reproducible rounding pattern. Scale exactly and remove the DC
            // component before interpolation. A median is insensitive to an edge spike.
            int exponent = Math.getExponent(scale);
            double[] levels = y.clone();
            Arrays.sort(levels);
            double center = Math.scalb(levels[n / 2], -exponent);
            for (int i = 0; i < n; i++) y[i] = Math.scalb(y[i], -exponent) - center;
            Arrays.sort(intervals);
            double pitch = intervals[intervals.length / 2];
            return new Trace(start, t, y, pitch);
        }

        double[] grid(double step) {
            double extent = t[t.length - 1] / step;
            if (!(extent < MAX_GRID)) return null;
            int n = 1 + (int) Math.floor(extent + 1e-8);
            if (n < MIN_PAIRS || n > MAX_GRID) return null;
            double[] samples = new double[n];
            int right = 1;
            for (int i = 0; i < n; i++) {
                double position = Math.min(t[t.length - 1], step * i);
                while (t[right] < position) right++;
                double width = t[right] - t[right - 1];
                double u = (position - t[right - 1]) / width;
                // Keep actual endpoints, but never invent observations across a long gap.
                if (width > 4 * pitch && u > 1e-8 && u < 1 - 1e-8) samples[i] = Double.NaN;
                else samples[i] = Math.fma(u, y[right] - y[right - 1], y[right - 1]);
            }
            return detrend(samples) ? samples : null;
        }
    }

    private static boolean detrend(double[] values) {
        var sorted = Arrays.stream(values).filter(Double::isFinite).sorted().toArray();
        if (sorted.length < MIN_PAIRS) return false;
        double center = sorted[sorted.length / 2];
        Arrays.setAll(sorted, i -> Math.abs(sorted[i] - center));
        Arrays.sort(sorted);
        double clip = 8 * sorted[sorted.length / 2];
        if (clip == 0) clip = 2 * sorted[(int) (.95 * sorted.length)];
        if (clip == 0) return false;
        double sumX = 0, sumY = 0, sumXX = 0, sumXY = 0;
        for (int i = 0; i < values.length; i++) {
            if (!Double.isFinite(values[i])) continue;
            double v = values[i] = Math.clamp(values[i] - center, -clip, clip);
            sumX += i;
            sumY += v;
            sumXX += (double) i * i;
            sumXY += i * v;
        }
        double meanX = sumX / sorted.length, meanY = sumY / sorted.length;
        double slope = (sumXY - meanX * sumY) / (sumXX - meanX * sumX);
        double peak = 0;
        for (int i = 0; i < values.length; i++) {
            if (!Double.isFinite(values[i])) continue;
            values[i] -= meanY + slope * (i - meanX);
            peak = Math.max(peak, Math.abs(values[i]));
        }
        if (!(peak > 1e-12 * clip)) return false;
        for (int i = 0; i < values.length; i++) values[i] /= peak;
        return true;
    }

    private record Spectrum(double[] real, double[] imaginary) {
        static Spectrum transform(double[] series, int size, int power) {
            var re = new double[size];
            var im = new double[size];
            for (int i = 0; i < series.length; i++) {
                double v = series[i];
                if (Double.isFinite(v)) re[i] = power == 0 ? 1 : power == 1 ? v : v * v;
            }
            RadixTwoFourier.forward(re, im);
            return new Spectrum(re, im);
        }

        // Real inverse of conj(X) * Y using the existing forward transform.
        double[] paired(Spectrum other) {
            double[] re = new double[real.length], im = new double[real.length];
            for (int i = 0; i < real.length; i++) {
                re[i] = real[i] * other.real[i] + imaginary[i] * other.imaginary[i];
                im[i] = imaginary[i] * other.real[i] - real[i] * other.imaginary[i];
            }
            RadixTwoFourier.forward(re, im);
            for (int i = 0; i < real.length; i++) re[i] /= real.length;
            return re;
        }
    }

    private record Scores(double[] coefficients, int[] overlap) {}

    private static Scores correlations(double[] a, double[] b) {
        int count = a.length + b.length - 1;
        int size = Integer.highestOneBit(count - 1) << 1;
        var validA = Spectrum.transform(a, size, 0);
        var validB = Spectrum.transform(b, size, 0);
        var x = Spectrum.transform(a, size, 1);
        var y = Spectrum.transform(b, size, 1);
        double[] pairs = validA.paired(validB);
        double[] sx = x.paired(validB), sy = validA.paired(y), xy = x.paired(y);
        double[] xx = Spectrum.transform(a, size, 2).paired(validB);
        double[] yy = validA.paired(Spectrum.transform(b, size, 2));
        int minimum = Math.max(MIN_PAIRS, (int) Math.ceil(.6 * Math.min(a.length, b.length)));
        var rho = new double[count];
        var overlap = new int[count];
        Arrays.fill(rho, Double.NaN);
        for (int i = 0; i < count; i++) {
            int k = (i - (a.length - 1)) & (size - 1);
            int n = overlap[i] = (int) Math.round(pairs[k]);
            if (n < minimum) continue;
            double vx = xx[k] - sx[k] * sx[k] / n;
            double vy = yy[k] - sy[k] * sy[k] / n;
            if (vx > 1e-12 * n && vy > 1e-12 * n) {
                rho[i] = Math.clamp((xy[k] - sx[k] * sy[k] / n) / Math.sqrt(vx * vy), -1, 1);
            }
        }
        return new Scores(rho, overlap);
    }

    private static Optional<Estimate> peak(Scores scores, int zero, double step, double offset, double limit) {
        double[] rho = scores.coefficients;
        int best = -1;
        double largest = 0, runnerUp = 0;
        for (int i = 1; i < rho.length - 1; i++) {
            double lag = Math.fma(i - zero, step, offset);
            if (Math.abs(lag) > limit + .5 * step) continue;
            double strength = Math.abs(rho[i]);
            if (!(strength >= Math.abs(rho[i-1]) && strength > Math.abs(rho[i+1]))) continue;
            if (strength > largest) {
                runnerUp = largest;
                largest = strength;
                best = i;
            } else runnerUp = Math.max(runnerUp, strength);
        }
        if (best < 0 || largest < MIN_CORRELATION || largest - runnerUp < PEAK_MARGIN) return Optional.empty();
        double left = Math.abs(rho[best-1]), right = Math.abs(rho[best+1]);
        double fraction = .5 * (right - left) / (2 * largest - left - right);
        double lag = Math.fma(best - zero + fraction, step, offset);
        if (!(Math.abs(lag) <= limit)) return Optional.empty();
        return Optional.of(new Estimate(lag, rho[best], scores.overlap[best]));
    }
}
