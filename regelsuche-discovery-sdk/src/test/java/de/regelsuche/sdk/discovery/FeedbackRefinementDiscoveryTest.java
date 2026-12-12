package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.PolynomialFeedback;
import de.regelsuche.math.algorithms.scientific.PolynomialFeedbackRefinement;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class FeedbackRefinementDiscoveryTest {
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
