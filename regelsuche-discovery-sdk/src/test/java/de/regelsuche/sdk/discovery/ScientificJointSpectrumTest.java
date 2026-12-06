package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.SignalComponent;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ScientificJointSpectrumTest {
    @Test
    void exposesIndividualModesThroughTheSdkWithWholeSeriesHeldOut() {
        var random = new Random(357816);
        double[][] x = new double[420][1];
        double[] y = new double[x.length];
        long[] series = new long[x.length];
        for (int i = 0; i < x.length; i++) {
            series[i] = i % 7;
            x[i][0] = 8 * random.nextDouble();
            y[i] = response(x[i][0]);
        }
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, series,
                EquationSearchOptions.standard().withJointFrequencies());
        var model = result.best().orElseThrow().model();
        var component = assertInstanceOf(SignalComponent.Periodic.class, model.signalComponent().orElseThrow());
        assertEquals(3, model.tones().size());
        assertEquals(component.angularFrequencies(), model.tones().stream().map(SignalComponent.Tone::angularFrequency).toList());
        for (int i = 0; i < 100; i++) {
            double t = 8 + i / 25.;
            assertEquals(response(t), model.predict(new double[] {t}), 1e-8);
        }
    }

    private static double response(double t) {
        return .2 + Math.cos(5.1 * t + .32) + .55 * Math.cos(8.7 * t - 1.1) + .38 * Math.cos(17.8 * t + 2.1);
    }
}
