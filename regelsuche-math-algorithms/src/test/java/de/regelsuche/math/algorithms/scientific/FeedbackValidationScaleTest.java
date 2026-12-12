package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class FeedbackValidationScaleTest {
    @Test void finiteLargeResponsesDoNotLoseAllCandidatesToSquaredErrorOverflow() {
        checkScale(1e200);
    }

    @Test void finiteSmallResponsesDoNotBecomePerfectFitsThroughSquaredErrorUnderflow() {
        checkScale(1e-200);
    }

    private static void checkScale(double scale) {
        var random = new Random(72011);
        double[] input = new double[768];
        for (int i = 0; i < input.length; i++) input[i] = 2 * random.nextDouble() - 1;
        var shape = new PolynomialFeedback.Shape(1, 0, 1, false);
        var truth = new PolynomialFeedback.Model(shape, new double[] {.01, .12, .9});
        double[] output = truth.simulate(input, new double[] {0});
        for (int i = 0; i < output.length; i++) output[i] += .02 * random.nextGaussian();
        var reference = PolynomialFeedback.selectFitted(input, output, 512, 8, List.of(shape), 0).orElseThrow();
        double[] scaled = Arrays.stream(output).map(y -> y * scale).toArray();
        var candidate = PolynomialFeedback.selectFitted(input, scaled, 512, 8, List.of(shape), 0);
        assertTrue(candidate.isPresent(), "a finite model must survive validation at response scale " + scale);
        double error = candidate.orElseThrow().validationRmse() / scale;
        assertTrue(error > 0, "nonzero residuals must not become an exact fit");
        assertEquals(reference.validationRmse(), error, reference.validationRmse() * 1e-10);
    }
}
