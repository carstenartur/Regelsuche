package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import de.regelsuche.math.algorithms.scientific.NoiseAwareParticleDynamics;
import de.regelsuche.math.algorithms.scientific.ParticleDynamics;
import de.regelsuche.math.algorithms.scientific.WeakErrorsInVariables;
import java.util.List;
import org.junit.jupiter.api.Test;

class DynamicsDiscoveryTest {
    @Test void exposesCovarianceParticlesAndIndependentRolloutSelection() {
        var structure = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 8, 16, 0, false, false, true);
        var options = NoiseAwareParticleDynamics.Options.defaults(structure, .001);
        var fit = RegelsucheDiscovery.fitNoiseAwareParticles(List.of(trajectory(1), trajectory(2)), List.of(trajectory(3)), options);
        var selected = fit.selected().orElseThrow();
        assertEquals(.08, selected.law().sourceWeights()[0], .001);
        assertTrue(selected.regression().diagnostics().maximumCorrelation() > 0);
        assertEquals(0, RegelsucheDiscovery.selectParticleRollouts(List.of(selected.law()), List.of(trajectory(4)),
                NoiseAwareParticleDynamics.RolloutOptions.defaults()).selectedIndex().orElseThrow());
        var equation = new WeakErrorsInVariables.Row(new double[] {2}, 6,
                List.of(new WeakErrorsInVariables.Sensitivity(0, 1, new double[] {1})));
        var result = RegelsucheDiscovery.fitWeakEquations(new WeakErrorsInVariables.Problem(List.of(equation), new double[] {.01}),
                WeakErrorsInVariables.Options.defaults());
        assertEquals(3, result.estimate().orElseThrow().coefficients()[0], 1e-12);
    }

    @Test void exposesGeneralStateSpaceFittingWithoutParticleOrBenchmarkAssumptions() {
        var model = new MultipleShooting.Model() {
            @Override public int stateDimension() { return 1; }
            @Override public int parameterDimension() { return 1; }
            @Override public int outputDimension() { return 1; }
            @Override public double[] derivative(double time, double[] state, double[] parameters) { return parameters.clone(); }
            @Override public double[] output(double time, double[] state, double[] parameters) { return state.clone(); }
        };
        var segment = new MultipleShooting.Segment(new double[] {0, 1, 2}, new double[][] {{2}, {5}, {8}}, new double[] {1});
        var problem = new MultipleShooting.Problem(model, List.of(new MultipleShooting.Series(List.of(segment))), new double[] {.5},
                MultipleShooting.Bounds.uniform(1, -10, 10), MultipleShooting.Bounds.uniform(1, -10, 10));
        var result = RegelsucheDiscovery.fitStateSpace(problem, MultipleShooting.Options.defaults());
        assertEquals(MultipleShooting.Status.CONVERGED, result.status());
        assertEquals(3, result.estimate().orElseThrow().parameters()[0], 1e-5);
    }

    private static ParticleDynamics.Trajectory trajectory(double radius) {
        double[] times = new double[25];
        double[][][] positions = new double[25][2][1], velocities = new double[25][2][1];
        for (int k = 0; k < times.length; k++) {
            times[k] = .05 * k;
            positions[k][0][0] = -radius * Math.cos(.4 * times[k]);
            positions[k][1][0] = radius * Math.cos(.4 * times[k]);
            velocities[k][0][0] = radius * .4 * Math.sin(.4 * times[k]);
            velocities[k][1][0] = -radius * .4 * Math.sin(.4 * times[k]);
        }
        return new ParticleDynamics.Trajectory(times, positions, velocities, new double[] {1, 1});
    }
}
