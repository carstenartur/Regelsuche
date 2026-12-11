package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class MultipleShootingTest {
    @Test void rk4OwnsDerivativeStagesWhenCallbacksReuseOutputBuffers() {
        double[] freshTerminal = new double[1], reusedTerminal = new double[1];
        var fresh = exponentialFit(false, freshTerminal);
        var reused = exponentialFit(true, reusedTerminal);
        assertEquals(65.0 / 24, freshTerminal[0], 1e-14);
        assertEquals(65.0 / 24, reusedTerminal[0], 1e-14);
        assertEquals(MultipleShooting.Status.CONVERGED, fresh.status());
        assertEquals(fresh.status(), reused.status());
        assertEquals(fresh.estimate().orElseThrow().observationRms(), reused.estimate().orElseThrow().observationRms());
        assertTrue(reused.estimate().orElseThrow().observationRms() < 1e-14);
    }

    @Test void fitsParametersAndExplicitBoundaryStatesWithContinuousPrediction() {
        var first = new MultipleShooting.Segment(new double[] {0, .5, 1},
                new double[][] {{2}, {3}, {4}}, new double[] {1.8});
        var second = new MultipleShooting.Segment(new double[] {1, 1.5, 2},
                new double[][] {{4}, {5}, {6}}, new double[] {4.7});
        var problem = new MultipleShooting.Problem(constantSpeed(), List.of(new MultipleShooting.Series(List.of(first, second))),
                new double[] {.5}, MultipleShooting.Bounds.uniform(1, -5, 5),
                MultipleShooting.Bounds.uniform(1, -10, 10));
        var result = MultipleShooting.fit(problem, MultipleShooting.Options.defaults());
        var estimate = result.estimate().orElseThrow();
        assertEquals(MultipleShooting.Status.CONVERGED, result.status());
        assertEquals(2, estimate.parameters()[0], 1e-5);
        assertEquals(2, estimate.boundaries().get(0).state()[0], 1e-5);
        assertEquals(4, estimate.boundaries().get(1).state()[0], 1e-5);
        assertTrue(estimate.maximumContinuityError() < 1e-6);
        assertTrue(estimate.observationRms() < 1e-5);
    }

    @Test void doesNotReportDiscontinuousSegmentsOrExhaustedWorkAsConverged() {
        var first = new MultipleShooting.Segment(new double[] {0, 1}, new double[][] {{0}, {5}}, new double[] {0});
        var second = new MultipleShooting.Segment(new double[] {1, 2}, new double[][] {{5}, {10}}, new double[] {10});
        var problem = new MultipleShooting.Problem(constantSpeed(), List.of(new MultipleShooting.Series(List.of(first, second))),
                new double[] {0}, MultipleShooting.Bounds.uniform(1, -.01, .01),
                MultipleShooting.Bounds.uniform(1, -20, 20));
        var options = new MultipleShooting.Options(20, 200, 16, 200, 5000, .1, .01, 1e-9, 1e-5, 1e-8);
        var result = MultipleShooting.fit(problem, options);
        assertEquals(MultipleShooting.Status.CONTINUITY_NOT_SATISFIED, result.status());
        var bounded = new MultipleShooting.Options(20, 1, 16, 200, 5000, .1, 1e4, 1e-6, 1e-5, 1e-8);
        assertEquals(MultipleShooting.Status.RESOURCE_LIMIT, MultipleShooting.fit(problem, bounded).status());
    }

    @Test void estimatesUnobservedVelocitiesInsteadOfTreatingSegmentSeedsAsMeasurements() {
        var segments = new java.util.ArrayList<MultipleShooting.Segment>();
        for (int s = 0; s < 2; s++) {
            double[] times = new double[6];
            double[][] observations = new double[6][1];
            for (int k = 0; k < 6; k++) {
                times[k] = s + .2 * k;
                observations[k][0] = Math.cos(Math.sqrt(.7) * times[k]);
            }
            segments.add(new MultipleShooting.Segment(times, observations, new double[] {observations[0][0], .8}));
        }
        var model = new MultipleShooting.Model() {
            @Override public int stateDimension() { return 2; }
            @Override public int parameterDimension() { return 1; }
            @Override public int outputDimension() { return 1; }
            @Override public double[] derivative(double time, double[] state, double[] parameters) {
                return new double[] {state[1], -parameters[0] * state[0]};
            }
            @Override public double[] output(double time, double[] state, double[] parameters) { return new double[] {state[0]}; }
        };
        var problem = new MultipleShooting.Problem(model, List.of(new MultipleShooting.Series(segments)), new double[] {.3},
                MultipleShooting.Bounds.uniform(1, .01, 2), MultipleShooting.Bounds.uniform(2, -3, 3));
        var result = MultipleShooting.fit(problem, MultipleShooting.Options.defaults());
        assertEquals(MultipleShooting.Status.CONVERGED, result.status());
        var estimate = result.estimate().orElseThrow();
        assertEquals(.7, estimate.parameters()[0], 1e-4);
        assertEquals(0, estimate.boundaries().get(0).state()[1], 1e-4);
        assertTrue(estimate.maximumContinuityError() < result.limits().continuityTolerance());
    }

    @Test void cancellationDoesNotClearTheInterruptFlag() {
        var segment = new MultipleShooting.Segment(new double[] {0, 1}, new double[][] {{0}, {2}}, new double[] {0});
        var problem = new MultipleShooting.Problem(constantSpeed(), List.of(new MultipleShooting.Series(List.of(segment))),
                new double[] {1}, MultipleShooting.Bounds.uniform(1, -3, 3), MultipleShooting.Bounds.uniform(1, -3, 3));
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> MultipleShooting.fit(problem, MultipleShooting.Options.defaults()));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    private static MultipleShooting.Model constantSpeed() {
        return new MultipleShooting.Model() {
            @Override public int stateDimension() { return 1; }
            @Override public int parameterDimension() { return 1; }
            @Override public int outputDimension() { return 1; }
            @Override public double[] derivative(double time, double[] state, double[] parameters) {
                return new double[] {parameters[0]};
            }
            @Override public double[] output(double time, double[] state, double[] parameters) { return state.clone(); }
        };
    }

    private static MultipleShooting.Result exponentialFit(boolean reuseBuffer, double[] terminal) {
        var model = new MultipleShooting.Model() {
            private final double[] buffer = new double[1];
            @Override public int stateDimension() { return 1; }
            @Override public int parameterDimension() { return 0; }
            @Override public int outputDimension() { return 1; }
            @Override public double[] derivative(double time, double[] state, double[] parameters) {
                if (!reuseBuffer) return new double[] {state[0]};
                buffer[0] = state[0];
                return buffer;
            }
            @Override public double[] output(double time, double[] state, double[] parameters) {
                if (time == 1) terminal[0] = state[0];
                return state.clone();
            }
        };
        var segment = new MultipleShooting.Segment(new double[] {0, 1},
                new double[][] {{1}, {65.0 / 24}}, new double[] {1});
        var problem = new MultipleShooting.Problem(model, List.of(new MultipleShooting.Series(List.of(segment))),
                new double[0], MultipleShooting.Bounds.uniform(0, 0, 0), MultipleShooting.Bounds.uniform(1, 1, 1));
        var options = new MultipleShooting.Options(1, 20, 2, 4, 100, 1, 1e4, 1e-6, 1e-5, 1e-8);
        return MultipleShooting.fit(problem, options);
    }
}
