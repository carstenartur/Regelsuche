package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class JointFrequencySearchTest {
    private static final double[] AMPLITUDES = {1, .65, .4};
    private static final double[] PHASES = {.25, -1.1, 2};

    @Test
    void selectsThreeComponentsIncludingTwoWithinOneFourierBin() {
        double[] times = IntStream.range(0, 256).mapToDouble(i -> i / 32.).toArray();
        for (double[] cycles : List.of(new double[] {7, 16, 27}, new double[] {7.41, 16.37, 27.31},
                new double[] {7.15, 7.90, 27.30})) {
            checkDiscovery(times, cycles, 0, 1);
        }
    }

    @Test
    void estimatesPhasesOnIrregularTimesAndTranslatesTheirOriginAndUnits() {
        var random = new Random(923741);
        double[] times = random.doubles(320, 0, 8).toArray();
        checkDiscovery(times, new double[] {5.64, 13.21, 27.31}, 6000, 1000);
    }

    @Test
    void detectsGapsWithoutCompactingOrReorderingTheMeasurementTimes() {
        assertEquals(8, JointSpectrum.latticeIntervals(new double[] {1, -.25, 0, -1, .5, -.75, .5}));
        assertEquals(0, JointSpectrum.latticeIntervals(new double[] {1, .33212, -1, -.123}));
    }

    @Test
    void changingValidationTargetsCannotChangeTheGeneratedJointFormulas() {
        double[] cycles = {7.15, 7.9, 27.3};
        double[][] x = IntStream.range(0, 256).mapToObj(i -> new double[] {i / 32.}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(row -> signal(row[0], cycles)).toArray();
        var first = expressions(x, y);
        assertTrue(!first.isEmpty());
        int[][] folds = ValidationDesign.split(x);
        for (int index : folds[1]) y[index] = 107 + index;
        for (int index : folds[2]) y[index] = -175 - index;
        assertEquals(first, expressions(x, y));
    }

    private static List<String> expressions(double[][] x, double[] y) {
        var options = EquationSearchOptions.standard().withJointFrequencies();
        return ScientificEquationSearch.discoverWithOptions(x, y, options).ranked().stream()
                .map(RankedEquation::model).filter(model -> model.family().equals("joint_spectral"))
                .map(EquationModel::expression).sorted().toList();
    }

    @Test
    void constantResponseAndInsufficientDistinctTimesProduceNoWave() {
        double[][] x = IntStream.range(0, 128).mapToObj(i -> new double[] {i}).toArray(double[][]::new);
        assertTrue(JointFrequencySearch.fit(x, new double[x.length]).isEmpty());
        double[] y = Arrays.stream(x).mapToDouble(r -> 1 + r[0] * r[0]).toArray();
        assertTrue(JointFrequencySearch.fit(x, y).isEmpty());
        for (int i = 0; i < x.length; i++) x[i][0] = i % 6;
        assertTrue(JointFrequencySearch.fit(x, y).isEmpty());
    }

    @Test
    void acceptsOlderFrequencyOnlyResultsAndChecksQuadratureMetadata() {
        SignalComponent component = new SignalComponent.Periodic(0, 1, 2, List.of(3.));
        if (component instanceof SignalComponent.Periodic(int axis, double lo, double hi, var frequencies)) {
            assertEquals(new SignalComponent.Periodic(axis, lo, hi, frequencies), component);
        } else {
            throw new AssertionError("expected a periodic component");
        }
        assertTrue(new EquationModel("old", "x0", 1, 0, row -> row[0], component).tones().isEmpty());
        var tone = new SignalComponent.Tone(5, 1, 0, 2);
        assertEquals(1, tone.valueAt(2));
        assertThrows(IllegalArgumentException.class,
                () -> new EquationModel("wrong", "x0", 1, 0, row -> row[0],
                        (SignalComponent.Periodic) component, List.of(tone)));
    }

    private static void checkDiscovery(double[] times, double[] cycles, double offset, double scale) {
        double[][] x = Arrays.stream(times).mapToObj(t -> new double[] {offset + t * scale}).toArray(double[][]::new);
        double[] y = Arrays.stream(times).map(t -> signal(t, cycles)).toArray();
        var model = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.broadSearch())
                .best().orElseThrow().model();
        var spectral = assertInstanceOf(SignalComponent.Periodic.class, model.signalComponent().orElseThrow());
        assertEquals(3, model.tones().size());
        assertEquals(spectral.angularFrequencies(), model.tones().stream().map(SignalComponent.Tone::angularFrequency).toList());
        for (int j = 0; j < cycles.length; j++) {
            var tone = model.tones().get(j);
            double omega = 2 * Math.PI * cycles[j] / 8;
            assertEquals(omega / scale, tone.angularFrequency(), 1e-8 / scale);
            assertEquals(AMPLITUDES[j], tone.amplitude(), 1e-8);
            double referenceTime = (tone.reference() - offset) / scale;
            assertEquals(0, Math.IEEEremainder(tone.phase() - PHASES[j] - omega * referenceTime, 2 * Math.PI), 1e-8);
        }
        for (int i = 0; i < 128; i++) {
            double outside = 8 + (i + .37) / 32;
            double coordinate = offset + scale * outside;
            assertEquals(signal(outside, cycles), model.predict(new double[] {coordinate}), 1e-8);
            double reconstructed = model.tones().stream().mapToDouble(t -> t.valueAt(coordinate)).sum();
            assertEquals(signal(outside, cycles), .2 + reconstructed, 1e-8);
        }
    }

    private static double signal(double t, double[] cycles) {
        double y = .2;
        for (int j = 0; j < cycles.length; j++) y += AMPLITUDES[j] * Math.cos(2 * Math.PI * t * cycles[j] / 8 + PHASES[j]);
        return y;
    }
}
