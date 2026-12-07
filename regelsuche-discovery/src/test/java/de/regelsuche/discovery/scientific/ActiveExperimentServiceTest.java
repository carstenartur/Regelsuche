package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ActiveExperimentServiceTest {
    @Test
    void paysOnlyForObservationsAndKeepsTheConfirmingModelFrozen() {
        var x = new double[60][1];
        var y = new double[60];
        for (int i = 0; i < y.length; i++) {
            x[i][0] = i / 10.;
            y[i] = 3 * x[i][0] + 2;
        }
        var offer = new ActiveEquationExperiments.Offer(new double[]{2.75}, 2, .01);
        var menu = List.of(offer, offer);
        var opts = new ActiveEquationExperiments.Options(EquationSearchOptions.standard(), .05, 16, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 17);
        var calls = new AtomicInteger();
        var zero = ActiveEquationExperiments.run(x, y, menu, 0, opts, paid -> fail("unexpected purchase"));
        assertEquals(0, zero.spent());
        var result = ActiveEquationExperiments.runUntilConfirmed(x, y, menu, 4, opts, paid -> {
            calls.incrementAndGet();
            assertSame(offer, paid);
            return 10.255;
        }, .01);
        assertEquals(1, calls.get());
        assertEquals(2, result.result().spent());
        assertEquals(10.25, result.confirmedPrediction().orElseThrow(), 1e-8);
        var fit = result.result().equations();
        assertEquals(60, fit.fitRows() + fit.interiorValidationRows() + fit.edgeValidationRows());
        assertThrows(IllegalArgumentException.class, () -> ActiveEquationExperiments.run(x, y, menu, 4, opts, paid -> {
            calls.incrementAndGet();
            return Double.NaN;
        }));
        assertEquals(2, calls.get());
    }
}
