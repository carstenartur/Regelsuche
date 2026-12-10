package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.ParticleDynamics;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class ParticleDynamicsDiscoveryTest {
    @Test void exposesAnExecutableImmutableParticleLawThroughTheUnifiedSdk() {
        var trajectories = new ArrayList<ParticleDynamics.Trajectory>();
        for (double radius : new double[] {2, 3}) {
            double[] times = new double[41];
            double[][][] x = new double[41][2][2], v = new double[41][2][2];
            for (int k = 0; k < times.length; k++) {
                times[k] = .05 * k;
                for (int i = 0; i < 2; i++) {
                    double sign = i == 0 ? -1 : 1;
                    x[k][i][0] = sign * radius * Math.cos(.3 * times[k]);
                    x[k][i][1] = sign * radius * Math.sin(.3 * times[k]);
                    v[k][i][0] = -sign * radius * .3 * Math.sin(.3 * times[k]);
                    v[k][i][1] = sign * radius * .3 * Math.cos(.3 * times[k]);
                }
            }
            trajectories.add(new ParticleDynamics.Trajectory(times, x, v, new double[] {1, 1}));
        }
        var options = new ParticleDynamics.Options(new double[] {1}, new double[] {0}, 2, 64, .05);
        var result = RegelsucheDiscovery.discoverParticleDynamics(trajectories, options).orElseThrow();
        var initial = new ParticleDynamics.State(new double[][] {{-4, 0}, {4, 0}},
                new double[][] {{0, -1.2}, {0, 1.2}}, new double[] {1, 1});
        var prediction = result.law().simulate(initial, 4, .005);
        assertTrue(Math.abs(prediction.positions()[1][0] - 4 * Math.cos(1.2)) < .001);
        assertTrue(Math.abs(prediction.positions()[1][1] - 4 * Math.sin(1.2)) < .001);
        assertTrue(result.validationError() < 1e-12);
    }
}
