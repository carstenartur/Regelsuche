package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class ResidualSpectrumSearchTest {
    private static double trend(double t) {
        return 20 + 1.2 * t - 0.5 * t * t;
    }

    private static double signal(double t) {
        return trend(t) + 1.375 * Math.sin(3.73 * t + 0.42);
    }

    private static double twoFrequencies(double t) {
        return signal(t) + 0.61 * Math.sin(7.87 * t - 0.23);
    }

    private static double[][] observationTimes() {
        var random = new Random(82071);
        return random.doubles(192, -4, 6).mapToObj(t -> new double[] {t}).toArray(double[][]::new);
    }

    private static double[] observed(double[][] x, DoubleUnaryOperator law) {
        return Arrays.stream(x).mapToDouble(row -> law.applyAsDouble(row[0])).toArray();
    }

    private static double maxExternalError(EquationModel model, DoubleUnaryOperator law) {
        double worst = 0;
        for (int i = 0; i < 256; i++) {
            double t = (14.0 * i + 0.17) / 256 - 6;
            worst = Math.max(worst, Math.abs(model.predict(new double[] {t}) - law.applyAsDouble(t)));
        }
        return worst;
    }

    @Test
    void findsAFrequencyOutsideGridBinsAndASecondIndependentLineAfterDetrending() {
        double[][] x = observationTimes();
        var first = ResidualSpectrumSearch.fit(x, observed(x, ResidualSpectrumSearchTest::signal));
        assertEquals(1, first.size());
        assertEquals("spectral_trend", first.getFirst().family());
        assertTrue(maxExternalError(first.getFirst(), ResidualSpectrumSearchTest::signal) < 1e-10);

        var both = ResidualSpectrumSearch.fit(x, observed(x, ResidualSpectrumSearchTest::twoFrequencies));
        assertEquals(2, both.size());
        assertEquals("spectral_two_frequency", both.getLast().family());
        assertTrue(maxExternalError(both.getFirst(), ResidualSpectrumSearchTest::twoFrequencies) > 0.5);
        assertTrue(maxExternalError(both.getLast(), ResidualSpectrumSearchTest::twoFrequencies) < 1e-10);
        var fitted = (SignalComponent.Periodic) both.getLast().signalComponent().orElseThrow();
        var omega = fitted.angularFrequencies().stream().sorted().toList();
        assertEquals(3.73, omega.getFirst(), 1e-10);
        assertEquals(7.87, omega.getLast(), 1e-10);
        assertEquals(Arrays.stream(x).mapToDouble(row -> row[0]).min().orElseThrow(), fitted.minimum());
        assertEquals(Arrays.stream(x).mapToDouble(row -> row[0]).max().orElseThrow(), fitted.maximum());
    }

    @Test
    void theIndependentValidationChoosesBothFrequenciesOnNewMeasurements() {
        double[][] x = observationTimes();
        double[] y = observed(x, ResidualSpectrumSearchTest::twoFrequencies);
        var baseline = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3).withOuterFunctions();
        var previous = ScientificEquationSearch.discoverWithOptions(x, y, baseline);
        var extended = ScientificEquationSearch.discoverWithOptions(x, y, baseline.withSignalDiagnostics());
        for (var winner : List.of(previous.best(), previous.relativeErrorSelection())) {
            assertTrue(maxExternalError(winner.orElseThrow().model(), ResidualSpectrumSearchTest::twoFrequencies) > 0.5);
        }
        for (var winner : List.of(extended.best(), extended.relativeErrorSelection())) {
            assertTrue(maxExternalError(winner.orElseThrow().model(), ResidualSpectrumSearchTest::twoFrequencies) < 1e-10);
        }
    }

    @Test
    void pureTrendNoiseAndAnUnresolvedFractionOfACycleDoNotSuggestHarmonics() {
        double[][] x = observationTimes();
        assertTrue(ResidualSpectrumSearch.fit(x, observed(x, ResidualSpectrumSearchTest::trend)).isEmpty());
        assertTrue(ResidualSpectrumSearch.fit(x, observed(x, t -> Math.sin(0.013 * t))).isEmpty());
        var random = new Random(390783);
        assertTrue(ResidualSpectrumSearch.fit(x, observed(x, t -> random.nextGaussian())).isEmpty());
    }

    @Test
    void repetitiveObservationTimesDoNotProvideEnoughDistinctPhases() {
        double[][] x = observationTimes();
        for (int i = 0; i < x.length; i++) x[i][0] = i % 4;
        assertTrue(ResidualSpectrumSearch.fit(x, observed(x, ResidualSpectrumSearchTest::twoFrequencies)).isEmpty());
    }
}
