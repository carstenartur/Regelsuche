package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class NoiseAwareParticleDynamicsTest {
    @Test void weakSelectionScoresTheContradictingMotionOfAFittedFixedParticle() {
        var fitting = List.of(acceleratingAnchor(1, 0), acceleratingAnchor(2, 0));
        var selection = List.of(acceleratingAnchor(1.5, 1));
        var structure = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 4, 128, 0, true, false, true);
        var options = NoiseAwareParticleDynamics.Options.defaults(structure, 0).withSparseSources(1, 2)
                .withSelection(NoiseAwareParticleDynamics.Selection.WEAK_BALANCE);
        var result = ParticleDynamics.fit(fitting, selection, options);
        var fixed = result.candidates().stream().filter(c -> c.law().fixed()[0] && !c.law().fixed()[1])
                .findFirst().orElseThrow();
        var sameAcceleration = result.candidates().stream()
                .filter(c -> !c.law().fixed()[0] && !c.law().fixed()[1] && c.law().sourceWeights()[1] == 0)
                .findFirst().orElseThrow();
        assertEquals(0.7488786369504499, sameAcceleration.selectionError(), 1e-10);
        assertTrue(fixed.selectionError() > sameAcceleration.selectionError());
        assertFalse(result.selected().orElseThrow().law().fixed()[0]);
        assertEquals(NoiseAwareParticleDynamics.Selection.WEAK_BALANCE, result.limits().selection());
    }

    @Test void weakSelectionPenalizesUniformDriftEvenWithZeroAnchorAcceleration() {
        var fitting = List.of(acceleratingAnchor(1, 0), acceleratingAnchor(2, 0));
        var structure = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 4, 128, 0, true, false, true);
        var options = NoiseAwareParticleDynamics.Options.defaults(structure, 0).withSparseSources(1, 2)
                .withSelection(NoiseAwareParticleDynamics.Selection.WEAK_BALANCE);
        var result = ParticleDynamics.fit(fitting, List.of(movingAnchor(1.5, .4, 0)), options);
        var fixed = result.candidates().stream().filter(c -> c.law().fixed()[0]).findFirst().orElseThrow();
        var mobile = result.candidates().stream()
                .filter(c -> !c.law().fixed()[0] && c.law().sourceWeights()[1] == 0).findFirst().orElseThrow();
        assertTrue(mobile.selectionError() < 1e-10);
        assertTrue(fixed.selectionError() > mobile.selectionError() + .01);
        assertFalse(result.selected().orElseThrow().law().fixed()[0]);
    }

    @Test void stationaryNoiseWithinTheDeclaredAllowanceAddsNoPositionConstraintPenalty() {
        var fitting = List.of(acceleratingAnchor(1, 0), acceleratingAnchor(2, 0));
        var selection = acceleratingAnchor(1.5, 0);
        double[][][] positions = selection.positions();
        for (int k = 0; k < positions.length; k++) positions[k][0][0] += k % 2 == 0 ? .01 : -.01;
        selection = new ParticleDynamics.Trajectory(selection.times(), positions, selection.velocities(), selection.masses());
        var structure = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 4, 128, 0, true, false, true);
        var options = NoiseAwareParticleDynamics.Options.defaults(structure, .01).withCovariance(false).withSparseSources(1, 2)
                .withSelection(NoiseAwareParticleDynamics.Selection.WEAK_BALANCE);
        var result = ParticleDynamics.fit(fitting, List.of(selection), options);
        var fixed = result.candidates().stream().filter(c -> c.law().fixed()[0]).findFirst().orElseThrow();
        var mobile = result.candidates().stream()
                .filter(c -> !c.law().fixed()[0] && c.law().sourceWeights()[1] == 0).findFirst().orElseThrow();
        assertEquals(mobile.selectionError(), fixed.selectionError(), 1e-12);
        assertTrue(Double.isFinite(fixed.selectionError()));
    }

    @Test void featureSensitivitiesIncludeEveryInteractingParticleAndMatchPerturbations() {
        double[][] x = {{-.7, .3}, {1.2, -.8}, {.4, 2}};
        double[] masses = {1, 2, 4};
        var spec = new ParticleDynamics.Spec(-1, .2, 1, true, true, true, false);
        var derivatives = ParticleDynamics.featureJacobian(x, masses, 1, 0, spec);
        for (int p = 0; p < x.length; p++) for (int a = 0; a < 2; a++) {
            double previous = x[p][a];
            x[p][a] = previous + 1e-6;
            var plus = ParticleDynamics.features(x, masses, 1, 0, spec);
            x[p][a] = previous - 1e-6;
            var minus = ParticleDynamics.features(x, masses, 1, 0, spec);
            x[p][a] = previous;
            for (int c = 0; c < plus.length; c++) assertEquals((plus[c] - minus[c]) / 2e-6,
                    derivatives[p * 2 + a][c], 1e-8);
        }
    }

    @Test void sparseSourcesAndCorrelatedRowsAreAvailableThroughTheExplicitParticleOverload() {
        var fitting = List.of(anchored(11, .0005), anchored(12, .0005));
        var selection = List.of(anchored(13, 0));
        var structure = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 16, 64, .02, true, false, true);
        var options = NoiseAwareParticleDynamics.Options.defaults(structure, .0005).withSparseSources(1, 4);
        var result = ParticleDynamics.fit(fitting, selection, options);
        var selected = result.selected().orElseThrow();
        assertTrue(result.candidates().stream().anyMatch(c -> c.activeSources().length == 1));
        assertTrue(result.candidates().stream().anyMatch(c -> c.regression().diagnostics().maximumCorrelation() > .1));
        assertEquals(.6, selected.law().sourceWeights()[0], .04);
        assertTrue(selected.selectionError() < .001);
        assertTrue(result.diagnostics().rolloutSteps() > 0);
    }

    @Test void selectionDataChangesOnlyScoresAndOrderingNotFittedCandidateParameters() {
        var fitting = List.of(anchored(21, 0), anchored(22, 0));
        var structure = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 16, 32, 0, true, false, true);
        var options = NoiseAwareParticleDynamics.Options.defaults(structure, 0).withSparseSources(1, 3);
        var first = ParticleDynamics.fit(fitting, List.of(anchored(23, 0)), options);
        var changed = anchored(23, 0);
        var x = changed.positions();
        for (int k = 1; k < x.length; k++) x[k][1][0] += .2 * k;
        var second = ParticleDynamics.fit(fitting, List.of(new ParticleDynamics.Trajectory(changed.times(), x,
                changed.velocities(), changed.masses())), options);
        assertEquals(first.candidates().size(), second.candidates().size());
        for (int i = 0; i < first.candidates().size(); i++) {
            assertArrayEquals(first.candidates().get(i).law().sourceWeights(), second.candidates().get(i).law().sourceWeights());
            assertArrayEquals(first.candidates().get(i).regression().estimate().orElseThrow().coefficients(),
                    second.candidates().get(i).regression().estimate().orElseThrow().coefficients());
        }
        assertTrue(second.selected().orElseThrow().selectionError() > first.selected().orElseThrow().selectionError());
    }

    @Test void heldOutRolloutRejectsAnUnstableWrongLawAndAccountsForAllSteps() {
        var truth = new ParticleDynamics.Law(1, 0, 0, new double[] {.6, 0, 0}, 0, new double[1], new boolean[] {true, false, false});
        var wrong = new ParticleDynamics.Law(1, 0, 0, new double[] {-.6, 0, 0}, 0, new double[1], new boolean[] {true, false, false});
        var selection = NoiseAwareParticleDynamics.selectRollouts(List.of(wrong, truth), List.of(anchored(31, 0)),
                new NoiseAwareParticleDynamics.RolloutOptions(.01, 100_000, false));
        assertEquals(1, selection.selectedIndex().orElseThrow());
        assertTrue(selection.errors()[0] > selection.errors()[1] * 100);
        var exhausted = NoiseAwareParticleDynamics.selectRollouts(List.of(wrong, truth), List.of(anchored(31, 0)),
                new NoiseAwareParticleDynamics.RolloutOptions(.001, 1, false));
        assertTrue(exhausted.resourceLimitReached());
        assertTrue(exhausted.selectedIndex().isEmpty());
    }

    @Test void aRowBudgetAndATruncatedSourceCatalogueAreReported() {
        var fitting = List.of(anchored(41, .001), anchored(42, .001));
        var selection = List.of(anchored(43, 0));
        var structure = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 16, 64, .02, true, false, true);
        var small = NoiseAwareParticleDynamics.Options.defaults(structure, .001).withSparseSources(2, 1);
        var limited = ParticleDynamics.fit(fitting, selection, small);
        assertTrue(limited.diagnostics().sparseSupportLimitReached());
        assertEquals(NoiseAwareParticleDynamics.Status.RESOURCE_LIMIT, limited.status());
        var options = new NoiseAwareParticleDynamics.Options(structure, .001, small.testFunctions(), small.windowStride(), true,
                0, 0, small.selection(), small.rollout(), new WeakErrorsInVariables.Options(2, 1, 1000, 1000, 1e-8, 1e-6),
                java.util.Optional.empty());
        var exhausted = ParticleDynamics.fit(fitting, selection, options);
        assertTrue(exhausted.selected().isEmpty());
        assertTrue(exhausted.diagnostics().rowLimitReached());
    }

    @Test void combinedPathRefinesCoefficientsAndBoundaryStatesUsingFittingTrajectoriesOnly() {
        var fitting = List.of(anchored(51, .0005), anchored(52, .0005));
        var structure = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 16, 64, .02, true, false, true);
        var options = NoiseAwareParticleDynamics.Options.defaults(structure, .0005).withSpectral(1).withSparseSources(1, 3)
                .withRefinement(new NoiseAwareParticleDynamics.Refinement(24, MultipleShooting.Options.defaults(), 10, 10));
        var result = ParticleDynamics.fit(fitting, List.of(anchored(53, 0)), options);
        var selected = result.selected().orElseThrow();
        assertTrue(result.diagnostics().refinementSteps() > 0);
        var refinement = selected.refinement().orElseThrow();
        assertEquals(MultipleShooting.Status.CONVERGED, refinement.status());
        assertTrue(refinement.estimate().orElseThrow().maximumContinuityError() <= refinement.limits().continuityTolerance());
        assertEquals(.6, selected.law().sourceWeights()[0], .005);
    }

    @Test void aCompletelyStationaryStateDoesNotMisreportAnEmptyMobileHypothesisAsAResourceLimit() {
        double[] times = {0, 1, 2, 3, 4};
        double[][][] positions = {{{-1}, {1}}, {{-1}, {1}}, {{-1}, {1}}, {{-1}, {1}}, {{-1}, {1}}};
        var trajectory = new ParticleDynamics.Trajectory(times, positions, new double[5][2][1], new double[] {1, 2});
        var structure = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 4, 32, 0, true, false, true);
        var result = ParticleDynamics.fit(List.of(trajectory), List.of(trajectory),
                NoiseAwareParticleDynamics.Options.defaults(structure, 0));
        assertEquals(NoiseAwareParticleDynamics.Status.COMPLETE, result.status());
        assertEquals(0, result.selected().orElseThrow().selectionError());
    }

    static ParticleDynamics.Trajectory anchored(long seed, double noise) {
        return anchored(seed, noise, 49);
    }

    private static ParticleDynamics.Trajectory acceleratingAnchor(double amplitude, double acceleration) {
        return movingAnchor(amplitude, 0, acceleration);
    }

    private static ParticleDynamics.Trajectory movingAnchor(double amplitude, double velocity, double acceleration) {
        double[] times = new double[17];
        double[][][] positions = new double[17][2][1], velocities = new double[17][2][1];
        double coefficient = .6, omega = Math.sqrt(coefficient);
        for (int k = 0; k < times.length; k++) {
            double time = .1 * k;
            times[k] = time;
            positions[k][0][0] = velocity * time + .5 * acceleration * time * time;
            positions[k][1][0] = positions[k][0][0] - acceleration / coefficient
                    + (amplitude + acceleration / coefficient) * Math.cos(omega * time);
            velocities[k][0][0] = velocity + acceleration * time;
            velocities[k][1][0] = velocities[k][0][0]
                    - (amplitude + acceleration / coefficient) * omega * Math.sin(omega * time);
        }
        return new ParticleDynamics.Trajectory(times, positions, velocities, new double[] {1, 1});
    }

    static ParticleDynamics.Trajectory anchored(long seed, double noise, int samples) {
        var random = new Random(seed);
        double[] times = new double[samples];
        double[][][] x = new double[samples][3][1], v = new double[samples][3][1];
        double[] start = {0, 1 + random.nextDouble(), -1 - random.nextDouble()};
        double[] velocity = {0, .2 * random.nextGaussian(), .2 * random.nextGaussian()};
        double omega = Math.sqrt(.6);
        for (int k = 0; k < samples; k++) {
            times[k] = .05 * k;
            for (int p = 1; p < 3; p++) {
                x[k][p][0] = start[p] * Math.cos(omega * times[k]) + velocity[p] * Math.sin(omega * times[k]) / omega
                        + noise * random.nextGaussian();
                v[k][p][0] = -start[p] * omega * Math.sin(omega * times[k]) + velocity[p] * Math.cos(omega * times[k]);
            }
        }
        return new ParticleDynamics.Trajectory(times, x, v, new double[] {1, 1, 1});
    }
}
