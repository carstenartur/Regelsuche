package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.StableSecondOrderDynamics;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class StableInputDynamicsDiscoveryTest {
    @Test
    void publicFitAndPastInitializationPredictAnIndependentInputTrajectory() {
        var u = ScientificFormula.input(0);
        var limits = StableSecondOrderDynamics.Limits.defaults();
        var truth = new StableSecondOrderDynamics.Model(
                new StableSecondOrderDynamics.Denominator(-1.4, .72),
                u.multiply(ScientificFormula.literal(.2)).add(u.multiply(u).multiply(u).multiply(ScientificFormula.literal(.1))));
        double[] trainingInput = input(192, 99821);
        double[] trainingOutput = truth.simulate(trainingInput, StableSecondOrderDynamics.State.zero(), limits)
                .rollout().orElseThrow().outputs();
        var config = StableSecondOrderDynamics.Configuration.defaults(
                List.of(ScientificFormula.literal(1), u, u.multiply(u).multiply(u)));
        var fit = RegelsucheDiscovery.fitStableInputDynamics(trainingInput, trainingOutput, config);
        var model = fit.estimate().orElseThrow().model();
        double[] newInput = input(144, 99822);
        double[] expected = truth.simulate(newInput, new StableSecondOrderDynamics.State(.3, -.2), limits)
                .rollout().orElseThrow().outputs();
        var history = model.initialize(Arrays.copyOf(newInput, 32), Arrays.copyOf(expected, 32), limits);
        var prediction = model.simulate(Arrays.copyOfRange(newInput, 32, newInput.length),
                history.state().orElseThrow(), limits);
        assertArrayEquals(Arrays.copyOfRange(expected, 32, expected.length),
                prediction.rollout().orElseThrow().outputs(), 1e-10);
        assertSame(config, fit.configuration());
        assertTrue(fit.work().reserved() <= limits.maximumWork());
        assertTrue(model.denominator().poleRadius() <= config.maximumPoleRadius());
    }

    private static double[] input(int count, long seed) {
        var random = new Random(seed);
        double[] result = new double[count];
        for (int i = 0; i < count; i++) result[i] = 2 * random.nextDouble() - 1;
        return result;
    }
}
