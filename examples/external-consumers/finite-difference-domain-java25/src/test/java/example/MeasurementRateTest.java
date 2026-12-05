package example;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import org.junit.jupiter.api.Test;

/** A downstream caller needs only the discovery SDK to infer change per unit time. */
class MeasurementRateTest {
    @Test
    void recoversRateFromIndependentChangesAndTimeIntervals() {
        double[][] measurements = new double[64][2];
        double[] rates = new double[64];
        for (int i = 0; i < measurements.length; i++) {
            double change = 1 + i % 8;
            double interval = 1 + i / 8;
            measurements[i] = new double[] {change, interval};
            rates[i] = change / interval;
        }
        var law = RegelsucheDiscovery.discoverEquations(measurements, rates)
            .best().orElseThrow().model();
        assertEquals(9.0 / 11, law.predict(new double[] {9, 11}), 1e-10);
        assertEquals(11.0 / 9, law.predict(new double[] {11, 9}), 1e-10);
    }
}
