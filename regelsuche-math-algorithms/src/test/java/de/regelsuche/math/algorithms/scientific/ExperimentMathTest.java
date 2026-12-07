package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExperimentMathTest {
    @Test
    void poolsOnlyWithinSettingDegreesOfFreedom() {
        var noise = new PooledRepeatNoise();
        noise.add(new double[]{1}, 5);
        noise.add(new double[]{2}, 100);
        assertEquals(0, noise.sd());
        noise.add(new double[]{1}, 7);
        noise.add(new double[]{2}, 104);
        assertEquals(Math.sqrt(5), noise.sd(), 1e-12);
    }

    @Test
    void comparesGainPerCostPreservingTiesAndSkippingUninformativeOffers() {
        var x = new double[60][2];
        var y = new double[60];
        for (int i = 0; i < y.length; i++) {
            double v = i / 15. - 2;
            x[i] = new double[]{v, v};
            y[i] = 1.25 * v + .35;
        }
        var equations = ScientificEquationSearch.discover(x, y);
        var forecast = equations.designMeasurement(new double[][]{{1, -1}}, .01, .05, 16);
        assertTrue(forecast.isPresent());
        var best = OfferSelection.bestPerCost(List.of(0, 1, 2, 3), i -> i == 1 ? 2 : 1,
                i -> i == 0 ? Optional.empty() : forecast).orElseThrow();
        assertEquals(2, best.index());
        assertSame(forecast, best.forecast());
        assertTrue(OfferSelection.bestPerCost(List.of(0), i -> 1, i -> Optional.empty()).isEmpty());
    }
}
