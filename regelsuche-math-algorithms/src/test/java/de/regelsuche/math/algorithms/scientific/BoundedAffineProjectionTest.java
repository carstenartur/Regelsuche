package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class BoundedAffineProjectionTest {
    @Test void agreesWithIndependentActiveSetEnumeration() {
        double[] a = {1, -2, .5}, reference = {.3, -.2, .1}, scales = {.5, 2, 1.3};
        var bounds = MultipleShooting.Bounds.uniform(3, -1, 1);
        for (double target : new double[] {-3.5, -2.5, -1, 0, 1.2, 3, 3.5}) {
            var problem = new BoundedAffineProjection.Problem(a, target, reference, scales, bounds);
            var result = BoundedAffineProjection.project(problem, BoundedAffineProjection.Options.defaults());
            assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.status(), "target=" + target);
            var control = result.control().orElseThrow();
            assertEquals(activeSetMinimum(problem), control.scaledDeparture() * control.scaledDeparture(), 2e-8);
            assertTrue(control.absoluteResidual() <= control.residualTolerance());
            for (double value : control.values()) assertTrue(value >= -1 && value <= 1);
        }
    }

    @Test void controlUnitsAndWholeEquationScalingDoNotChangeThePhysicalSolution() {
        var options = new BoundedAffineProjection.Options(256, 0, 1e-12);
        double[] expected = BoundedAffineProjection.project(new BoundedAffineProjection.Problem(
                new double[] {2, -1}, 1.5, new double[] {.2, .1}, new double[] {.5, 2},
                MultipleShooting.Bounds.uniform(2, -2, 2)), options).control().orElseThrow().values();
        for (double equationScale : new double[] {1e-80, 1, 1e80}) {
            var problem = new BoundedAffineProjection.Problem(new double[] {.002 * equationScale, -equationScale},
                    1.5 * equationScale, new double[] {200, .1}, new double[] {500, 2},
                    new MultipleShooting.Bounds(new double[] {-2000, -2}, new double[] {2000, 2}));
            double[] actual = BoundedAffineProjection.project(problem, options).control().orElseThrow().values();
            assertEquals(expected[0], actual[0] / 1000, 1e-9);
            assertEquals(expected[1], actual[1], 1e-9);
        }
    }

    @Test void fixedControlsZeroDirectionsAndInfeasibleTargetsAreExplicit() {
        var bounds = new MultipleShooting.Bounds(new double[] {.5, 0}, new double[] {.5, 1});
        var feasible = new BoundedAffineProjection.Problem(new double[] {2, 1}, 1.7,
                new double[] {.5, .2}, new double[] {1, 1}, bounds);
        assertArrayEquals(new double[] {.5, .7}, BoundedAffineProjection.project(feasible,
                BoundedAffineProjection.Options.defaults()).control().orElseThrow().values(), 1e-9);
        var impossible = new BoundedAffineProjection.Problem(new double[] {2, 1}, 2.01,
                new double[] {.5, .2}, new double[] {1, 1}, bounds);
        assertEquals(BoundedAffineProjection.Status.INFEASIBLE,
                BoundedAffineProjection.project(impossible, BoundedAffineProjection.Options.defaults()).status());
        for (double target : new double[] {0, 1}) {
            var zero = new BoundedAffineProjection.Problem(new double[] {0, 0}, target,
                    new double[] {.5, .2}, new double[] {1, 1}, bounds);
            assertEquals(target == 0 ? BoundedAffineProjection.Status.FEASIBLE : BoundedAffineProjection.Status.INFEASIBLE,
                    BoundedAffineProjection.project(zero, BoundedAffineProjection.Options.defaults()).status());
        }
    }

    @Test void numericalUnderflowIsNotAnInfeasibilityProofAndFailedWorkIsCounted() {
        var tiny = new BoundedAffineProjection.Problem(new double[] {1e-200}, 1e-200,
                new double[] {0}, new double[] {1e-200}, MultipleShooting.Bounds.uniform(1, 0, 1));
        var result = BoundedAffineProjection.project(tiny, new BoundedAffineProjection.Options(256, 0, 1e-11));
        assertEquals(BoundedAffineProjection.Status.NUMERICAL_FAILURE, result.status());
        assertEquals(1, result.evaluations());
        var huge = new BoundedAffineProjection.Problem(new double[] {Double.MAX_VALUE}, 1,
                new double[] {2}, new double[] {1}, MultipleShooting.Bounds.uniform(1, 0, 2));
        var overflow = BoundedAffineProjection.project(huge, BoundedAffineProjection.Options.defaults());
        assertEquals(BoundedAffineProjection.Status.NUMERICAL_FAILURE, overflow.status());
        assertEquals(1, overflow.evaluations());
        var normalizedUnderflow = new BoundedAffineProjection.Problem(new double[] {1e200, 1e-200}, 1,
                new double[] {0, 0}, new double[] {1, 1},
                new MultipleShooting.Bounds(new double[] {0, 0}, new double[] {0, 1e200}));
        assertEquals(BoundedAffineProjection.Status.NUMERICAL_FAILURE,
                BoundedAffineProjection.project(normalizedUnderflow,
                        new BoundedAffineProjection.Options(256, 0, 1e-11)).status());
    }

    @Test void feasibilityToleranceDoesNotBorrowMagnitudeFromTheOppositeBoundary() {
        var problem = new BoundedAffineProjection.Problem(new double[] {1}, -1,
                new double[] {0}, new double[] {1}, MultipleShooting.Bounds.uniform(1, 0, 1e12));
        var result = BoundedAffineProjection.project(problem, new BoundedAffineProjection.Options(256, 0, 1e-11));
        assertEquals(BoundedAffineProjection.Status.INFEASIBLE, result.status());
        assertEquals(1, result.evaluations());
    }

    @Test void exhaustionNeverPublishesAnUncheckedControl() {
        var problem = new BoundedAffineProjection.Problem(new double[] {1}, .4,
                new double[] {0}, new double[] {1}, MultipleShooting.Bounds.uniform(1, 0, 1));
        var result = BoundedAffineProjection.project(problem, new BoundedAffineProjection.Options(1, 1e-12, 1e-12));
        assertEquals(BoundedAffineProjection.Status.RESOURCE_LIMIT, result.status());
        assertEquals(1, result.evaluations());
        assertTrue(result.control().isEmpty());
    }

    @Test void contractsAreDefensiveAndRejectUnstatedPreferences() {
        double[] a = {1}, r = {0}, s = {1};
        var problem = new BoundedAffineProjection.Problem(a, .4, r, s, MultipleShooting.Bounds.uniform(1, 0, 1));
        a[0] = 0;
        r[0] = 10;
        s[0] = 0;
        problem.coefficients()[0] = 0;
        var control = BoundedAffineProjection.project(problem, BoundedAffineProjection.Options.defaults()).control().orElseThrow();
        control.values()[0] = 99;
        assertEquals(.4, control.values()[0], 1e-9);
        assertThrows(IllegalArgumentException.class, () -> new BoundedAffineProjection.Problem(
                new double[] {1}, 0, new double[] {2}, new double[] {1}, MultipleShooting.Bounds.uniform(1, 0, 1)));
        assertThrows(IllegalArgumentException.class, () -> new BoundedAffineProjection.Problem(
                new double[] {1}, 0, new double[] {0}, new double[] {0}, MultipleShooting.Bounds.uniform(1, 0, 1)));
    }

    @Test void interruptionIsPreserved() {
        var problem = new BoundedAffineProjection.Problem(new double[] {1}, .4,
                new double[] {0}, new double[] {1}, MultipleShooting.Bounds.uniform(1, 0, 1));
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class,
                    () -> BoundedAffineProjection.project(problem, BoundedAffineProjection.Options.defaults()));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    /** Enumerate all lower/free/upper sets, then solve the free affine equality analytically. */
    private static double activeSetMinimum(BoundedAffineProjection.Problem problem) {
        double[] a = problem.coefficients(), r = problem.reference(), s = problem.scales();
        double[] lo = problem.bounds().lower(), hi = problem.bounds().upper();
        double best = Double.POSITIVE_INFINITY;
        int states = (int) Math.pow(3, a.length);
        for (int mask = 0; mask < states; mask++) {
            int digits = mask;
            boolean[] free = new boolean[a.length];
            double[] x = new double[a.length];
            double remaining = problem.target(), denominator = 0;
            for (int i = 0; i < a.length; i++) {
                int state = digits % 3;
                digits /= 3;
                free[i] = state == 1;
                x[i] = state == 0 ? lo[i] : state == 2 ? hi[i] : r[i];
                remaining -= a[i] * x[i];
                if (free[i]) denominator += a[i] * a[i] * s[i] * s[i];
            }
            if (denominator == 0 && Math.abs(remaining) > 1e-9) continue;
            double lambda = denominator == 0 ? 0 : remaining / denominator;
            double objective = 0;
            boolean valid = true;
            for (int i = 0; i < a.length; i++) {
                if (free[i]) x[i] += lambda * a[i] * s[i] * s[i];
                if (x[i] < lo[i] - 1e-9 || x[i] > hi[i] + 1e-9) valid = false;
                double delta = (x[i] - r[i]) / s[i];
                objective += delta * delta;
            }
            if (valid) best = Math.min(best, objective);
        }
        return best;
    }
}
