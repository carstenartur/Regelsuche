package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

/** Research-only mechanism comparison; no production preprocessor or automatic error label. */
public class OneDimensionalOutlierStudyTest {
    private static final double MAD_FACTOR = 1.482602218505602;
    private static final ScientificFormula X = ScientificFormula.input(0);
    private static final int SIZE = 257;

    private record Screen(double[] target, boolean[] marked, String status) {}
    private record Data(double[][] x, double[] y, boolean[] spikes,
                        List<ScientificFormula> terms, DoubleUnaryOperator truth) {}

    @Test
    void centeredDerivativeIsZeroAtAnIsolatedImpulseAndNonzeroOnItsNeighbors() {
        double[] y = new double[21];
        y[10] = 8;
        double[] derivative = gradient(y, 1);
        assertEquals(0, derivative[10]);
        assertEquals(4, derivative[9]);
        assertEquals(-4, derivative[11]);
        var direct = screen(grid(y.length, false, new Random(0)), y, "sobel_magnitude");
        assertFalse(direct.marked()[10]);
        assertTrue(direct.marked()[9]);
        assertTrue(direct.marked()[11]);
    }

    @Test
    void pairedGradientsFindTheCentralSpikeWithoutChangingInputOrNeighbors() {
        double[] y = new double[21];
        y[10] = 8;
        var filtered = screen(grid(y.length, false, new Random(0)), y, "paired_sobel");
        assertTrue(filtered.marked()[10]);
        assertEquals(1, count(filtered.marked()));
        assertEquals(0, filtered.target()[10]);
        assertEquals(8, y[10]);
    }

