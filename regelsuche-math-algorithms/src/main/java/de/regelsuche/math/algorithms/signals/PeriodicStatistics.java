package de.regelsuche.math.algorithms.signals;

/** Statistics for periodic observations and complex spectra on uniform grids. */
public final class PeriodicStatistics {
    private PeriodicStatistics() {}

    /** A zero count indicates an unobserved phase. */
    public record Bin(int count, double mean, double deviation) {}

    /** Fold a series into equal phase bins, with offset in turns and rate in turns per sample. */
    public static Bin[] fold(double[] values, double rate, double offset, int bins) {
        if (values.length == 0 || !Double.isFinite(rate) || rate <= 0 || rate > 0.5
                || !Double.isFinite(offset) || bins < 1) {
            throw new IllegalArgumentException("Invalid grid");
        }
        int[] count = new int[bins];
        double[] mean = new double[bins];
        double[] m2 = new double[bins];
        offset -= Math.floor(offset);
        for (int i = 0; i < values.length; i++) {
            double v = values[i];
            if (!Double.isFinite(v)) throw new IllegalArgumentException("Nonfinite sample");
            double phase = i * rate + offset;
            int k = Math.min(bins - 1, (int) ((phase - Math.floor(phase)) * bins));
            double delta = v - mean[k];
            mean[k] += delta / ++count[k];
            m2[k] += delta * (v - mean[k]);
        }
        Bin[] result = new Bin[bins];
        for (int k = 0; k < bins; k++) {
            double variance = m2[k] / Math.max(1, count[k]);
            result[k] = new Bin(count[k], mean[k], Math.sqrt(Math.max(0, variance)));
        }
        return result;
    }

    /** Magnitude of normalized complex inner product over [start,end) and a shifted band. */
    public static double coherence(double[] real, double[] imag, int start, int end, int shift) {
        if (real.length != imag.length || start < 0 || end <= start || shift < 0
                || end > real.length - shift) throw new IllegalArgumentException("Invalid bands");
        double a = 0, b = 0;
        for (int i = start; i < end; i++) {
            a = Math.max(a, Math.max(Math.abs(real[i]), Math.abs(imag[i])));
            b = Math.max(b, Math.max(Math.abs(real[i+shift]), Math.abs(imag[i+shift])));
        }
        if (!Double.isFinite(a) || !Double.isFinite(b)) throw new IllegalArgumentException("Nonfinite bin");
        if (a == 0 || b == 0) return 0;
        double re = 0, im = 0, left = 0, right = 0;
        for (int i = start; i < end; i++) {
            double x = real[i]/a, y = imag[i]/a;
            double u = real[i+shift]/b, v = imag[i+shift]/b;
            re += x*u + y*v;
            im += x*v - y*u;
            left += x*x + y*y;
            right += u*u + v*v;
        }
        return Math.min(1, Math.hypot(re, im) / Math.sqrt(left * right));
    }
}
