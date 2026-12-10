package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class ParticleDynamicsTest {
    private static final ParticleDynamics.Options OPTIONS =
            new ParticleDynamics.Options(new double[] {1, -1}, new double[] {0}, 2, 128, .05);

    @Test void learnsUniformForcesAndTransfersBeyondSymmetricTrainingConditions() {
        var trajectories = new ArrayList<ParticleDynamics.Trajectory>();
        var random = new Random(20261210);
        for (int i = 0; i < 4; i++) trajectories.add(harmonic(random, 3, 61));
        var fit = ParticleDynamics.fit(trajectories, OPTIONS).orElseThrow();
        assertEquals(0, fit.law().massPower());
        assertTrue(fit.validationError() < 1e-12);
        assertTrue(Arrays.stream(fit.law().sourceWeights()).allMatch(w -> Math.abs(w - .07) < 1e-5));
        for (boolean fixed : fit.law().fixed()) assertFalse(fixed, "symmetry is not evidence of an immobile anchor");
        var initial = new ParticleDynamics.State(new double[][] {{.4, .8}, {-1.2, .5}, {.8, -.2}},
                new double[][] {{.1, -.2}, {-.05, .2}, {.3, .1}}, new double[] {1, 2, 4});
        var prediction = fit.law().simulate(initial, 3, .002);
        var actual = harmonicState(initial, 3, .07);
        assertTrue(error(prediction.positions(), actual.positions()) < 1e-8);
        assertTrue(error(ballistic(initial, 3), actual.positions()) > .01);
    }

    @Test void learnsMassDependenceHeterogeneousSourcesAndAnExternalField() {
        var trajectories = new ArrayList<ParticleDynamics.Trajectory>();
        var random = new Random(20261210);
        for (int i = 0; i < 4; i++) trajectories.add(anchored(random, 61));
        var fit = ParticleDynamics.fit(trajectories, OPTIONS).orElseThrow();
        assertEquals(1, fit.law().massPower());
        assertTrue(fit.law().fixed()[0]);
        assertEquals(.7, fit.law().sourceWeights()[0], 5e-4);
        assertEquals(.03, fit.law().linear(), 5e-5);
        assertEquals(.05, fit.law().drift()[0], 5e-5);
        var heldOut = anchored(new Random(20261211), 61, new double[] {50, .8, 1.8, 3.2});
        var initial = new ParticleDynamics.State(heldOut.positions()[0], heldOut.velocities()[0], heldOut.masses());
        var prediction = fit.law().simulate(initial, 2.4, .002);
        assertTrue(error(prediction.positions(), heldOut.positions()[60]) < 1e-7);
        assertTrue(error(ballistic(initial, 2.4), heldOut.positions()[60]) > .01);
    }

    @Test void ballisticDataDoesNotInventAccelerationAndDegenerateDataCanAbstain() {
        var trajectories = new ArrayList<ParticleDynamics.Trajectory>();
        for (int k = 0; k < 3; k++) {
            double[] times = {0, 1, 2, 3, 4};
            double[][][] x = new double[5][2][2], v = new double[5][2][2];
            for (int t = 0; t < 5; t++) for (int i = 0; i < 2; i++) for (int a = 0; a < 2; a++) {
                v[t][i][a] = .25 * (i + a + 1);
                x[t][i][a] = (i == 0 ? -1 : 1) * (2 + a + k) + times[t] * v[t][i][a];
            }
            trajectories.add(new ParticleDynamics.Trajectory(times, x, v, new double[] {1, 2}));
        }
        var fit = ParticleDynamics.fit(trajectories, OPTIONS).orElseThrow();
        assertEquals(0, fit.validationError());
        assertTrue(Arrays.stream(fit.law().sourceWeights()).allMatch(w -> w == 0));
        var same = new ParticleDynamics.Trajectory(new double[] {0, 1, 2}, new double[3][2][2],
                new double[3][2][2], new double[] {1, 1});
        var singular = new ParticleDynamics.Options(new double[] {-1}, new double[] {0}, 1, 32, .05);
        assertTrue(ParticleDynamics.fit(List.of(same, same), singular).isEmpty());
    }

    @Test void learnsNonlinearHeterogeneousForcesFromAnIndependentIntegrator() {
        var training = new ArrayList<ParticleDynamics.Trajectory>();
        var random = new Random(20261210);
        for (int i = 0; i < 4; i++) training.add(nonlinear(random, 61));
        var options = new ParticleDynamics.Options(new double[] {1, -1}, new double[] {0, .1}, 2, 128, .05);
        var fit = ParticleDynamics.fit(training, options).orElseThrow();
        var restricted = ParticleDynamics.fit(training, new ParticleDynamics.Options(
                new double[] {1, -1}, new double[] {0, .1}, 2, 128, .05, false, false)).orElseThrow();
        assertEquals(-1, fit.law().radialPower());
        assertEquals(1, fit.law().massPower());
        assertTrue(fit.validationError() < 1e-8);
        assertTrue(restricted.validationError() > fit.validationError() * 100);
        var heldOut = nonlinear(new Random(20261211), 61);
        var initial = new ParticleDynamics.State(heldOut.positions()[0], heldOut.velocities()[0], heldOut.masses());
        double learned = error(fit.law().simulate(initial, 2.4, .002).positions(), heldOut.positions()[60]);
        double baseline = error(restricted.law().simulate(initial, 2.4, .002).positions(), heldOut.positions()[60]);
        assertTrue(learned < 1e-7);
        assertTrue(baseline > learned * 100);
        assertTrue(error(ballistic(initial, 2.4), heldOut.positions()[60]) > learned * 100);
    }

    @Test void learnedPairForcesRespectPermutationRotationAndTranslation() {
        var training = new ArrayList<ParticleDynamics.Trajectory>();
        var random = new Random(20261210);
        for (int i = 0; i < 4; i++) training.add(nonlinear(random, 61));
        var options = new ParticleDynamics.Options(new double[] {-1}, new double[] {.1}, 2, 64, .05);
        var law = ParticleDynamics.fit(training, options).orElseThrow().law();
        var heldOut = nonlinear(new Random(20261211), 3);
        var initial = new ParticleDynamics.State(heldOut.positions()[0], heldOut.velocities()[0], heldOut.masses());
        var prediction = law.simulate(initial, 1, .005);
        int[] permutation = {3, 0, 2, 1};
        double[] weights = new double[4], masses = new double[4];
        boolean[] fixed = new boolean[4];
        double[][] x = transform(initial.positions(), permutation, 2, -3);
        double[][] v = transform(initial.velocities(), permutation, 0, 0);
        for (int i = 0; i < 4; i++) {
            weights[i] = law.sourceWeights()[permutation[i]];
            fixed[i] = law.fixed()[permutation[i]];
            masses[i] = initial.masses()[permutation[i]];
        }
        // Transform the fitted affine field as well: x' = R*x+t, b' = R*b-h*t.
        double[] drift = {-law.drift()[1] - 2 * law.linear(), law.drift()[0] + 3 * law.linear()};
        var transformed = new ParticleDynamics.Law(law.radialPower(), law.softening(), law.massPower(),
                weights, law.linear(), drift, fixed);
        var actual = transformed.simulate(new ParticleDynamics.State(x, v, masses), 1, .005);
        assertTrue(error(actual.positions(), transform(prediction.positions(), permutation, 2, -3)) < 1e-25);
        assertTrue(error(actual.velocities(), transform(prediction.velocities(), permutation, 0, 0)) < 1e-25);
    }

    @Test void stateLawAndObservationsAreImmutableAndPhysicalBoundsAreChecked() {
        double[][] x = {{0, 1}, {2, 3}}, v = {{0, 0}, {0, 0}};
        double[] masses = {1, 2};
        var state = new ParticleDynamics.State(x, v, masses);
        x[0][0] = 100;
        masses[0] = -1;
        assertEquals(0, state.positions()[0][0]);
        assertEquals(1, state.masses()[0]);
        state.positions()[0][0] = 200;
        assertEquals(0, state.positions()[0][0]);
        var law = new ParticleDynamics.Law(-1, .1, 1, new double[] {1, 0}, 0, new double[2], new boolean[2]);
        law.sourceWeights()[0] = 100;
        law.fixed()[0] = true;
        assertEquals(1, law.sourceWeights()[0]);
        assertFalse(law.fixed()[0]);
        assertThrows(IllegalArgumentException.class, () -> law.simulate(state, 1e9, .001));
        assertThrows(IllegalArgumentException.class, () -> law.simulate(state, -1, .1));
        assertThrows(IllegalArgumentException.class, () -> new ParticleDynamics.State(x, v, masses));
        assertThrows(IllegalArgumentException.class, () -> new ParticleDynamics.Trajectory(new double[] {0, 1, 1},
                new double[3][2][2], new double[3][2][2], new double[] {1, 2}));
        var t = harmonic(new Random(42), 3, 61);
        t.positions()[0][0][0] = Double.NaN;
        assertTrue(Double.isFinite(t.positions()[0][0][0]));
        assertThrows(IllegalArgumentException.class, () -> ParticleDynamics.fit(List.of(t), OPTIONS));
        var limited = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 2, 1, 0);
        assertEquals(1, ParticleDynamics.fit(List.of(t, harmonic(new Random(43), 3, 61)), limited)
                .orElseThrow().examinedCandidates());
    }

    @Test void cancellationStopsFitAndIntegrationWithoutClearingTheInterruptFlag() {
        var first = harmonic(new Random(42), 3, 61);
        var second = harmonic(new Random(43), 3, 61);
        var law = new ParticleDynamics.Law(1, 0, 0, new double[] {.07, .07, .07}, 0, new double[2], new boolean[3]);
        var initial = new ParticleDynamics.State(first.positions()[0], first.velocities()[0], first.masses());
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> ParticleDynamics.fit(List.of(first, second), OPTIONS));
            assertTrue(Thread.currentThread().isInterrupted());
            assertThrows(CancellationException.class, () -> law.simulate(initial, 10, .001));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test void accelerationDisagreementIsBoundedDeterministicAndRejectsSingularOffers() {
        var weak = new ParticleDynamics.Law(1, 0, 0, new double[] {.1, .1}, 0, new double[2], new boolean[2]);
        var strong = new ParticleDynamics.Law(1, 0, 0, new double[] {.2, .2}, 0, new double[2], new boolean[2]);
        var near = new ParticleDynamics.State(new double[][] {{0, 0}, {1, 0}}, new double[2][2], new double[] {1, 1});
        var far = new ParticleDynamics.State(new double[][] {{0, 0}, {3, 0}}, new double[2][2], new double[] {1, 1});
        assertEquals(1, ParticleDynamics.selectDisagreeing(List.of(weak, strong), List.of(near, far, far)).orElseThrow());
        assertTrue(ParticleDynamics.selectDisagreeing(List.of(weak, weak), List.of(near, far)).isEmpty());
        var singular = new ParticleDynamics.Law(-1, 0, 0, new double[] {.1, .1}, 0, new double[2], new boolean[2]);
        var collision = new ParticleDynamics.State(new double[2][2], new double[2][2], new double[] {1, 1});
        assertEquals(1, ParticleDynamics.selectDisagreeing(List.of(weak, singular), List.of(collision, far)).orElseThrow());
    }

    @Test void weakPositionRowsTransferWithoutUsingCorruptedVelocityDifferences() {
        var training = new ArrayList<ParticleDynamics.Trajectory>();
        var corrupted = new ArrayList<ParticleDynamics.Trajectory>();
        var random = new Random(20261210);
        for (int i = 0; i < 4; i++) {
            var clean = harmonic(random, 4, 61);
            training.add(clean);
            var velocities = clean.velocities();
            for (var frame : velocities) for (var particle : frame) Arrays.fill(particle, 1e6 * (i + 1));
            corrupted.add(new ParticleDynamics.Trajectory(clean.times(), clean.positions(), velocities, clean.masses()));
        }
        var options = new ParticleDynamics.Options(new double[] {1, -1}, new double[] {0}, 8, 128, .05, true, true, true);
        var cleanFit = ParticleDynamics.fit(training, options).orElseThrow();
        var corruptedFit = ParticleDynamics.fit(corrupted, options).orElseThrow();
        assertEquals(cleanFit.validationError(), corruptedFit.validationError());
        assertArrayEquals(cleanFit.law().sourceWeights(), corruptedFit.law().sourceWeights());
        assertArrayEquals(cleanFit.law().drift(), corruptedFit.law().drift());
        var heldOut = harmonic(new Random(20261211), 4, 61);
        var initial = new ParticleDynamics.State(heldOut.positions()[0], heldOut.velocities()[0], heldOut.masses());
        assertTrue(error(corruptedFit.law().simulate(initial, 2.4, .002).positions(), heldOut.positions()[60]) < 1e-5);
        assertThrows(IllegalArgumentException.class, () -> new ParticleDynamics.Options(
                new double[] {1}, new double[] {0}, 1, 128, .05, true, true, true));
    }

    static ParticleDynamics.Trajectory harmonic(Random random, int particles, int samples) {
        double[][] x = new double[particles][2], v = new double[particles][2];
        for (int i = 1; i < particles; i++) for (int a = 0; a < 2; a++) {
            x[i][a] = random.nextDouble() * 4 - 2;
            v[i][a] = random.nextDouble() - .5;
            x[0][a] -= x[i][a];
            v[0][a] -= v[i][a];
        }
        // A centered stationary particle among symmetric orbiters is not a pinned source.
        if (particles == 3) for (int a = 0; a < 2; a++) {
            x[0][a] = 0; v[0][a] = 0; x[2][a] = -x[1][a]; v[2][a] = -v[1][a];
        }
        double[] masses = new double[particles];
        for (int i = 0; i < particles; i++) masses[i] = i + 1;
        var initial = new ParticleDynamics.State(x, v, masses);
        double[] times = new double[samples];
        double[][][] positions = new double[samples][][], velocities = new double[samples][][];
        for (int t = 0; t < samples; t++) {
            times[t] = .04 * t;
            var state = harmonicState(initial, times[t], .07);
            positions[t] = state.positions(); velocities[t] = state.velocities();
        }
        return new ParticleDynamics.Trajectory(times, positions, velocities, masses);
    }

    static ParticleDynamics.State harmonicState(ParticleDynamics.State initial, double time, double coupling) {
        var x = initial.positions(); var v = initial.velocities();
        double omega = Math.sqrt(x.length * coupling);
        for (int a = 0; a < x[0].length; a++) {
            double center = 0, speed = 0;
            for (int i = 0; i < x.length; i++) { center += x[i][a] / x.length; speed += v[i][a] / x.length; }
            for (int i = 0; i < x.length; i++) {
                double position = x[i][a] - center, velocity = v[i][a] - speed;
                x[i][a] = center + speed * time + position * Math.cos(omega * time) + velocity * Math.sin(omega * time) / omega;
                v[i][a] = speed - position * omega * Math.sin(omega * time) + velocity * Math.cos(omega * time);
            }
        }
        return new ParticleDynamics.State(x, v, initial.masses());
    }

    static ParticleDynamics.Trajectory anchored(Random random, int samples) {
        return anchored(random, samples, new double[] {100, 1, 2, 4});
    }

    static ParticleDynamics.Trajectory anchored(Random random, int samples, double[] masses) {
        double[][] origin = new double[4][2], speed = new double[4][2];
        for (int i = 1; i < 4; i++) for (int a = 0; a < 2; a++) {
            origin[i][a] = random.nextDouble() * 6 - 3;
            speed[i][a] = random.nextDouble() - .5;
        }
        double[] times = new double[samples];
        double[][][] x = new double[samples][4][2], v = new double[samples][4][2];
        for (int t = 0; t < samples; t++) {
            times[t] = .04 * t;
            for (int i = 1; i < 4; i++) for (int a = 0; a < 2; a++) {
                double w = Math.sqrt(.7 / masses[i] - .03), equilibrium = (a == 0 ? .05 : -.02) / (w * w);
                x[t][i][a] = equilibrium + (origin[i][a] - equilibrium) * Math.cos(w * times[t])
                        + speed[i][a] * Math.sin(w * times[t]) / w;
                v[t][i][a] = -(origin[i][a] - equilibrium) * w * Math.sin(w * times[t])
                        + speed[i][a] * Math.cos(w * times[t]);
            }
        }
        return new ParticleDynamics.Trajectory(times, x, v, masses);
    }

    static double[][] ballistic(ParticleDynamics.State initial, double time) {
        var x = initial.positions(); var v = initial.velocities();
        for (int i = 0; i < x.length; i++) for (int a = 0; a < x[i].length; a++) x[i][a] += time * v[i][a];
        return x;
    }

    /** Independent RK4 reference uses explicit inverse-distance radial forces, never the fitted Law integrator. */
    static ParticleDynamics.Trajectory nonlinear(Random random, int samples) {
        return nonlinear(random, samples, new double[] {1, 1.5, 2, 3});
    }

    static ParticleDynamics.Trajectory nonlinear(Random random, int samples, double[] masses) {
        double[][] state = new double[4][4];
        for (int i = 0; i < 4; i++) {
            double radius = 2.5 + random.nextDouble(), angle = i * Math.PI / 2 + .1 * random.nextDouble();
            state[i][0] = radius * Math.cos(angle) + random.nextDouble() - .5;
            state[i][1] = radius * Math.sin(angle) + random.nextDouble() - .5;
            state[i][2] = .2 * (random.nextDouble() - .5);
            state[i][3] = .2 * (random.nextDouble() - .5);
        }
        double[] times = new double[samples];
        double[][][] x = new double[samples][4][2], v = new double[samples][4][2];
        for (int t = 0; t < samples; t++) {
            times[t] = .04 * t;
            for (int i = 0; i < 4; i++) for (int a = 0; a < 2; a++) {
                x[t][i][a] = state[i][a]; v[t][i][a] = state[i][a + 2];
            }
            if (t + 1 < samples) for (int step = 0; step < 20; step++) {
                double h = .002;
                double[][] k1 = nonlinearDerivative(state, masses);
                double[][] k2 = nonlinearDerivative(add(state, k1, .5 * h), masses);
                double[][] k3 = nonlinearDerivative(add(state, k2, .5 * h), masses);
                double[][] k4 = nonlinearDerivative(add(state, k3, h), masses);
                for (int i = 0; i < 4; i++) for (int a = 0; a < 4; a++)
                    state[i][a] += h / 6 * (k1[i][a] + 2 * k2[i][a] + 2 * k3[i][a] + k4[i][a]);
            }
        }
        return new ParticleDynamics.Trajectory(times, x, v, masses);
    }

    private static double[][] nonlinearDerivative(double[][] state, double[] masses) {
        double[] sources = {.12, .03, .08, .05};
        double[][] result = new double[4][4];
        for (int i = 0; i < 4; i++) {
            result[i][0] = state[i][2]; result[i][1] = state[i][3];
            for (int j = 0; j < 4; j++) if (i != j) {
                double dx = state[j][0] - state[i][0], dy = state[j][1] - state[i][1];
                double factor = sources[j] / (masses[i] * (.01 + dx * dx + dy * dy));
                result[i][2] += factor * dx; result[i][3] += factor * dy;
            }
        }
        return result;
    }

    private static double[][] add(double[][] x, double[][] derivative, double step) {
        double[][] result = new double[x.length][x[0].length];
        for (int i = 0; i < x.length; i++) for (int a = 0; a < x[i].length; a++) result[i][a] = x[i][a] + step * derivative[i][a];
        return result;
    }

    private static double[][] transform(double[][] vectors, int[] permutation, double dx, double dy) {
        double[][] result = new double[vectors.length][2];
        for (int i = 0; i < vectors.length; i++) {
            result[i][0] = -vectors[permutation[i]][1] + dx;
            result[i][1] = vectors[permutation[i]][0] + dy;
        }
        return result;
    }

    static double error(double[][] predicted, double[][] actual) {
        double sum = 0;
        for (int i = 0; i < actual.length; i++) for (int a = 0; a < actual[i].length; a++)
            sum += Math.pow(predicted[i][a] - actual[i][a], 2);
        return sum / actual.length;
    }
}
