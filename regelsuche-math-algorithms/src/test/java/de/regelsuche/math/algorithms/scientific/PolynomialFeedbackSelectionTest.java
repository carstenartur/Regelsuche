package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PolynomialFeedbackSelectionTest {
    private static final int SPLIT = 512;
    private static final int WARMUP = 8;
    private static final PolynomialFeedback.Shape SHAPE = new PolynomialFeedback.Shape(1, 0, 1, false);

    @Test
    void fittingSelectionRetainsTheOriginalQrShapeAndFinalRefit() {
        var data = data();
        var menu = List.of(SHAPE, new PolynomialFeedback.Shape(2, 1, 1, false));
        var prefix = PolynomialFeedback.selectFitted(data.inputs(), data.outputs(), SPLIT, WARMUP,
                menu, .05).orElseThrow();
        var original = PolynomialFeedback.select(data.inputs(), data.outputs(), SPLIT, WARMUP,
                menu, .05).orElseThrow();
        var expectedPrefix = PolynomialFeedback.fit(Arrays.copyOf(data.inputs(), SPLIT),
                Arrays.copyOf(data.outputs(), SPLIT), prefix.fitted().shape()).orElseThrow();
        var expectedRefit = PolynomialFeedback.fit(data.inputs(), data.outputs(), prefix.fitted().shape())
                .orElseThrow();
        assertArrayEquals(expectedPrefix.coefficients(), prefix.fitted().coefficients());
        assertArrayEquals(expectedRefit.coefficients(), original.refitted().coefficients());
        assertEquals(prefix.validationRmse(), original.validationRmse());
    }

    @Test
    void selectsAValidationImprovementAndKeepsBothFitReports() {
        var data = data();
        var result = select(data, PolynomialFeedbackRefinement.Options.defaults());
        assertTrue(result.refinementSelected());
        assertTrue(result.refinedValidationRmse() < result.initialSelection().validationRmse());
        assertEquals(result.refinedValidationRmse(), result.validationRmse());
        var full = result.refittingRefinement().orElseThrow();
        assertArrayEquals(full.model().coefficients(), result.refitted().coefficients());
        assertTrue(result.fittingRefinement().finalRmse() < result.fittingRefinement().initialRmse());
        assertTrue(full.finalRmse() < full.initialRmse());
        assertEquals(PolynomialFeedbackRefinement.Options.defaults(), full.limits());
        assertTrue(full.work() <= full.limits().maximumWork());
    }

    @Test
    void rejectsARefinementWhenTheInitializerPredictsValidationExactly() {
        var data = data();
        var seed = PolynomialFeedback.fit(Arrays.copyOf(data.inputs(), SPLIT),
                Arrays.copyOf(data.outputs(), SPLIT), SHAPE).orElseThrow();
        double[] tail = seed.simulate(Arrays.copyOfRange(data.inputs(), SPLIT, data.inputs().length),
                Arrays.copyOfRange(data.outputs(), SPLIT, SPLIT + WARMUP));
        System.arraycopy(tail, 0, data.outputs(), SPLIT, tail.length);
        var result = select(data, PolynomialFeedbackRefinement.Options.defaults());
        assertEquals(0, result.initialSelection().validationRmse());
        assertTrue(result.refinedValidationRmse() > 0);
        assertFalse(result.refinementSelected());
        assertTrue(result.refittingRefinement().isEmpty());
        assertArrayEquals(result.refittingSeed().coefficients(), result.refitted().coefficients());
        assertEquals(0, result.validationRmse());
    }

    @Test
    void unchangedSeedsAndExactTiesDoNotActivateTheSecondRefinement() {
        var result = select(data(), new PolynomialFeedbackRefinement.Options(
                40, 1, 100_000, 8_000_000, 100_000_000, 1e-3, 1e-10));
        assertEquals(result.initialSelection().validationRmse(), result.refinedValidationRmse());
        assertFalse(result.refinementSelected());
        assertEquals(PolynomialFeedbackRefinement.Status.RESOURCE_LIMIT, result.fittingRefinement().status());
        assertEquals(1, result.fittingRefinement().evaluations());
        assertTrue(result.refittingRefinement().isEmpty());
    }

    @Test
    void finalRefitFailureRemainsVisibleAfterValidationChoosesRefinement() {
        var options = new PolynomialFeedbackRefinement.Options(40, 400, SPLIT, 8_000_000,
                100_000_000, 1e-3, 1e-10);
        var result = select(data(), options);
        assertTrue(result.refinementSelected());
        var full = result.refittingRefinement().orElseThrow();
        assertEquals(PolynomialFeedbackRefinement.Status.RESOURCE_LIMIT, full.status());
        assertEquals(0, full.work());
        assertEquals(0, full.evaluations());
        assertEquals(Double.POSITIVE_INFINITY, full.finalRmse());
        assertArrayEquals(result.refittingSeed().coefficients(), result.refitted().coefficients());
    }

    @Test
    void laterValidationResponsesCannotChangeTheFittingOnlyRefinement() {
        var first = data();
        var original = select(first, PolynomialFeedbackRefinement.Options.defaults());
        double[] before = first.outputs().clone();
        for (int i = SPLIT + WARMUP; i < first.outputs().length; i++) first.outputs()[i] += .2;
        var altered = select(first, PolynomialFeedbackRefinement.Options.defaults());
        assertArrayEquals(original.fittingRefinement().model().coefficients(),
                altered.fittingRefinement().model().coefficients());
        assertEquals(original.fittingRefinement().work(), altered.fittingRefinement().work());
        assertEquals(original.fittingRefinement().finalRmse(), altered.fittingRefinement().finalRmse());
        assertArrayEquals(Arrays.copyOf(before, SPLIT), Arrays.copyOf(first.outputs(), SPLIT));
    }

    @Test
    void invalidConfigurationFailsBeforeFittingAndEmptyMenuAbstains() {
        var data = data();
        assertThrows(NullPointerException.class, () -> select(data, null));
        assertThrows(IllegalArgumentException.class, () -> PolynomialFeedbackSelection.select(
                data.inputs(), data.outputs(), SPLIT, 0, List.of(SHAPE), .05,
                PolynomialFeedbackRefinement.Options.defaults()));
        assertTrue(PolynomialFeedbackSelection.select(data.inputs(), data.outputs(), SPLIT, WARMUP,
                List.of(), .05, PolynomialFeedbackRefinement.Options.defaults()).isEmpty());
    }

    private static PolynomialFeedbackSelection.Result select(Data data,
            PolynomialFeedbackRefinement.Options options) {
        return PolynomialFeedbackSelection.select(data.inputs(), data.outputs(), SPLIT, WARMUP,
                List.of(SHAPE), .05, options).orElseThrow();
    }

    private record Data(double[] inputs, double[] outputs) {}

    private static Data data() {
        var random = new Random(12001);
        double[] input = new double[1024];
        for (int i = 0; i < input.length; i++) input[i] = 2 * random.nextDouble() - 1;
        var truth = new PolynomialFeedback.Model(SHAPE, new double[] {.01, .12, .96});
        double[] output = truth.simulate(input, new double[] {0});
        for (int i = 0; i < output.length; i++) output[i] += .02 * random.nextGaussian();
        return new Data(input, output);
    }
}
