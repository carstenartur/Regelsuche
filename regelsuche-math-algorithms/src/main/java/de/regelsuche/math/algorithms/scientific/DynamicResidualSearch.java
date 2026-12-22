package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Learn a correction to a frozen causal predictor. Each record starts at its
 * own measured prefix. The predictor receives no subsequent measurements.
 * Stability here means a finite-horizon empirical screen, not a proof.
 */
public final class DynamicResidualSearch {
    private DynamicResidualSearch() {}

    @FunctionalInterface
    public interface Predictor {
        double[] simulate(double[] input, double[] prefix);
    }

    public record Series(double[] input, double[] output) {
        public Series {
            input = input.clone();
            output = output.clone();
            if (input.length != output.length || input.length < 2
                    || !finite(input) || !finite(output)) throw new IllegalArgumentException("invalid series");
        }
        @Override public double[] input() { return input.clone(); }
        @Override public double[] output() { return output.clone(); }
    }

    public record Budget(int prefix, int rowLimit, int taps, int trials) {
        public Budget {
            if (taps < 2 || taps > 32 || prefix < Math.max(6, taps+2) || rowLimit < 64 || rowLimit > 200_000
                    || trials < 1 || trials > 12) throw new IllegalArgumentException("invalid search bounds");
        }
    }

    public enum Library { LINEAR, NONLINEAR, EXTENDED_LINEAR, ROBUST_NONLINEAR }

    public record Selection(Model model, double validationRmse, double spectralRmse,
                            int attempted, int rejected, int fitRows) {}

    /** The fitted FIR drives a delayed nonlinear branch. The last term feeds
     * the previous correction back into the next sample. */
    public static final class Model implements Predictor {
        private final Predictor base;
        private final double[] filter;
        private final double[] weights;
        private final int variant;
        private final Library library;

        private Model(Predictor base, double[] filter, double[] weights, int variant, Library library) {
            this.base = base;
            this.filter = filter.clone();
            this.weights = weights.clone();
            this.variant = variant;
            this.library = library;
        }

        public int variant() { return variant; }
        public double[] filter() { return filter.clone(); }
        public double[] weights() { return weights.clone(); }

        @Override public double[] simulate(double[] input, double[] prefix) {
            if (prefix.length < Math.max(6, filter.length+2) || prefix.length >= input.length
                    || (library == Library.EXTENDED_LINEAR && prefix.length < filter.length+5+variant)
                    || !finite(prefix) || !finite(input)) throw new IllegalArgumentException("invalid initialization");
            double[] baseline = base.simulate(input.clone(), prefix.clone()).clone();
            if (baseline.length != input.length) throw new IllegalArgumentException("prediction length");
            if (variant < 0) {
                System.arraycopy(prefix, 0, baseline, 0, prefix.length);
                return baseline;
            }
            double[] result = Arrays.copyOf(prefix, input.length);
            double[] features = new double[weights.length];
            double previous = prefix[prefix.length-1]-baseline[prefix.length-1];
            for (int t = prefix.length; t < input.length; t++) {
                fill(features, input, baseline, filter, t, previous, variant, library);
                previous = dot(weights, features);
                result[t] = baseline[t]+previous;
            }
            return result;
        }
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += a[i]*b[i];
        return sum;
    }

    private static boolean finite(double[] a) {
        for (double v : a) if (!Double.isFinite(v)) return false;
        return true;
    }

    private static double filtered(double[] u, double[] h, int t) {
        double sum = 0;
        for (int i = 0; i < h.length; i++) sum += h[i]*u[t-i];
        return sum;
    }

