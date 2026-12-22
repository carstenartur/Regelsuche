package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertTrue;
import de.regelsuche.math.algorithms.scientific.DynamicResidualSearch.*;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RobustResidualTest {
    private static Series series(int seed, boolean contaminated) {
        var random = new Random(seed);
        double[] input = new double[1024];
        double[] output = new double[input.length];
        for (int i = 1; i < input.length; i++) {
            double v = input[i] = random.nextDouble(-1, 1);
            output[i] = .6 * v + v * v * v + .25 * output[i - 1];
        }
        if (contaminated) {
            for (int i = 27; i < output.length; i += 40) output[i] += random.nextBoolean() ? 8 : -8;
        }
        return new Series(input, output);
    }

    private static double error(Library library, boolean contaminated) {
        var result = DynamicResidualSearch.select((u, prefix) -> new double[u.length],
                List.of(series(12, contaminated)), List.of(series(13, false)),
                new Budget(50, 1024, 8, 12), library).orElseThrow();
        var test = series(14, false);
        double[] observed = test.output();
        double[] predicted = result.model().simulate(test.input(), Arrays.copyOf(observed, 50));
        double squared = 0;
        for (int i = 50; i < predicted.length; i++) squared += Math.pow(observed[i] - predicted[i], 2);
        return Math.sqrt(squared / (predicted.length - 50));
    }

    @Test void sparseOutputImpulsesDoNotDominateLaggedRegression() {
        assertTrue(error(Library.ROBUST_NONLINEAR, true) < .15 * error(Library.NONLINEAR, true));
    }

    @Test void cleanFeedbackRemainsAccurate() {
        assertTrue(error(Library.ROBUST_NONLINEAR, false) < 1e-10);
    }
}
