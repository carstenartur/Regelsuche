package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import java.util.Arrays;
import java.util.Random;

/** Fixed observations and independent scoring data; never exposes a target formula to a provider. */
final class CalculusStudyData {
    static final String[] FAMILIES = {"log_trend", "exp_trend", "fractional_trend", "sine_trend",
        "reciprocal_trend", "xlog_trend", "exp_quadratic", "power_exp", "affine_control",
        "absolute_control", "noise_control"};
    static final int[] SEEDS = {2657, 7919};

    record Data(double[][] x, double[] y) {}
    record Score(double nmse, int finitePredictions) {}

    private CalculusStudyData() {}

    static Data observations(int family, int seed, double noise) {
        int count = 96;
        var grid = new Random(seed);
        var responseNoise = new Random(seed ^ 0x5e73b91L);
        var controlNoise = new Random(seed ^ 0x32a9f17L);
        var x = new double[count][1];
        var y = new double[count];
        double spacing = 2.0 / (count - 1);
        for (int i = 0; i < count; i++) {
            double jitter = seed == SEEDS[1] && i > 0 && i < count - 1
                    ? (2 * grid.nextDouble() - 1) * .35 * spacing : 0;
            x[i][0] = -.8 + i * spacing + jitter;
            y[i] = family == 10 ? controlNoise.nextGaussian() : response(family, x[i][0]);
        }
        double scale = noise * standardDeviation(y);
        if (family != 10) for (int i = 0; i < count; i++) y[i] += scale * responseNoise.nextGaussian();
        return new Data(x, y);
    }

    static Data external(int family, int seed, boolean extrapolation) {
        var x = new double[201][1];
        var y = new double[201];
        var noise = new Random(seed ^ (extrapolation ? 0x421ad8fL : 0x79ea31L));
        for (int i = 0; i < x.length; i++) {
            x[i][0] = extrapolation ? exteriorPoint(i) : -.8 + (i + .5) * 2 / x.length;
            y[i] = family == 10 ? noise.nextGaussian() : response(family, x[i][0]);
        }
        return new Data(x, y);
    }

    private static double exteriorPoint(int row) {
        return row < 100 ? -1.4 + (row + .5) * .6 / 100 : 1.2 + (row - 100 + .5) * .6 / 101;
    }

    private static double standardDeviation(double[] y) {
        double mean = Arrays.stream(y).average().orElseThrow();
        return Math.sqrt(Arrays.stream(y).map(value -> (value - mean) * (value - mean)).average().orElseThrow());
    }

    private static double response(int family, double x) {
        return switch (family) {
            case 0 -> 1.7 * Math.log(x + 2.6) - .8 * x + .35;
            case 1 -> .9 * Math.exp(.65 * x) + 1.3 * x - .4;
            case 2 -> .65 * Math.pow(x + 2.3, 2.5) - .75 * x + .6;
            case 3 -> 1.2 * Math.sin(1.7 * x + .3) + .4 * x - .2;
            case 4 -> .8 / (x + 2.7) + .55 * x + .9;
            case 5 -> .6 * (x + 2.4) * Math.log(x + 2.4) - .25 * x + .8;
            case 6 -> 1.1 * Math.exp(.18 * x * x + .25 * x);
            case 7 -> .7 * Math.pow(x + 2.4, 1.4) * Math.exp(-.35 * x);
            case 8 -> 1.4 * x - .3;
            case 9 -> .8 * Math.abs(x - .17) + .2;
            default -> throw new IllegalArgumentException("noise control has no deterministic response");
        };
    }

    static Score score(EquationModel model, Data data) {
        double mean = Arrays.stream(data.y()).average().orElseThrow();
        double error = 0;
        double variance = 0;
        int finite = 0;
        for (int i = 0; i < data.y().length; i++) {
            double prediction = model.predict(data.x()[i]);
            if (Double.isFinite(prediction)) finite++;
            double residual = data.y()[i] - prediction;
            double centered = data.y()[i] - mean;
            error += residual * residual;
            variance += centered * centered;
        }
        double nmse = error / variance;
        return new Score(Double.isFinite(nmse) ? nmse : Double.POSITIVE_INFINITY, finite);
    }
}