    private static void fill(double[] z, double[] u, double[] b, double[] h, int t,
                             double previous, int variant, Library library) {
        int n = h.length;
        z[0] = 1;
        for (int i = 0; i < n; i++) z[1+i] = u[t-i];
        z[1+n] = b[t];
        z[2+n] = b[t-1];
        z[3+n] = previous;
        int delay = variant%3;
        for (int j = 0; j < 3; j++) {
            int k = n+4+2*j;
            int s = t-j;
            double v = filtered(u, h, s);
            if (library == Library.EXTENDED_LINEAR) {
                z[k] = u[t-n-2*j-variant];
                z[k+1] = u[t-n-2*j-1-variant];
            } else if (library == Library.LINEAR) {
                z[k] = b[s-2-variant%Math.max(1, n-2)];
                z[k+1] = v;
            } else {
                double x = switch (variant/3) {
                    case 0 -> v;
                    case 1 -> b[s];
                    case 2 -> b[s]-b[s-1];
                    default -> u[s];
                };
                z[k] = delay == 0 ? x*x : delay == 1 ? x*b[s-1] : Math.tanh(x);
                z[k+1] = delay == 2 ? x/(1+x*x) : x*x*x;
            }
        }
    }

    private record Row(Series series, double[] baseline, int t) {}

    /** Uniform quotas prevent a long record from consuming the entire allowance. */
    private static Row[] sample(Predictor base, List<Series> training, Budget budget) {
        int quota = budget.rowLimit/training.size();
        var rows = new java.util.ArrayList<Row>();
        for (Series s : training) {
            int available = s.input.length-budget.prefix-1;
            int count = Math.min(quota, available);
            if (count < 1) throw new IllegalArgumentException("insufficient observations");
            double[] baseline = base.simulate(s.input.clone(), Arrays.copyOf(s.output, budget.prefix)).clone();
            if (baseline.length != s.input.length || !finite(baseline)) return new Row[0];
            for (int i = 0; i < count; i++) {
                int t = budget.prefix+1+(int)((long)i*available/count);
                rows.add(new Row(s, baseline, t));
            }
        }
        return rows.toArray(Row[]::new);
    }

