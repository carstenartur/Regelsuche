package example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.ConditionedWaveform;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import de.regelsuche.sdk.optimization.MeasurementPlanning;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class AudioSdkConsumerTest {

  @Test
  void publicDiscoverySdkFitsFrequencyAmplitudePhaseAndOffset() {
    double[] times = new double[1024];
    double[] values = new double[times.length];
    for (int index = 0; index < times.length; index++) {
      times[index] = index / 16000.0;
      values[index] = 0.1 + 0.7 * Math.cos(2 * Math.PI * 440.0 * times[index] + 0.27);
    }
    ConditionedWaveform model =
        RegelsucheDiscovery.fitWaveform(
                times, values, true, 2 * Math.PI * 430, 2 * Math.PI * 450, 16)
            .orElseThrow();
    assertEquals(440, model.tone().angularFrequency() / (2 * Math.PI), 1.0e-5);
    assertEquals(0.7, model.tone().amplitude(), 1.0e-6);
    assertEquals(0.1, model.offset(), 1.0e-6);
    assertEquals(values[321], model.predict(times[321]), 1.0e-6);
  }

  @Test
  void constantInputDoesNotInventAResolvedFrequency() {
    double[] times = new double[64];
    double[] values = new double[times.length];
    Arrays.fill(values, 0.2);
    for (int index = 0; index < times.length; index++) {
      times[index] = index / 16000.0;
    }
    assertTrue(
        RegelsucheDiscovery.fitWaveform(
                times, values, true, 2 * Math.PI * 430, 2 * Math.PI * 450, 16)
            .isEmpty());
  }

  @Test
  void optimizationAndDiscoveryUseTheSamePublishedRuntimeVersion() {
    MeasurementPlanning.ColumnPlan plan =
        MeasurementPlanning.selectColumns(new int[][] {{0, 0}, {1, 4}, {2, 8}}, 1, 1000);
    assertEquals(List.of(1), plan.selected());
    assertEquals(4, plan.score().gap());
    for (Class<?> type :
        List.of(RegelsucheDiscovery.class, MeasurementPlanning.class, ConditionedWaveform.class)) {
      String location = type.getProtectionDomain().getCodeSource().getLocation().toString();
      assertTrue(location.endsWith("-0.5.5-preview.3.jar"), location);
    }
  }
}
