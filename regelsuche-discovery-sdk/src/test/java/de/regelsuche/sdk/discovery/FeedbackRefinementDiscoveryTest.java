package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.PolynomialFeedback;
import de.regelsuche.math.algorithms.scientific.PolynomialFeedbackRefinement;
import de.regelsuche.math.algorithms.scientific.PolynomialFeedbackSelection;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class FeedbackRefinementDiscoveryTest {
    @Test
    void delegatesTheValidationChoiceAndFinalRefitEvidence() {
        var shape = new PolynomialFeedback.Shape(1, 0, 1, false);
        var truth = new PolynomialFeedback.Model(shape, new double[] {.01, .12, .96});
        var random = new Random(12001);
        double[] input = new double[1024];
        for (int i = 0; i < input.length; i++) input[i] = 2 * random.nextDouble() - 1;
        double[] output = truth.simulate(input, new double[] {0});
        for (int i = 0; i < output.length; i++) output[i] += .02 * random.nextGaussian();
        var options = PolynomialFeedbackRefinement.Options.defaults();
        var core = PolynomialFeedbackSelection.select(input, output, 512, 8, List.of(shape), .05, options)
                .orElseThrow();
        var sdk = RegelsucheDiscovery.discoverRefinedFeedbackLaw(
                input, output, 512, 8, List.of(shape), .05, options).orElseThrow();
        assertTrue(sdk.refinementSelected());
        assertArrayEquals(core.refitted().coefficients(), sdk.refitted().coefficients());
        assertArrayEquals(core.refittingSeed().coefficients(), sdk.refittingSeed().coefficients());
        assertEquals(core.initialSelection().validationRmse(), sdk.initialSelection().validationRmse());
        assertEquals(core.refinedValidationRmse(), sdk.refinedValidationRmse());
        assertEquals(core.fittingRefinement().work(), sdk.fittingRefinement().work());
        assertEquals(core.refittingRefinement().orElseThrow().status(),
                sdk.refittingRefinement().orElseThrow().status());
        assertEquals(core.refittingRefinement().orElseThrow().work(),
                sdk.refittingRefinement().orElseThrow().work());
    }

    @Test
    void delegatesTheOptionalBoundedFitWithoutChangingCoreEvidence() {
        var seed = new PolynomialFeedback.Model(new PolynomialFeedback.Shape(1, 0, 1, true),
                new double[] {0, .5, 0, 0});
        double[] input = new double[40], output = new double[40];
        Arrays.fill(input, 1);
        Arrays.fill(output, 1);
        var options = new PolynomialFeedbackRefinement.Options(20, 2, 40, 10_000, 10_000, 1e-3, 1e-10);
        var core = PolynomialFeedbackRefinement.refine(seed, input, output, 1, options);
        var sdk = RegelsucheDiscovery.refineFeedbackLaw(seed, input, output, 1, options);
        assertArrayEquals(core.model().coefficients(), sdk.model().coefficients());
        assertEquals(core.status(), sdk.status());
        assertEquals(core.initialRmse(), sdk.initialRmse());
        assertEquals(core.finalRmse(), sdk.finalRmse());
        assertEquals(core.work(), sdk.work());
        assertEquals(core.evaluations(), sdk.evaluations());
        assertEquals(options, sdk.limits());
        assertTrue(sdk.finalRmse() < sdk.initialRmse());
    }
}