    private static double[] learnFilter(Row[] rows, int taps) {
        double[][] x = new double[taps][rows.length];
        double[] y = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            Row row = rows[i];
            for (int j = 0; j < taps; j++) x[j][i] = row.series.input[row.t-j];
            y[i] = row.series.output[row.t];
        }
        return CenteredLeastSquares.solve(x, y, false);
    }

    private static Model fit(Predictor base, Row[] rows, double[] h, int variant, Library library) {
        double[] features = new double[h.length+10];
        double[][] columns = new double[features.length][rows.length];
        double[] y = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            Row row = rows[i];
            int t = row.t;
            double[] observed = row.series.output;
            fill(features, row.series.input, row.baseline, h, t, observed[t-1]-row.baseline[t-1],
                    variant, library);
            if (!finite(features)) return null;
            for (int j = 0; j < features.length; j++) columns[j][i] = features[j];
            y[i] = observed[t]-row.baseline[t];
        }
        double[] w = library == Library.ROBUST_NONLINEAR
                ? robustFit(columns, y, h.length + 3) : CenteredLeastSquares.solve(columns, y, false);
        if (w == null || !finite(w) || Math.abs(w[h.length+3]) >= 1) return null;
        return new Model(base, h, w, variant, library);
    }

    /** Re-estimate only the selected structure, without inspecting test data. */
    public static Optional<Model> refit(Predictor base, List<Series> training, Budget budget, Model selected) {
        if (training.isEmpty() || budget.taps != selected.filter.length
                || (selected.library == Library.EXTENDED_LINEAR && budget.prefix < budget.taps+5+selected.variant))
            throw new IllegalArgumentException("incompatible refit");
        Row[] rows = sample(base, training, budget);
        if (rows.length <= budget.taps+10) return Optional.empty();
        if (selected.variant < 0) return Optional.of(new Model(base, new double[budget.taps],
                new double[budget.taps+10], -1, selected.library));
        return Optional.ofNullable(fit(base, rows, learnFilter(rows,budget.taps), selected.variant, selected.library));
    }

    /** Score the residual in time and at 16 fixed angular frequencies via Goertzel. */
    private record Score(double time, double spectrum) {
        double loss() { return time + 0.1*spectrum; }
    }

    private static Score score(Model model, List<Series> validation, int prefix, double scale) {
        double sum = 0, power = 0;
        long count = 0;
        for (Series s : validation) {
            if (s.input.length <= prefix) throw new IllegalArgumentException("short validation");
            double[] init = Arrays.copyOf(s.output, prefix);
            double[] y = model.simulate(s.input, init);
            init[prefix-1] += 1e-6*scale;
            double[] perturbed = model.simulate(s.input, init);
            for (int t = prefix; t < y.length; t++) {
                if (!(Math.abs(y[t]) <= 16*scale && Math.abs(y[t]-perturbed[t]) <= 0.1*scale)) return null;
                double r = y[t]-s.output[t];
                sum += r*r;
                count++;
            }
            for (int bin = 1; bin <= 16; bin++) {
                double factor = 2*Math.cos(Math.PI*bin/17);
                double a = 0, b = 0;
                for (int t = prefix; t < y.length; t++) {
                    double next = y[t]-s.output[t]+factor*a-b;
                    b = a;
                    a = next;
                }
                power += Math.max(0, a*a+b*b-factor*a*b)/16;
            }
        }
        var result = new Score(Math.sqrt(sum/count), Math.sqrt(power/count));
        return Double.isFinite(result.loss()) ? result : null;
    }

    public static Optional<Selection> select(Predictor base, List<Series> training, List<Series> validation,
                                              Budget budget, Library library) {
        if (training.isEmpty() || validation.isEmpty() || library == null
                || (library == Library.EXTENDED_LINEAR && budget.prefix < budget.taps+4+budget.trials))
            throw new IllegalArgumentException("invalid selection or short input history");
        Row[] rows = sample(base, training, budget);
        if (rows.length <= budget.taps+10) return Optional.empty();
        double scale = 1e-12;
        for (Series s : training) for (double y : s.output) scale = Math.max(scale, Math.abs(y));
        double[] filter = learnFilter(rows, budget.taps);
        Model winner = null;
        Score best = null;
        int rejected = 0;
        for (int v = -1; v < budget.trials; v++) {
            Model model = v < 0 ? new Model(base, filter, new double[filter.length+10], v, library)
                    : fit(base, rows, filter, v, library);
            Score score = model == null ? null : score(model, validation, budget.prefix, scale);
            if (score == null) rejected++;
            else if (best == null || score.loss() < best.loss() && score.time < best.time) {
                winner = model;
                best = score;
            }
        }
        return winner == null ? Optional.empty() : Optional.of(new Selection(winner, best.time,
                best.spectrum, budget.trials+1, rejected, rows.length));
    }

    /** Three IRLS steps. Also cap the leverage of the lagged measured error.
     * Each QR call destroys its input, so start from the original rows each time. */
    private static double[] robustFit(double[][] columns, double[] target, int lag) {
        int n = target.length;
        double[] residual = new double[n];
        double[] weight = new double[n];
        double lagScale = 6 * medianMagnitude(columns[lag]);
        double[] w = null;
        for (int pass = 0; pass <= 3; pass++) {
            double threshold = 2 * medianMagnitude(residual);
            double[][] design = new double[columns.length][n];
            double[] response = new double[n];
            for (int i = 0; i < n; i++) {
                double previous = Math.abs(columns[lag][i]);
                double leverage = previous > lagScale ? lagScale / previous : 1;
                double error = Math.abs(residual[i]);
                weight[i] = leverage * (error > threshold ? Math.sqrt(threshold / error) : 1);
                response[i] = target[i] * weight[i];
                for (int j = 0; j < columns.length; j++) design[j][i] = columns[j][i] * weight[i];
            }
            w = CenteredLeastSquares.solve(design, response, false);
            if (w == null || !finite(w)) return null;
            System.arraycopy(target, 0, residual, 0, n);
            for (int j = 0; j < columns.length; j++) {
                for (int i = 0; i < n; i++) residual[i] -= w[j] * columns[j][i];
            }
            if (!finite(residual)) return null;
        }
        return w;
    }

    private static double medianMagnitude(double[] values) {
        double[] sorted = values.clone();
        for (int i = 0; i < sorted.length; i++) sorted[i] = Math.abs(sorted[i]);
        Arrays.sort(sorted);
        return Math.max(Math.ulp(sorted[sorted.length - 1]), sorted[sorted.length / 2]);
    }
}
