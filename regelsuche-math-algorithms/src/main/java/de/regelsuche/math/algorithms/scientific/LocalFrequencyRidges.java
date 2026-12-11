package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Fitting-only phase starts from local periodograms and crossing regressions on real coordinates. */
final class LocalFrequencyRidges {
    private record Peak(double omega, double gain) {}
    private record Window(double center, List<Peak> peaks) {}
    private LocalFrequencyRidges() {}

    static List<double[]> seeds(double[] z, double[] residual, int maxDegree, int windowCount,
                                int gridPoints, double maxOmega, ModulationWork work) {
        var result = new ArrayList<double[]>();
        crossings(z, residual, maxDegree, maxOmega, result, work);
        var windows = new ArrayList<Window>();
        for (int window = 0; window < windowCount; window++) {
            double center = -0.65 + 1.3 * window / (windowCount - 1);
            var measured = window(z, residual, center, gridPoints, maxOmega, work);
            if (!measured.peaks().isEmpty()) windows.add(measured);
        }
        if (windows.size() < 4) return List.copyOf(result);
        // Following each first-window peak gives bounded alternative paths instead of
        // treating independently strongest peaks as one physical component.
        for (int start = 0; start < windows.getFirst().peaks().size(); start++) {
            double[] locations = new double[windows.size()];
            double[] omega = new double[windows.size()];
            Peak previous = windows.getFirst().peaks().get(start);
            for (int i = 0; i < windows.size(); i++) {
                Window window = windows.get(i);
                Peak selected = previous;
                double best = Double.NEGATIVE_INFINITY;
                for (Peak peak : window.peaks()) {
                    work.reserve(1);
                    double jump = (peak.omega() - previous.omega()) / (4 * Math.PI);
                    double value = Math.log(Math.max(1e-12, peak.gain())) - jump * jump;
                    if (value > best) { best = value; selected = peak; }
                }
                locations[i] = window.center();
                omega[i] = selected.omega();
                previous = selected;
            }
            for (int degree = 1; degree <= maxDegree; degree++) {
                double[] frequency = polynomial(locations, omega, degree - 1, work);
                if (frequency == null) continue;
                double[] phase = new double[degree];
                for (int j = 0; j < degree; j++) phase[j] = frequency[j] / (j + 1);
                append(result, phase, maxOmega, work);
            }
        }
        return List.copyOf(result);
    }

    private static void crossings(double[] z, double[] residual, int maxDegree, double maxOmega,
                                  List<double[]> result, ModulationWork work) {
        work.reserve(20L * z.length);
        double rms = Math.sqrt(Arrays.stream(residual).map(v -> v * v).sum() / residual.length);
        if (!(rms > 0) || !Double.isFinite(rms)) return;
        double threshold = 0.05 * rms;
        var crosses = new ArrayList<Double>();
        int prior = -1;
        for (int i = 0; i < z.length; i++) {
            if (Math.abs(residual[i]) < threshold) continue;
            if (prior >= 0 && Math.signum(residual[i]) != Math.signum(residual[prior])) {
                // The two hysteresis endpoints may straddle a small sample gap.
                double alpha = -residual[prior] / (residual[i] - residual[prior]);
                crosses.add(z[prior] + alpha * (z[i] - z[prior]));
            }
            prior = i;
        }
        if (crosses.size() < 8) return;
        var locations = crosses.stream().mapToDouble(Double::doubleValue).toArray();
        var angles = new double[locations.length];
        for (int i = 0; i < angles.length; i++) angles[i] = i * Math.PI;
        for (int degree = 1; degree <= maxDegree; degree++) {
            double[] coefficients = polynomial(locations, angles, degree, work);
            if (coefficients != null) append(result, Arrays.copyOfRange(coefficients, 1, coefficients.length), maxOmega, work);
        }
    }

    private static double[] polynomial(double[] x, double[] y, int degree, ModulationWork work) {
        if (x.length < degree + 3) return null;
        work.reserve((long) x.length * (degree + 1));
        double[][] columns = new double[degree + 1][x.length];
        for (int i = 0; i < x.length; i++) {
            double power = 1;
            for (int d = 0; d <= degree; d++) { columns[d][i] = power; power *= x[i]; }
        }
        work.system(x.length, columns.length);
        return CenteredLeastSquares.solveUncenteredFullRank(columns, y.clone());
    }

