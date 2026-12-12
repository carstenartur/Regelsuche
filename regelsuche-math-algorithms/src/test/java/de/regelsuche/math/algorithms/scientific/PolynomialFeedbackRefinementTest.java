package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class PolynomialFeedbackRefinementTest {
    @Test
    void refinesTheRecursiveTrajectoryFromAnImperfectSeed() {
        var shape = new PolynomialFeedback.Shape(1, 0, 1, false);
        var truth = new PolynomialFeedback.Model(shape, new double[] {0.02, 0.3, 0.82});
        var seed = new PolynomialFeedback.Model(shape, new double[] {0.01, 0.22, 0.72});
        double[] input = input(384, 17);
        double[] output = truth.simulate(input, new double[] {0.1});
        double[] inputBefore = input.clone(), outputBefore = output.clone();
        var result = PolynomialFeedbackRefinement.refine(seed, input, output, 1,
                PolynomialFeedbackRefinement.Options.defaults());
        assertTrue(result.finalRmse() < result.initialRmse() * 1e-5, result.toString());
        assertArrayEquals(truth.coefficients(), result.model().coefficients(), 2e-6);
        assertArrayEquals(inputBefore, input);
        assertArrayEquals(outputBefore, output);
        assertArrayEquals(new double[] {0.01, 0.22, 0.72}, seed.coefficients());
    }

    @Test
    void recursiveSensitivitiesMatchIndependentFiniteDifferences() {
        var shape = new PolynomialFeedback.Shape(2, 1, 3, true);
        double[] coefficients = {0.01, 0.2, -0.03, 0.55, 0.02, -0.04, -0.13, 0.01, 0.02, 0.15};
        var model = new PolynomialFeedback.Model(shape, coefficients);
        double[] input = input(64, 51);
        double[] prefix = {0.2, -0.1, 0.05};
        double[] predicted = model.simulate(input, prefix);
        double[][] jacobian = PolynomialFeedbackRefinement.sensitivities(model, input, predicted, prefix.length);
        for (int p = 0; p < coefficients.length; p++) {
            double step = 1e-6;
            double[] plus = coefficients.clone(), minus = coefficients.clone();
            plus[p] += step;
            minus[p] -= step;
            double[] hi = new PolynomialFeedback.Model(shape, plus).simulate(input, prefix);
            double[] lo = new PolynomialFeedback.Model(shape, minus).simulate(input, prefix);
            for (int t = prefix.length; t < input.length; t++) {
                assertEquals((hi[t] - lo[t]) / (2 * step), jacobian[p][t - prefix.length], 2e-8,
                        "parameter " + p + " at sample " + t);
            }
        }
    }

    @Test
    void budgetExhaustionRetainsTheEvaluatedSeed() {
        var shape = new PolynomialFeedback.Shape(1, 0, 1, false);
        var seed = new PolynomialFeedback.Model(shape, new double[] {0, 0.2, 0.7});
        double[] input = input(40, 4), output = new double[40];
        var options = new PolynomialFeedbackRefinement.Options(20, 1, 40, 10_000, 1_000,
                1e-3, 1e-10);
        var result = PolynomialFeedbackRefinement.refine(seed, input, output, 1, options);
        assertEquals(PolynomialFeedbackRefinement.Status.RESOURCE_LIMIT, result.status());
        assertEquals(1, result.evaluations());
        assertArrayEquals(seed.coefficients(), result.model().coefficients());
        assertEquals(result.initialRmse(), result.finalRmse());
        assertTrue(result.work() <= options.maximumWork());
    }

    @Test
    void anActiveCubicBoundDoesNotDiscardOtherCoefficientImprovements() {
        var shape = new PolynomialFeedback.Shape(1, 0, 1, true);
        var seed = new PolynomialFeedback.Model(shape, new double[] {0, .5, 0, 0});
        double[] input = new double[40], output = new double[40];
        java.util.Arrays.fill(input, 1);
        java.util.Arrays.fill(output, 1);
        var result = PolynomialFeedbackRefinement.refine(seed, input, output, 1,
                PolynomialFeedbackRefinement.Options.defaults());
        assertTrue(result.finalRmse() < result.initialRmse() * 1e-4, result.toString());
        assertTrue(result.model().coefficients()[shape.size() - 1] >= 0);
    }

    @Test
    void anUnusedPrefixObservationCannotChangeNormalizationOrConvergence() {
        var shape = new PolynomialFeedback.Shape(1, 0, 1, false);
        var seed = new PolynomialFeedback.Model(shape, new double[] {0, .5, 0});
        double[] input = new double[40], output = new double[40];
        java.util.Arrays.fill(input, 1);
        java.util.Arrays.fill(output, 1);
        var ordinary = PolynomialFeedbackRefinement.refine(seed, input, output, 8,
                PolynomialFeedbackRefinement.Options.defaults());
        output[0] = 1e12; // Older than the recurrence history; never scored or fed back.
        var changed = PolynomialFeedbackRefinement.refine(seed, input, output, 8,
                PolynomialFeedbackRefinement.Options.defaults());
        assertTrue(ordinary.finalRmse() < 1e-10);
        assertEquals(ordinary.status(), changed.status());
        assertEquals(ordinary.evaluations(), changed.evaluations());
        assertEquals(ordinary.finalRmse(), changed.finalRmse());
        assertArrayEquals(ordinary.model().coefficients(), changed.model().coefficients());
    }

    @Test
    void budgetExhaustionKeepsAnAlreadyAcceptedFiniteImprovement() {
        var shape = new PolynomialFeedback.Shape(1, 0, 1, false);
        var seed = new PolynomialFeedback.Model(shape, new double[] {0, .5, 0});
        double[] input = new double[40], output = new double[40];
        java.util.Arrays.fill(input, 1);
        java.util.Arrays.fill(output, 1);
        var options = new PolynomialFeedbackRefinement.Options(20, 2, 40, 10_000, 10_000,
                1e-3, 1e-10);
        var result = PolynomialFeedbackRefinement.refine(seed, input, output, 1, options);
        assertEquals(PolynomialFeedbackRefinement.Status.RESOURCE_LIMIT, result.status());
        assertEquals(2, result.evaluations());
        assertTrue(result.finalRmse() < result.initialRmse() / 100);
        assertArrayEquals(new double[] {0, .5, 0}, seed.coefficients());
        assertTrue(result.work() <= options.maximumWork());
    }

    @Test
    void limitsAreCheckedBeforeAllocatingTheJacobian() {
        var shape = new PolynomialFeedback.Shape(1, 0, 1, false);
        var seed = new PolynomialFeedback.Model(shape, new double[] {0, 0.2, 0.7});
        var options = new PolynomialFeedbackRefinement.Options(20, 30, 40, 2, 1_000,
                1e-3, 1e-10);
        var result = PolynomialFeedbackRefinement.refine(seed, input(40, 4), new double[40], 1, options);
        assertEquals(PolynomialFeedbackRefinement.Status.RESOURCE_LIMIT, result.status());
        assertEquals(0, result.evaluations());
        assertEquals(0, result.work());
        assertArrayEquals(seed.coefficients(), result.model().coefficients());
    }

    @Test
    void implicitCubicRemainsMonotoneAndPredictsIndependentInputs() {
        var shape = new PolynomialFeedback.Shape(1, 0, 3, true);
        var truth = new PolynomialFeedback.Model(shape, new double[] {0, 0.4, 0.7, 0.01, -0.04, 0.2});
        var seed = new PolynomialFeedback.Model(shape, new double[] {0.01, 0.32, 0.61, 0.02, -0.02, 0.15});
        double[] input = input(512, 81), output = truth.simulate(input, new double[] {0.1});
        var result = PolynomialFeedbackRefinement.refine(seed, input, output, 1,
                PolynomialFeedbackRefinement.Options.defaults());
        assertTrue(result.finalRmse() < result.initialRmse() * 1e-3, result.toString());
        assertTrue(result.model().coefficients()[shape.size() - 1] >= 0);
        double[] externalInput = input(512, 82), prefix = {0.2};
        double[] expected = truth.simulate(externalInput, prefix);
        double[] actual = result.model().simulate(externalInput, prefix);
        assertTrue(rmse(expected, actual, 1) < 1e-4);
    }

    @Test
    void invalidTrialsCannotReplaceTheSeedAndCancellationIsPreserved() {
        var shape = new PolynomialFeedback.Shape(1, 0, 1, false);
        var seed = new PolynomialFeedback.Model(shape, new double[] {0, 0.1, 2});
        var result = PolynomialFeedbackRefinement.refine(seed, input(1500, 9), new double[1500], 1,
                PolynomialFeedbackRefinement.Options.defaults());
        assertEquals(PolynomialFeedbackRefinement.Status.NUMERICAL_FAILURE, result.status());
        assertArrayEquals(seed.coefficients(), result.model().coefficients());
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> PolynomialFeedbackRefinement.refine(seed,
                    input(20, 3), new double[20], 1, PolynomialFeedbackRefinement.Options.defaults()));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void rejectsInvalidObservationsAndLimits() {
        var model = new PolynomialFeedback.Model(new PolynomialFeedback.Shape(1, 0, 1, false),
                new double[] {0, 1, 0});
        assertThrows(IllegalArgumentException.class, () -> PolynomialFeedbackRefinement.refine(model,
                new double[] {0, 1}, new double[] {0, Double.NaN}, 1,
                PolynomialFeedbackRefinement.Options.defaults()));
        assertThrows(IllegalArgumentException.class, () -> PolynomialFeedbackRefinement.refine(model,
                new double[3], new double[3], 0, PolynomialFeedbackRefinement.Options.defaults()));
        assertThrows(IllegalArgumentException.class, () -> new PolynomialFeedbackRefinement.Options(
                0, 1, 10, 100, 100, 1e-3, 1e-10));
    }

    static double[] input(int count, long seed) {
        var random = new Random(seed);
        double[] input = new double[count];
        for (int i = 0; i < count; i++) input[i] = 2 * random.nextDouble() - 1;
        return input;
    }

    static double rmse(double[] expected, double[] actual, int warmup) {
        double sum = 0;
        for (int i = warmup; i < expected.length; i++) {
            double error = expected[i] - actual[i];
            sum += error * error;
        }
        return Math.sqrt(sum / (expected.length - warmup));
    }
}
