package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SensorLagDiscoveryTest {
    @Test
    void independentCalibrationChangesOnlyTheEventMatchAndNeverTransfersAmplitude() {
        for (double delay : new double[] {.15, -.15}) {
            var t = new double[601];
            var left = new double[t.length];
            var right = new double[t.length];
            for (int i = 0; i < t.length; i++) {
                t[i] = i / 200.;
                left[i] = chirp(t[i]);
                right[i] = -chirp(t[i] - delay);
            }
            var alignment = RegelsucheDiscovery.estimateSensorLag(t, left, t, right, .25).orElseThrow();
            assertEquals(delay, alignment.lag(), .001);

            var terms = List.of(ScientificFormula.input(0));
            var x = new double[256][1];
            var y = new double[x.length];
            var v = new double[x.length];
            var noise = new Random(898);
            for (int i = 0; i < x.length; i++) {
                double time = x[i][0] = 2. * i / (x.length - 1) - 1;
                y[i] = 1 + .2 * time + pulse(time) + .003 * noise.nextGaussian();
                v[i] = 4 - .54 * time - 3.2 * pulse(time - delay) + .003 * noise.nextGaussian();
            }
            var reference = RegelsucheDiscovery.fitTransientEquation(x, v, 0, terms).orElseThrow();
            var synchronous = RegelsucheDiscovery.fitConfirmedTransientEquation(x, y, 0, terms, reference).orElseThrow();
            assertTrue(synchronous.events().isEmpty());
            var aligned = RegelsucheDiscovery.fitConfirmedTransientEquation(x, y, 0, terms, reference, alignment).orElseThrow();
            assertEquals(1, aligned.events().size());
            assertEquals(-.35, aligned.events().getFirst().center(), .005);
            assertEquals(1.93, aligned.fit().model().predict(new double[] {-.35}), .035);
            assertEquals(-.35 + delay, reference.events().getFirst().center(), .005);
        }
    }

    private static double chirp(double t) {
        return Math.sin(17 * t + 13 * t * t) + .5 * Math.cos(31 * t);
    }

    private static double pulse(double t) {
        double z = (t + .35) / .035;
        return Math.exp(-.5 * z * z);
    }
}
