package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** One-frequency variable projection with a polynomial/elementary nuisance space. */
final class HarmonicFrequencySearch {
    private static final int SAMPLE_ROWS = 128;
    private static final double GRID_STEP = 0.25;
    private static final int GRID_POINTS = 64;

    private HarmonicFrequencySearch() {}

    /** Returns angular frequency on the original feature scale, or NaN for an unresolved harmonic. */
    static double estimate(double[][] x, double[] y, int axis) {
        return estimate(x, y, axis, SAMPLE_ROWS, 1, GRID_POINTS, 0.10, false);
    }

    /** Additional band in cycles over the sampled span, sharing the same nuisance-projected periodogram. */
    static double estimateHigherBand(double[][] x, double[] y, double maximumCycles) {
        int last = (int) Math.floor(maximumCycles / GRID_STEP);
        if (last <= GRID_POINTS) return Double.NaN;
        int size = Math.min(256, x.length);
        double gain = -Math.expm1(-(3 * Math.log(size) + 2 * Math.log(last - GRID_POINTS)) / size);
        return estimate(x, y, 0, size, GRID_POINTS + 1, last, Math.max(0.16, gain), true);
    }

    private static double estimate(double[][] x, double[] y, int axis, int sampleLimit, int firstGrid, int lastGrid,
                                   double minimumGain, boolean boundedRefinement) {
        int size = Math.min(sampleLimit, x.length);
        double[][] sample = new double[size][];
        double[] response = new double[size];
        double magnitude = 0;
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < size; i++) {
            int index = i * (x.length - 1) / (size - 1);
            sample[i] = x[index];
            low = Math.min(low, sample[i][axis]);
            high = Math.max(high, sample[i][axis]);
            response[i] = y[index];
            magnitude = Math.max(magnitude, Math.abs(response[i]));
        }
        double span = high - low;
        if (!(span > 0) || !Double.isFinite(span) || magnitude == 0) return Double.NaN;
        double[] angle = new double[size];
        for (int i = 0; i < size; i++) {
            angle[i] = ((sample[i][axis] - low) / span) * (2 * Math.PI);
            response[i] /= magnitude;
        }
        List<double[]> background = background(sample, axis);
        double total = dot(response, response);
        projectOut(response, background);
        double remaining = dot(response, response);
        if (remaining <= total * 1e-18) return Double.NaN;

        var fit = new Periodogram(angle, background, response);
        double bestError = remaining;
        int best = 0;
        for (int grid = firstGrid; grid <= lastGrid; grid++) {
            double error = fit.error(grid * GRID_STEP);
            if (error < bestError) {
                bestError = error;
                best = grid;
            }
        }
        if (bestError >= remaining * (1 - minimumGain)) return Double.NaN;
        double a = Math.max(GRID_STEP / 2, (best - 1) * GRID_STEP);
        double b = (best + 1) * GRID_STEP;
        if (boundedRefinement) {
            a = Math.max(a, (firstGrid - 1) * GRID_STEP);
            b = Math.min(b, lastGrid * GRID_STEP);
        }
        double ratio = (Math.sqrt(5) - 1) / 2;
        double left = b - ratio * (b - a);
        double right = a + ratio * (b - a);
        double el = fit.error(left);
        double er = fit.error(right);
        for (int i = 0; i < 36; i++) {
            if (el <= er) {
                b = right; right = left; er = el;
                left = b - ratio * (b - a); el = fit.error(left);
            } else {
                a = left; left = right; el = er;
                right = a + ratio * (b - a); er = fit.error(right);
            }
        }
        double cycles = Math.min(el, er) < bestError ? (el <= er ? left : right) : best * GRID_STEP;
        return (2 * Math.PI * cycles) / span;
    }

    private static List<double[]> background(double[][] x, int axis) {
        var basis = new ArrayList<double[]>();
        append(basis, x, row -> 1);
        append(basis, x, row -> row[axis]);
        for (int j = 0; j < x[0].length; j++) {
            if (j == axis) continue;
            int a = j;
            append(basis, x, row -> row[a]);
            append(basis, x, row -> row[a] * row[a]);
            append(basis, x, row -> row[a] * row[a] * row[a]);
            append(basis, x, row -> row[a] * Math.abs(row[a]));
            append(basis, x, row -> Math.sin(row[a]));
            append(basis, x, row -> Math.cos(row[a]));
            for (int k = 0; k < x[0].length; k++) {
                if (k == j || k == axis) continue;
                int b = k;
                if (j < k) append(basis, x, row -> row[a] * row[b]);
                append(basis, x, row -> row[a] * row[a] * row[b]);
            }
        }
        return basis;
    }

    private static void append(List<double[]> basis, double[][] x, ToDoubleFunction<double[]> function) {
        double[] vector = new double[x.length];
        double scale = 0;
        for (int i = 0; i < x.length; i++) {
            vector[i] = function.applyAsDouble(x[i]);
            scale = Math.max(scale, Math.abs(vector[i]));
        }
        if (scale == 0 || !Double.isFinite(scale)) return;
        for (int i = 0; i < vector.length; i++) vector[i] /= scale;
        double original = dot(vector, vector);
        projectOut(vector, basis);
        projectOut(vector, basis);
        double length = Math.sqrt(dot(vector, vector));
        if (length <= 1e-8 * Math.sqrt(original)) return;
        for (int i = 0; i < vector.length; i++) vector[i] /= length;
        basis.add(vector);
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += a[i] * b[i];
        return sum;
    }

    private static void projectOut(double[] vector, List<double[]> basis) {
        for (double[] unit : basis) {
            double projection = dot(vector, unit);
            for (int i = 0; i < vector.length; i++) vector[i] -= projection * unit[i];
        }
    }

    /** Fits both sine and cosine after projecting the response and both columns off the same background. */
    private record Periodogram(double[] angle, List<double[]> background, double[] response,
                               double[] sine, double[] cosine) {
        Periodogram(double[] angle, List<double[]> background, double[] response) {
            this(angle, background, response, new double[angle.length], new double[angle.length]);
        }

        double error(double cycles) {
            for (int i = 0; i < angle.length; i++) {
                sine[i] = Math.sin(cycles * angle[i]);
                cosine[i] = Math.cos(cycles * angle[i]);
            }
            projectOut(sine, background);
            projectOut(cosine, background);
            double ss = dot(sine, sine);
            if (ss < 1e-16) return Double.POSITIVE_INFINITY;
            double projection = dot(sine, cosine) / ss;
            for (int i = 0; i < sine.length; i++) cosine[i] -= projection * sine[i];
            double cc = dot(cosine, cosine);
            if (cc < 1e-16) return Double.POSITIVE_INFINITY;
            double a = dot(response, sine) / ss;
            double b = dot(response, cosine) / cc;
            double sum = 0;
            for (int i = 0; i < sine.length; i++) {
                double delta = response[i] - a * sine[i] - b * cosine[i];
                sum += delta * delta;
            }
            return sum;
        }
    }
}