    @Test
    void identicalSamplesOfARealNarrowPulseAndSensorSpikeHaveIdenticalDecisions() {
        var x = grid(21, false, new Random(0));
        double[] pulse = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double z = x[i][0] / .001;
            pulse[i] = 8 * Math.exp(-.5 * z * z);
        }
        double[] spike = new double[x.length];
        spike[10] = 8;
        assertArrayEquals(spike, pulse);
        for (String method : List.of("hampel", "sobel_magnitude", "paired_sobel")) {
            assertArrayEquals(screen(x, spike, method).marked(), screen(x, pulse, method).marked());
        }
        assertTrue(screen(x, pulse, "paired_sobel").marked()[10]);
    }

    @Test
    void sobelVariantsAbstainOnIrregularCoordinates() {
        var x = grid(21, true, new Random(17));
        double[] y = new double[x.length];
        y[10] = 8;
        for (String method : List.of("sobel_magnitude", "paired_sobel")) {
            var result = screen(x, y, method);
            assertEquals("unsupported_grid", result.status());
            assertArrayEquals(y, result.target());
            assertEquals(0, count(result.marked()));
        }
    }

    /** Writes deterministic results to a new directory. No measured outputs are used by a method. */
    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Expected a new output directory");
        Path output = Path.of(args[0]);
        if (Files.exists(output)) throw new IllegalArgumentException("Output directory already exists");
        Files.createDirectories(output);
        var lines = new ArrayList<String>();
        lines.add("scenario,grid,seed,method,status,rmse,extended_rmse,flagged,detected_spikes,"
                + "false_flags,total_spikes,iterations,scale_source,input_sha256,target_sha256,expression");
        var scenarios = List.of("polynomial_exact", "polynomial_white", "polynomial_spikes",
                "boundary_spikes", "wave_spikes", "true_step", "true_peak", "unmodeled_peak", "constant_bias");
        var methods = List.of("least_squares", "huber_mad", "huber_auto", "hampel",
                "sobel_magnitude", "paired_sobel");
        for (String scenario : scenarios) {
            for (boolean irregular : new boolean[]{false, true}) {
                for (int seed = 6101100; seed <= 6101111; seed++) {
                    var data = data(scenario, irregular, seed);
                    String inputHash = hash(Arrays.deepToString(data.x()));
                    String targetHash = hash(Arrays.toString(data.y()));
                    for (String method : methods) {
                        lines.add(evaluate(scenario, irregular, seed, method, data, inputHash, targetHash));
                        if (!inputHash.equals(hash(Arrays.deepToString(data.x())))
                                || !targetHash.equals(hash(Arrays.toString(data.y())))) {
                            throw new IllegalStateException("A method modified its input");
                        }
                    }
                }
            }
        }
        if (lines.size() != 1297) throw new IllegalStateException("Incomplete factorial study");
        Files.write(output.resolve("results.csv"), lines, StandardCharsets.UTF_8);
    }

    private static String evaluate(String scenario, boolean irregular, int seed, String method,
            Data data, String inputHash, String targetHash) {
        EquationModel model;
        boolean[] marked = new boolean[SIZE];
        String status = "applied";
        String scale = "none";
        int iterations = 1;
        if (method.startsWith("huber")) {
            var fit = RobustEquationFit.fit(data.x(), data.y(), method.equals("huber_mad") ? -1 : 0,
                    data.terms()).orElseThrow();
            model = fit.model();
            double[] weights = fit.weights();
            for (int i = 0; i < SIZE; i++) marked[i] = weights[i] < .25;
            iterations = fit.iterations();
            scale = fit.source().name();
        } else {
            var screen = method.equals("least_squares")
                    ? new Screen(data.y().clone(), marked, "baseline") : screen(data.x(), data.y(), method);
            marked = screen.marked();
            status = screen.status();
            model = RobustEquationFit.leastSquares(data.x(), screen.target(), data.terms()).orElseThrow();
        }
        int detected = 0;
        for (int i = 0; i < SIZE; i++) if (marked[i] && data.spikes()[i]) detected++;
        return String.format(Locale.ROOT, "%s,%s,%d,%s,%s,%.17g,%.17g,%d,%d,%d,%d,%d,%s,%s,%s,\"%s\"",
                scenario, irregular ? "jitter" : "uniform", seed, method, status,
                rmse(model, data.truth(), 1), rmse(model, data.truth(), 1.25), count(marked),
                detected, count(marked) - detected, count(data.spikes()), iterations, scale,
                inputHash, targetHash, model.expression().replace("\"", "\"\""));
    }

    private static Data data(String scenario, boolean irregular, int seed) {
        var random = new Random(seed);
        double[][] x = grid(SIZE, irregular, random);
        double center = .105 + .04 * random.nextDouble();
        double width = .005 + .005 * random.nextDouble();
        var terms = new ArrayList<>(List.of(X, X.multiply(X)));
        DoubleUnaryOperator truth = t -> .3 + .7 * t - .4 * t * t;
        if (scenario.equals("wave_spikes")) {
            terms = new ArrayList<>(List.of(X, X.multiply(ScientificFormula.literal(3)).sin(),
                    X.multiply(ScientificFormula.literal(5)).cos()));
            truth = t -> .5 + .3 * t + 1.1 * Math.sin(3 * t) - .4 * Math.cos(5 * t);
        } else if (scenario.equals("true_step")) {
            var step = X.subtract(ScientificFormula.literal(center)).sign();
            terms.add(step);
            truth = t -> .3 + .7 * t - .4 * t * t + 1.25 * Math.signum(t - center);
        } else if (scenario.endsWith("peak")) {
            var z = X.subtract(ScientificFormula.literal(center)).divide(ScientificFormula.literal(width));
            var peak = z.multiply(z).multiply(ScientificFormula.literal(-.5)).exp();
            if (scenario.equals("true_peak")) terms.add(peak);
            truth = t -> .3 + .7 * t - .4 * t * t
                    + 2 * Math.exp(-.5 * Math.pow((t - center) / width, 2));
        }
        double[] y = new double[SIZE];
        boolean[] spikes = new boolean[SIZE];
        for (int i = 0; i < SIZE; i++) {
            y[i] = truth.applyAsDouble(x[i][0]);
            if (!scenario.equals("polynomial_exact")) y[i] += .02 * random.nextGaussian();
            if (scenario.equals("constant_bias")) y[i] += .2;
        }
        if (scenario.equals("polynomial_spikes") || scenario.equals("wave_spikes")) {
            for (int position : new int[]{30, 61, 97, 135, 187, 223}) {
                int index = position + random.nextInt(13) - 6;
                y[index] += (random.nextBoolean() ? 1 : -1) * (4 + 3 * random.nextDouble());
                spikes[index] = true;
            }
        } else if (scenario.equals("boundary_spikes")) {
            y[0] += 6;
            y[SIZE - 1] -= 6;
            spikes[0] = true;
            spikes[SIZE - 1] = true;
        }
        return new Data(x, y, spikes, List.copyOf(terms), truth);
    }

    private static double[][] grid(int size, boolean irregular, Random random) {
        double[][] x = new double[size][1];
        for (int i = 0; i < size; i++) {
            double offset = irregular && i > 0 && i < size - 1 ? .35 * (random.nextDouble() - .5) : 0;
            x[i][0] = -1 + 2 * (i + offset) / (size - 1);
        }
        return x;
    }

    private static Screen screen(double[][] x, double[] y, String method) {
        double[] result = y.clone();
        boolean[] marked = new boolean[y.length];
        boolean sobel = !method.equals("hampel");
        double step = (x[x.length - 1][0] - x[0][0]) / (x.length - 1);
        if (sobel) {
            for (int i = 1; i < x.length; i++) {
                if (Math.abs(x[i][0] - x[i - 1][0] - step) > 1e-8 * step) {
                    return new Screen(result, marked, "unsupported_grid");
                }
            }
        }
        double[] derivative = sobel ? gradient(y, step) : new double[0];
        for (int i = 0; i < y.length; i++) {
            double[] window = Arrays.copyOfRange(y, Math.max(0, i - 3), Math.min(y.length, i + 4));
            double center = median(window);
            double cutoff = 3 * scale(window, center);
            if (!sobel) {
                marked[i] = Math.abs(y[i] - center) > cutoff;
            } else if (i >= 4 && i < y.length - 4) {
                double[] slopes = Arrays.copyOfRange(derivative, i - 4, i + 5);
                double slopeCenter = median(slopes);
                double slopeCutoff = 3 * scale(slopes, slopeCenter);
                if (method.equals("sobel_magnitude")) {
                    marked[i] = Math.abs(derivative[i] - slopeCenter) > slopeCutoff;
                } else {
                    double before = derivative[i - 1] - slopeCenter;
                    double after = derivative[i + 1] - slopeCenter;
                    marked[i] = before * after < 0 && Math.abs(before) > slopeCutoff
                            && Math.abs(after) > slopeCutoff && Math.abs(y[i] - center) > cutoff;
                }
            }
            if (marked[i]) result[i] = center;
        }
        return new Screen(result, marked, "applied");
    }

    private static double[] gradient(double[] y, double step) {
        double[] result = new double[y.length];
        for (int i = 1; i < y.length - 1; i++) result[i] = (y[i + 1] - y[i - 1]) / (2 * step);
        return result;
    }

    private static double scale(double[] data, double center) {
        double[] deviations = new double[data.length];
        double largest = 1;
        for (int i = 0; i < data.length; i++) {
            deviations[i] = Math.abs(data[i] - center);
            largest = Math.max(largest, Math.abs(data[i]));
        }
        return Math.max(64 * Math.ulp(largest), MAD_FACTOR * median(deviations));
    }

    private static double median(double[] data) {
        double[] sorted = data.clone();
        Arrays.sort(sorted);
        return .5 * sorted[(sorted.length - 1) / 2] + .5 * sorted[sorted.length / 2];
    }

    private static int count(boolean[] data) {
        int count = 0;
        for (boolean value : data) if (value) count++;
        return count;
    }

    private static double rmse(EquationModel model, DoubleUnaryOperator truth, double limit) {
        double total = 0;
        for (int i = 0; i <= 1024; i++) {
            double t = -limit + 2 * limit * (i + .25) / 1024.5;
            double error = model.predict(new double[]{t}) - truth.applyAsDouble(t);
            if (!Double.isFinite(error)) throw new IllegalStateException("Undefined evaluation");
            total += error * error;
        }
        return Math.sqrt(total / 1025);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