    private static void append(List<double[]> result, double[] phase, double maxOmega, ModulationWork work) {
        work.reserve(128L * phase.length + (long) result.size() * phase.length);
        if (!PolynomialModulationFit.resolved(new double[][]{phase}, maxOmega)) return;
        for (var previous : result) {
            if (previous.length != phase.length) continue;
            double distance = 0;
            for (int i = 0; i < phase.length; i++) distance += Math.abs(phase[i] - previous[i]);
            if (distance < 1e-6) return;
        }
        result.add(phase);
    }

    private static Window window(double[] z, double[] response, double center, int gridPoints,
                                 double maxOmega, ModulationWork work) {
        work.reserve(8L * z.length);
        int count = 0;
        for (double t : z) if (Math.abs(t - center) <= 0.42) count++;
        if (count < 24) return new Window(center, List.of());
        work.windows++;
        double[] x = new double[count], y = new double[count];
        int at = 0;
        for (int i = 0; i < z.length; i++) if (Math.abs(z[i] - center) <= 0.42) {
            x[at] = z[i] - center;
            y[at++] = response[i];
        }
        double xm = Arrays.stream(x).average().orElseThrow(), ym = Arrays.stream(y).average().orElseThrow();
        double xx = 0, xy = 0;
        for (int i = 0; i < count; i++) { x[i] -= xm; y[i] -= ym; xx += x[i] * x[i]; xy += x[i] * y[i]; }
        if (!(xx > 0)) return new Window(center, List.of());
        for (int i = 0; i < count; i++) y[i] -= x[i] * xy / xx;
        double first = Math.PI;
        double spacing = (maxOmega - first) / (gridPoints - 1);
        double[] gains = new double[gridPoints];
        for (int grid = 0; grid < gridPoints; grid++) gains[grid] = gain(x, y, xx, first + grid * spacing, work);
        var peaks = new ArrayList<Peak>();
        for (int grid = 1; grid < gridPoints - 1; grid++) {
            if (gains[grid] > gains[grid - 1] && gains[grid] > gains[grid + 1]) {
                peaks.add(new Peak(first + grid * spacing, gains[grid]));
            }
        }
        work.reserve((long) gridPoints * gridPoints);
        peaks.sort(Comparator.comparingDouble(Peak::gain).reversed().thenComparingDouble(Peak::omega));
        var refined = new ArrayList<Peak>();
        for (Peak peak : peaks.subList(0, Math.min(3, peaks.size()))) {
            double a = peak.omega() - spacing, b = peak.omega() + spacing;
            double ratio = (Math.sqrt(5) - 1) / 2;
            double left = b - ratio * (b - a), right = a + ratio * (b - a);
            double gl = gain(x, y, xx, left, work), gr = gain(x, y, xx, right, work);
            for (int i = 0; i < 16; i++) {
                if (gl >= gr) { b = right; right = left; gr = gl; left = b - ratio * (b - a); gl = gain(x, y, xx, left, work); }
                else { a = left; left = right; gl = gr; right = a + ratio * (b - a); gr = gain(x, y, xx, right, work); }
            }
            refined.add(gl >= gr ? new Peak(left, gl) : new Peak(right, gr));
        }
        return new Window(center + xm, List.copyOf(refined));
    }

    private static double gain(double[] x, double[] y, double xx, double omega, ModulationWork work) {
        work.reserve(40L * x.length + 32);
        double ss = 0, cc = 0, sc = 0, sy = 0, cy = 0, s = 0, c = 0, sx = 0, cx = 0;
        for (int i = 0; i < x.length; i++) {
            double sine = Math.sin(omega * x[i]), cosine = Math.cos(omega * x[i]);
            s += sine; c += cosine; sx += sine * x[i]; cx += cosine * x[i];
            ss += sine * sine; cc += cosine * cosine; sc += sine * cosine;
            sy += sine * y[i]; cy += cosine * y[i];
        }
        ss -= s * s / x.length + sx * sx / xx;
        cc -= c * c / x.length + cx * cx / xx;
        sc -= s * c / x.length + sx * cx / xx;
        double determinant = ss * cc - sc * sc;
        if (!(determinant > 1e-12 * ss * cc)) return 0;
        return Math.max(0, (sy * sy * cc + cy * cy * ss - 2 * sy * cy * sc) / determinant);
    }
}
