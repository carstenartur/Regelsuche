package de.regelsuche.sdk.discovery;

import java.util.Arrays;
import java.util.Random;

/**
 * Panel B data reconstructed from its frozen protocol and panel A's exact recovered RNG contract.
 * The original file was lost during executor replacement; no original blob identity is claimed.
 */
final class CalculusConfirmationData {
    static final String[] FAMILIES = {"exponential_cubic", "exponential_sine_linear",
        "positive_power_exponential", "negative_exponential_quadratic", "exponential_quadratic_sine",
        "exponential_root_linear", "exponential_control", "noise_control"};
    static final int[] SEEDS = {4457, 10007};

    private CalculusConfirmationData() {}

    static CalculusStudyData.Data observations(int family, int seed, double noise) {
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
            x[i][0] = .4 + i * spacing + jitter;
            y[i] = family == 7 ? controlNoise.nextGaussian() : response(family, x[i][0]);
        }
        double scale = noise * standardDeviation(y);
        if (family != 7) for (int i = 0; i < count; i++) y[i] += scale * responseNoise.nextGaussian();
        return new CalculusStudyData.Data(x, y);
    }

    static CalculusStudyData.Data external(int family, int seed, boolean extrapolation) {
        var x = new double[201][1];
        var y = new double[201];
        var noise = new Random(seed ^ (extrapolation ? 0x421ad8fL : 0x79ea31L));
        for (int i = 0; i < x.length; i++) {
            x[i][0] = extrapolation ? exteriorPoint(i) : .4 + (i + .5) * 2 / x.length;
            y[i] = family == 7 ? noise.nextGaussian() : response(family, x[i][0]);
        }
        return new CalculusStudyData.Data(x, y);
    }

    private static double exteriorPoint(int row) {
        return row < 100 ? .2 + (row + .5) * .2 / 100 : 2.4 + (row - 100 + .5) * .8 / 101;
    }

    private static double standardDeviation(double[] y) {
        double mean = Arrays.stream(y).average().orElseThrow();
        return Math.sqrt(Arrays.stream(y).map(value -> (value - mean) * (value - mean)).average().orElseThrow());
    }

    private static double response(int family, double x) {
        return switch (family) {
            case 0 -> .9 * Math.exp(.11 * x * x * x - .27 * x);
            case 1 -> 1.2 * Math.exp(.22 * Math.sin(.8 * x) + .18 * x);
            case 2 -> .75 * Math.pow(x, 1.6) * Math.exp(-.28 * x);
            case 3 -> -1.3 * Math.exp(-.12 * x * x + .16 * x);
            case 4 -> 1.1 * Math.exp(.18 * x * x + .12 * Math.sin(x));
            case 5 -> .6 * Math.exp(.3 * Math.sqrt(x) + .11 * x);
            case 6 -> .7 * Math.exp(-.4 * x);
            default -> throw new IllegalArgumentException("noise control has no deterministic response");
        };
    }
}
