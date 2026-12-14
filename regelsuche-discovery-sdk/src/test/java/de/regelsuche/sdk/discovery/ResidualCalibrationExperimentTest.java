package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.discovery.scientific.ActiveEquationExperiments;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.math.algorithms.scientific.ResidualCalibration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ResidualCalibrationExperimentTest {
    @Test
    void sdkKeepsCalibrationTargetsOutOfEveryFitAndPaidObservation() {
        var x = new double[40][2];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) { x[i] = new double[]{i / 10., i / 10.}; y[i] = x[i][0] + 2; }
        var menu = List.of(new ActiveEquationExperiments.Offer(new double[]{1, -1}, 1, .01),
                new ActiveEquationExperiments.Offer(new double[]{2, -2}, 1, .01),
                new ActiveEquationExperiments.Offer(new double[]{3, -3}, 1, .01));
        var base = new ActiveEquationExperiments.Options(EquationSearchConfiguration.standard(), .05, 8, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 317);
        assertTrue(base.residualCalibration().isEmpty());
        var original = new ResidualCalibration(new double[][]{{50, 50}, {51, 51}}, new double[]{52, 53});
        var changed = new ResidualCalibration(original.inputs(), new double[]{1052, -947});
        var calls = new AtomicInteger();
        var outcomes = new java.util.ArrayList<ActiveEquationExperiments.Result>();
        for (var calibration : List.of(original, changed)) {
            outcomes.add(RegelsucheDiscovery.runEquationExperiment(x, y, menu, 2,
                    base.withResidualCalibration(calibration), offer -> {
                        assertTrue(menu.contains(offer));
                        assertTrue(offer.inputs()[0] < 50, "calibration rows cannot be purchased");
                        calls.incrementAndGet();
                        return offer.inputs()[0] + 2;
                    }));
        }
        assertEquals(4, calls.get());
        var a = outcomes.getFirst();
        var b = outcomes.getLast();
        assertEquals(2, a.spent());
        assertEquals(3, a.searchHistory().size());
        assertEquals(a.rounds().stream().map(ActiveEquationExperiments.Round::menuIndex).toList(),
                b.rounds().stream().map(ActiveEquationExperiments.Round::menuIndex).toList());
        for (var result : outcomes) {
            assertEquals(42, result.equations().fitRows() + result.equations().interiorValidationRows()
                    + result.equations().edgeValidationRows());
        }
        assertEquals(a.equations().ranked().size(), b.equations().ranked().size());
        for (int i = 0; i < a.equations().ranked().size(); i++) {
            var first = a.equations().ranked().get(i);
            var second = b.equations().ranked().get(i);
            assertEquals(first.model().expression(), second.model().expression());
            assertEquals(first.interiorNmse(), second.interiorNmse());
            assertEquals(first.edgeNmse(), second.edgeNmse());
            for (double[] point : List.of(new double[]{.5, 2.5}, new double[]{-3, 4})) {
                assertEquals(Double.doubleToLongBits(first.model().predict(point)),
                        Double.doubleToLongBits(second.model().predict(point)));
            }
        }
        assertTrue(a.rounds().getFirst().forecast().isPresent());
        assertTrue(b.rounds().getFirst().forecast().isEmpty(), "changed held-out targets may change forecast bounds only");
        var firstForecast = a.rounds().getFirst().forecast().orElseThrow();
        assertFalse(firstForecast.predictions().isEmpty());
        assertEquals(0, firstForecast.compatibleWith(a.rounds().getFirst().observed()).stream()
                .filter(e -> !firstForecast.predictions().stream().anyMatch(p -> p.equation() == e)).count());
    }

    @Test
    void confirmationToleranceRemainsSeparateFromLargeResidualRadii() {
        var x = new double[24][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) { x[i][0] = i / 10.; y[i] = 3 * x[i][0] + 2; }
        var offer = new ActiveEquationExperiments.Offer(new double[]{2.75}, 1, .01);
        var options = new ActiveEquationExperiments.Options(EquationSearchConfiguration.standard(), .05, 8, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 17).withResidualCalibration(
                new ResidualCalibration(new double[][]{{50}}, new double[]{1000}));
        var calls = new AtomicInteger();
        var result = RegelsucheDiscovery.runEquationExperimentUntilConfirmed(x, y, List.of(offer), 1,
                options, paid -> { calls.incrementAndGet(); return 20; }, .01);
        assertEquals(1, calls.get());
        assertEquals(1, result.result().spent());
        assertTrue(result.confirmedPrediction().isEmpty());
        assertEquals(2, result.result().searchHistory().size());
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.runEquationExperiment(
                x, y, List.of(offer), 1, options.withResidualCalibration(
                        new ResidualCalibration(new double[][]{{1, 2}}, new double[]{0})),
                paid -> { throw new AssertionError("dimension error must precede observation"); }));
    }
}
