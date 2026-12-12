package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Profiles finite-range exponential and power trends while fitting a signed amplitude and a baseline. */
final class GrowthProfileSearch {
    private static final double[] GRID = {-32, -16, -8, -4, -2, -1, -.5, 0, .5, 1, 2, 4, 8, 16, 32};
    private static final double GOLDEN = (Math.sqrt(5) - 1) / 2;

    private GrowthProfileSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        if (y.length < 20) return List.of();
        Range response = Range.of(y);
        if (!(response.scale > 0)) return List.of();
        double[] target = Arrays.stream(y).map(response::normalize).toArray();
        var models = new ArrayList<EquationModel>();
        for (int feature = 0; feature < x[0].length; feature++) {
            int index = feature;
            double[] coordinate = Arrays.stream(x).mapToDouble(row -> row[index]).toArray();
            Integer[] order = new Integer[y.length];
            Arrays.setAll(order, i -> i);
            Arrays.sort(order, Comparator.comparingDouble(i -> coordinate[i]));
            double minX = coordinate[order[0]], maxX = coordinate[order[y.length - 1]];
            add(models, coordinate, order, target, response, index, minX, maxX, false);
            if (minX > 0) {
                add(models, Arrays.stream(coordinate).map(Math::log).toArray(), order, target, response, index, minX, maxX, true);
            }
        }
        return List.copyOf(models);
    }

    private record Range(double center, double scale) {
        static Range of(double[] values) {
            var summary = Arrays.stream(values).summaryStatistics();
            double center = .5 * summary.getMin() + .5 * summary.getMax();
            return new Range(center, Math.max(summary.getMax() - center, center - summary.getMin()));
        }

        double normalize(double value) {
            return (value - center) / scale;
        }
    }

    private static void add(List<EquationModel> models, double[] coordinate, Integer[] order, double[] y,
                            Range response, int feature, double minX, double maxX, boolean power) {
        Range range = Range.of(coordinate);
        if (!(range.scale > 0) || !enoughDistinct(coordinate, order)) return;
        double[] u = Arrays.stream(coordinate).map(range::normalize).toArray();
        var profile = new Profile(u, y, new double[y.length], Arrays.stream(y).average().orElseThrow());
        Fit best = profile.best(localRate(u, y, order));
        Fit linear = profile.fit(0);
        double gain = linear.loss - best.loss;
        // Charge for one nonlinear parameter and prevent roundoff from manufacturing curvature.
        double floor = Math.max(1e-24 * y.length, -Math.expm1(-Math.log(y.length) / y.length) * linear.loss);
        if (gain <= floor || Math.abs(best.shape) >= GRID[GRID.length - 1]) return;
        double rate = best.shape / range.scale;
        double amplitude = response.scale * (best.slope / best.shape);
        double baseline = response.center + response.scale * best.intercept;
        if (!Double.isFinite(rate) || !Double.isFinite(amplitude) || !Double.isFinite(baseline)) return;
        String axis = power ? "log(x" + feature + ")" : "x" + feature;
        String exponent = "(" + rate + "*(" + axis + "-(" + range.center + ")))";
        String expression = "(" + baseline + "+(" + amplitude + ")*(exp(" + exponent + ")-1))";
        ToDoubleFunction<double[]> prediction = row -> {
            double value = power ? Math.log(row[feature]) : row[feature];
            if (!Double.isFinite(value)) return Double.NaN;
            return baseline + amplitude * Math.expm1(rate * (value - range.center));
        };
        prediction = new NativePredictor(prediction, () -> {
            var input = ScientificNativeProgram.input(feature);
            var value = (power ? input.log() : input).requireFinite();
            var argument = ScientificNativeProgram.literal(rate).multiply(value.subtract(ScientificNativeProgram.literal(range.center)));
            return ScientificNativeProgram.literal(baseline).add(ScientificNativeProgram.literal(amplitude).multiply(argument.expm1()));
        });
        models.add(new EquationModel(power ? "profiled_power" : "profiled_exponential", expression,
                power ? 10 : 9, 3, prediction, power ? new SignalComponent.Power(feature, minX, maxX, rate)
                        : new SignalComponent.Exponential(feature, minX, maxX, rate)));
    }

    static final class NativePredictor extends NativeSourcePredictor {
        private final ToDoubleFunction<double[]> prediction;

        private NativePredictor(ToDoubleFunction<double[]> prediction, java.util.function.Supplier<ScientificNativeProgram> factory) {
            super(factory);
            this.prediction = prediction;
        }

        @Override public double applyAsDouble(double[] row) { return prediction.applyAsDouble(row); }
    }

    private static boolean enoughDistinct(double[] values, Integer[] order) {
        int distinct = 1;
        for (int i = 1; i < order.length; i++) {
            if (values[order[i]] != values[order[i - 1]] && ++distinct == 4) return true;
        }
        return false;
    }

    /** Log absolute local slopes of c+a exp(q*u) vary linearly with u; offsets cancel. */
    private static double localRate(double[] u, double[] y, Integer[] order) {
        int windows = 5;
        double[] centers = new double[windows];
        double[] logSlopes = new double[windows];
        double sign = 0;
        for (int i = 0; i < windows; i++) {
            int from = i * u.length / windows;
            int to = (i + 1) * u.length / windows;
            double center = 0, mean = 0;
            for (int j = from; j < to; j++) {
                center += u[order[j]] / (to - from);
                mean += y[order[j]] / (to - from);
            }
            double variance = 0, covariance = 0;
            for (int j = from; j < to; j++) {
                double du = u[order[j]] - center;
                variance += du * du;
                covariance += du * (y[order[j]] - mean);
            }
            double slope = covariance / variance;
            if (!Double.isFinite(slope) || slope == 0 || (i != 0 && Math.signum(slope) != sign)) return Double.NaN;
            sign = Math.signum(slope);
            centers[i] = center;
            logSlopes[i] = Math.log(Math.abs(slope));
        }
        double center = Arrays.stream(centers).average().orElseThrow();
        double sum = 0, variance = 0;
        double mean = Arrays.stream(logSlopes).average().orElseThrow();
        for (int i = 0; i < windows; i++) {
            double du = centers[i] - center;
            sum += du * (logSlopes[i] - mean);
            variance += du * du;
        }
        return sum / variance;
    }

    private record Fit(double shape, double intercept, double slope, double loss) {}

    private record Profile(double[] u, double[] y, double[] basis, double targetMean) {
        Fit fit(double shape) {
            double mean = 0;
            for (int i = 0; i < u.length; i++) {
                basis[i] = shape == 0 ? u[i] : Math.expm1(shape * u[i]) / shape;
                mean += basis[i] / u.length;
            }
            double covariance = 0, variance = 0;
            for (int i = 0; i < u.length; i++) {
                double centered = basis[i] - mean;
                covariance += centered * (y[i] - targetMean);
                variance += centered * centered;
            }
            double slope = covariance / variance;
            double intercept = targetMean - slope * mean;
            double loss = 0;
            for (int i = 0; i < u.length; i++) {
                double residual = (y[i] - targetMean) - slope * (basis[i] - mean);
                loss += residual * residual;
            }
            return new Fit(shape, intercept, slope, loss);
        }

        Fit best(double seed) {
            boolean seeded = Double.isFinite(seed) && Math.abs(seed) < GRID[GRID.length - 1];
            double[] grid = Arrays.copyOf(GRID, GRID.length + (seeded ? 1 : 0));
            if (seeded) {
                grid[GRID.length] = seed;
                Arrays.sort(grid);
            }
            Fit winner = fit(grid[0]);
            int index = 0;
            for (int i = 1; i < grid.length; i++) {
                Fit candidate = fit(grid[i]);
                if (candidate.loss < winner.loss) {
                    winner = candidate;
                    index = i;
                }
            }
            double lo = grid[Math.max(0, index - 1)], hi = grid[Math.min(grid.length - 1, index + 1)];
            Fit a = fit(hi - GOLDEN * (hi - lo)), b = fit(lo + GOLDEN * (hi - lo));
            for (int i = 0; i < 68; i++) {
                if (a.loss <= b.loss) {
                    hi = b.shape;
                    b = a;
                    a = fit(hi - GOLDEN * (hi - lo));
                } else {
                    lo = a.shape;
                    a = b;
                    b = fit(lo + GOLDEN * (hi - lo));
                }
            }
            Fit refined = a.loss < b.loss ? a : b;
            return refined.loss < winner.loss ? refined : winner;
        }
    }
}
