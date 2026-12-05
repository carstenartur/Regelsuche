package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

/** A fixed transfer panel with separately sampled training, interpolation and extrapolation points. */
class ScientificEquationTransferTest {

    private static final int TRAINING_ROWS = 720;
    private static final int TEST_ROWS = 700;

    private record Example(String name, int dimensions, boolean required, ToDoubleFunction<double[]> law) {}

    // Case order is part of the original experiment: each index determines three sampling seeds.
    private static final List<Example> EXAMPLES = List.of(
            new Example("signed-affine", 3, true, x -> 1.17 - 0.61 * x[0] + 2.413 * x[2]),
            new Example("mixed-polynomial", 3, true,
                    x -> 0.83 * x[1] - 1.63 * x[0] * x[2] + 0.41 * x[2] * x[2] * x[2]),
            new Example("autonomous-dynamics", 3, true,
                    x -> -1.49 * x[0] - 0.31 * x[1] - 0.273 * x[0] * x[0] * x[1]),
            new Example("independent-forcing", 3, true,
                    x -> -2.17 * x[0] + 0.83 * x[1] + 1.21 * Math.sin(1.753 * x[2] - 0.21)),
            new Example("rational-affine", 3, true,
                    x -> (0.73 + 2.17 * x[0] - 0.31 * x[1]) / (5.1 + 0.61 * x[2])),
            new Example("rational-biquadratic", 3, true,
                    x -> (0.93 * x[1] + 0.34 * x[2]) / (1.83 + 0.32 * x[0] * x[0] + 0.41 * x[2] * x[2])),
            new Example("rational-interaction", 3, true,
                    x -> (1.21 - 0.54 * x[2] * x[0]) / (5.3 + 0.62 * x[1])),
            new Example("unused-plus-shift", 4, true,
                    x -> 3.42 * Math.pow(2.85 + x[0], 1.23) / (2.63 + x[2])),
            new Example("nested-waves", 3, false,
                    x -> 0.82 * Math.exp(Math.sin(1.23 * x[0] * x[1])) - 0.54 * Math.cos(x[2] + x[1])),
            new Example("saturating-vector", 3, false,
                    x -> 1.43 * Math.tanh(1.83 * x[0] - 0.39 * x[1]) + 0.98 * Math.tanh(x[2])));

    @Test
    void transfersAcrossIndependentlySampledIntervals(TestReporter reporter) {
        for (int index = 0; index < EXAMPLES.size(); index++) {
            Example example = EXAMPLES.get(index);
            double[][] inputs = sample(TRAINING_ROWS, example.dimensions(), 778291L + 947L * index, false);
            double[] targets = new double[inputs.length];
            for (int i = 0; i < inputs.length; i++) {
                targets[i] = example.law().applyAsDouble(inputs[i]);
            }
            var model = RegelsucheDiscovery.discoverEquations(inputs, targets).best().orElseThrow().model();
            long testSeed = 881831L + 821L * index;
            double[][] interior = sample(TEST_ROWS, example.dimensions(), testSeed, false);
            double[][] exterior = sample(TEST_ROWS, example.dimensions(), testSeed + 777L, true);
            boolean interiorPass = allWithinTenPercent(example.law(), model::predict, interior);
            boolean exteriorPass = allWithinTenPercent(example.law(), model::predict, exterior);

            String evidence = model.family() + ", ID=" + interiorPass + ", OOD=" + exteriorPass;
            reporter.publishEntry(example.name(), evidence);
            if (example.required()) {
                assertTrue(interiorPass && exteriorPass, () -> example.name() + ": " + evidence);
            }
        }
    }

    private static double[][] sample(int rows, int dimensions, long seed, boolean exterior) {
        var random = new SplittableRandom(seed);
        var points = new double[rows][dimensions];
        for (double[] point : points) {
            for (int j = 0; j < dimensions; j++) {
                point[j] = random.nextDouble(-1.3, 1.3);
            }
            if (exterior) {
                int coordinate = random.nextInt(dimensions);
                int sign = random.nextBoolean() ? 1 : -1;
                point[coordinate] = sign * random.nextDouble(1.6, 2.15);
            }
        }
        return points;
    }

    private static boolean allWithinTenPercent(ToDoubleFunction<double[]> law,
                                               ToDoubleFunction<double[]> predict, double[][] points) {
        for (double[] point : points) {
            double target = law.applyAsDouble(point);
            double estimate = predict.applyAsDouble(point);
            if (!Double.isFinite(estimate) || Math.abs(estimate - target) > 0.1 * Math.abs(target)) {
                return false;
            }
        }
        return true;
    }
}
