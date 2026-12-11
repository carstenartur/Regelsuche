package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class MultipleShootingEvaluationTest {
    @Test void fixedSeedsAreEvaluatedOnceDespiteNonzeroObservationError() {
        var result = MultipleShooting.evaluate(speedProblem(2, 1, true), options(2, 4, 10, .5));
        assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, result.status());
        assertEquals(1, result.evaluations());
        assertEquals(2, result.integrationSteps());
        var estimate = result.estimate().orElseThrow();
        assertEquals(Math.sqrt(14.0 / 3), estimate.observationRms(), 1e-14);
        assertEquals(14, estimate.objective(), 1e-14);
        assertArrayEquals(new double[] {2}, estimate.parameters());
        assertArrayEquals(new double[] {1}, estimate.boundaries().getFirst().state());
    }

    @Test void freeParametersAndInitialStatesAreNotOptimized() {
        var result = MultipleShooting.evaluate(speedProblem(.5, 2, false), options(2, 4, 10, .5));
        assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, result.status());
        assertEquals(1, result.evaluations());
        assertEquals(2, result.integrationSteps());
        var estimate = result.estimate().orElseThrow();
        assertArrayEquals(new double[] {.5}, estimate.parameters());
        assertArrayEquals(new double[] {2}, estimate.boundaries().getFirst().state());
        assertTrue(estimate.observationRms() > 2);
        estimate.parameters()[0] = 100;
        estimate.boundaries().getFirst().state()[0] = 100;
        assertArrayEquals(new double[] {.5}, estimate.parameters());
        assertArrayEquals(new double[] {2}, estimate.boundaries().getFirst().state());
    }

    @Test void parameterFreeEvaluationOwnsReusedRk4DerivativeBuffers() {
        double[] freshTerminal = new double[1], reusedTerminal = new double[1];
        var fresh = exponential(false, freshTerminal);
        var reused = exponential(true, reusedTerminal);
        assertEquals(65.0 / 24, freshTerminal[0], 1e-14);
        assertEquals(freshTerminal[0], reusedTerminal[0]);
        for (var result : List.of(fresh, reused)) {
            assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, result.status());
            assertEquals(1, result.evaluations());
            assertEquals(1, result.integrationSteps());
            assertArrayEquals(new double[0], result.estimate().orElseThrow().parameters());
            assertTrue(result.estimate().orElseThrow().observationRms() < 1e-14);
        }
    }

    @Test void continuityIsCheckedWithoutChangingEitherBoundarySeed() {
        for (double secondSeed : new double[] {2, 3}) {
            var first = new MultipleShooting.Segment(new double[] {0, 1},
                    new double[][] {{1}, {3}}, new double[] {1});
            var second = new MultipleShooting.Segment(new double[] {1, 2},
                    new double[][] {{3}, {5}}, new double[] {secondSeed});
            var problem = new MultipleShooting.Problem(speed(),
                    List.of(new MultipleShooting.Series(List.of(first, second))), new double[] {2},
                    MultipleShooting.Bounds.uniform(1, -5, 5), MultipleShooting.Bounds.uniform(1, -10, 10));
            var result = MultipleShooting.evaluate(problem, options(3, 4, 10, 1));
            assertEquals(secondSeed == 3 ? MultipleShooting.EvaluationStatus.EVALUATED
                    : MultipleShooting.EvaluationStatus.CONTINUITY_NOT_SATISFIED, result.status());
            assertEquals(1, result.evaluations());
            assertEquals(2, result.integrationSteps());
            var estimate = result.estimate().orElseThrow();
            assertEquals(3 - secondSeed, estimate.maximumContinuityError());
            assertArrayEquals(new double[] {secondSeed}, estimate.boundaries().get(1).state());
        }
    }

    @Test void dimensionalLimitsStopBeforeEvaluationAndStepLimitsPreserveActualCounts() {
        var problem = speedProblem(2, 1, false);
        for (var limit : List.of(options(1, 4, 10, .5), options(2, 1, 10, .5))) {
            var result = MultipleShooting.evaluate(problem, limit);
            assertEquals(MultipleShooting.EvaluationStatus.RESOURCE_LIMIT, result.status());
            assertEquals(0, result.evaluations());
            assertEquals(0, result.integrationSteps());
            assertTrue(result.estimate().isEmpty());
        }
        var partial = MultipleShooting.evaluate(problem, options(2, 4, 1, .5));
        assertEquals(MultipleShooting.EvaluationStatus.RESOURCE_LIMIT, partial.status());
        assertEquals(1, partial.evaluations());
        assertEquals(1, partial.integrationSteps());
        assertTrue(partial.estimate().isEmpty());
    }

    @Test void numericalFailureDoesNotPublishAnIncompleteEstimate() {
        var model = new MultipleShooting.Model() {
            @Override public int stateDimension() { return 1; }
            @Override public int parameterDimension() { return 0; }
            @Override public int outputDimension() { return 1; }
            @Override public double[] derivative(double time, double[] state, double[] parameters) {
                return new double[] {Double.NaN};
            }
            @Override public double[] output(double time, double[] state, double[] parameters) { return state; }
        };
        var result = MultipleShooting.evaluate(parameterFree(model), options(1, 3, 10, .5));
        assertEquals(MultipleShooting.EvaluationStatus.NUMERICAL_FAILURE, result.status());
        assertEquals(1, result.evaluations());
        assertEquals(1, result.integrationSteps());
        assertFalse(result.estimate().isPresent());
    }

    @Test void cancellationKeepsTheInterruptFlag() {
        var problem = speedProblem(2, 1, false);
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class,
                    () -> MultipleShooting.evaluate(problem, options(2, 4, 10, .5)));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    @Test void callbackCancellationStopsBetweenStepsAndAtCompletion() {
        var model = new MultipleShooting.Model() {
            @Override public int stateDimension() { return 1; }
            @Override public int parameterDimension() { return 0; }
            @Override public int outputDimension() { return 1; }
            @Override public double[] derivative(double time, double[] state, double[] parameters) {
                Thread.currentThread().interrupt();
                return new double[] {0};
            }
            @Override public double[] output(double time, double[] state, double[] parameters) { return state; }
        };
        for (double step : new double[] {.5, 1}) {
            try {
                assertThrows(CancellationException.class,
                        () -> MultipleShooting.evaluate(parameterFree(model), options(1, 3, 10, step)));
                assertTrue(Thread.currentThread().isInterrupted());
            } finally { Thread.interrupted(); }
        }
    }

    private static MultipleShooting.Problem speedProblem(double parameter, double initial, boolean fixed) {
        var segment = new MultipleShooting.Segment(new double[] {0, .5, 1},
                new double[][] {{0}, {0}, {0}}, new double[] {initial});
        return new MultipleShooting.Problem(speed(), List.of(new MultipleShooting.Series(List.of(segment))),
                new double[] {parameter}, MultipleShooting.Bounds.uniform(1, fixed ? parameter : -5, fixed ? parameter : 5),
                MultipleShooting.Bounds.uniform(1, fixed ? initial : -10, fixed ? initial : 10));
    }

    private static MultipleShooting.Model speed() {
        return new MultipleShooting.Model() {
            @Override public int stateDimension() { return 1; }
            @Override public int parameterDimension() { return 1; }
            @Override public int outputDimension() { return 1; }
            @Override public double[] derivative(double time, double[] state, double[] parameters) {
                return new double[] {parameters[0]};
            }
            @Override public double[] output(double time, double[] state, double[] parameters) { return state; }
        };
    }

    private static MultipleShooting.Problem parameterFree(MultipleShooting.Model model) {
        var segment = new MultipleShooting.Segment(new double[] {0, 1},
                new double[][] {{1}, {65.0 / 24}}, new double[] {1});
        return new MultipleShooting.Problem(model, List.of(new MultipleShooting.Series(List.of(segment))), new double[0],
                MultipleShooting.Bounds.uniform(0, 0, 0), MultipleShooting.Bounds.uniform(1, 1, 1));
    }

    private static MultipleShooting.ForwardEvaluation exponential(boolean reuse, double[] terminal) {
        var model = new MultipleShooting.Model() {
            private final double[] buffer = new double[1];
            @Override public int stateDimension() { return 1; }
            @Override public int parameterDimension() { return 0; }
            @Override public int outputDimension() { return 1; }
            @Override public double[] derivative(double time, double[] state, double[] parameters) {
                buffer[0] = state[0];
                return reuse ? buffer : new double[] {state[0]};
            }
            @Override public double[] output(double time, double[] state, double[] parameters) {
                if (time == 1) terminal[0] = state[0];
                return state;
            }
        };
        return MultipleShooting.evaluate(parameterFree(model), options(1, 3, 10, 1));
    }

    private static MultipleShooting.Options options(int variables, int residuals, long steps, double step) {
        return new MultipleShooting.Options(30, 1, variables, residuals, steps, step, 1e4, 1e-6, 1e-5, 1e-8);
    }
}
