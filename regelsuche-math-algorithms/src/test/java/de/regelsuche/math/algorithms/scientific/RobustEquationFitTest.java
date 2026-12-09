package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RobustEquationFitTest {
    private static final ScientificFormula X = ScientificFormula.input(0);

    @Test
    void estimatesResidualNoiseAndDownweightsSpikesInOriginalRowOrder() {
        var random = new Random(2178);
        var x = new double[1024][1];
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            double t = x[i][0] = 1 - i / 512.0;
            y[i] = 4 - 2 * t + .08 * random.nextGaussian() + (i % 79 == 3 ? 16 : 0);
        }
        var original = y.clone();
        var terms = List.of(X);
        var fit = RobustEquationFit.fit(x, y, 0, terms).orElseThrow();
        var ordinary = RobustEquationFit.leastSquares(x, y, terms).orElseThrow();
        assertArrayEquals(original, y);
        assertEquals(RobustEquationFit.Source.FFT, fit.source());
        assertEquals(.08, fit.sigma(), .016);
        assertTrue(fit.iterations() > 0);
        var weights = fit.weights();
        assertEquals(y.length, weights.length);
        assertTrue(Arrays.stream(weights).allMatch(w -> w > 0 && w <= 1));
        assertTrue(Arrays.stream(weights).filter(w -> w == 1).count() > y.length / 2);
        for (int i = 3; i < y.length; i += 79) assertTrue(weights[i] < .02);
        for (double t : new double[]{-1.2, 0, 1.2}) {
            double[] probe = {t};
            double expected = 4 - 2 * t;
            double error = Math.abs(fit.model().predict(probe) - expected);
            assertTrue(error < .1 * Math.abs(ordinary.predict(probe) - expected));
        }
    }

    @Test
    void exactNonlinearBasisKeepsUnitWeightsAndProtectsThemFromMutation() {
        var x = new double[64][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double t = x[i][0] = i / 16.0;
            y[i] = .25 + 3 * t * t;
        }
        var fit = RobustEquationFit.fit(x, y, 0, List.of(X.multiply(X))).orElseThrow();
        assertEquals(RobustEquationFit.Source.EXACT, fit.source());
        assertEquals(0, fit.iterations());
        assertEquals(0, fit.sigma());
        assertEquals(12.25, fit.model().predict(new double[]{-2}), 1e-12);
        var weights = fit.weights();
        assertTrue(Arrays.stream(weights).allMatch(w -> w == 1));
        var copy = new RobustEquationFit.Result(fit.model(), fit.sigma(), fit.source(), fit.iterations(), weights);
        weights[0] = 0;
        assertEquals(1, fit.weights()[0]);
        assertEquals(1, copy.weights()[0]);
    }

    @Test
    void irregularSamplingFallsBackToTheSameFitAsDisablingTheSpectrum() {
        var random = new Random(7716);
        var x = new double[512][1];
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            double t = x[i][0] = (i + random.nextDouble() * .25) / 128;
            y[i] = .5 * t + .2 * random.nextGaussian();
        }
        var auto = RobustEquationFit.fit(x, y, 0, List.of(X)).orElseThrow();
        var disabled = RobustEquationFit.fit(x, y, -1, List.of(X)).orElseThrow();
        assertEquals(RobustEquationFit.Source.MAD, auto.source());
        assertEquals(RobustEquationFit.Source.MAD, disabled.source());
        assertEquals(.2, auto.sigma(), .04);
        assertEquals(disabled.sigma(), auto.sigma());
        assertArrayEquals(disabled.weights(), auto.weights());
        assertEquals(disabled.model().expression(), auto.model().expression());
    }

    @Test
    void rejectsUnderdeterminedAndUndefinedBasesWithoutDroppingRows() {
        var x = new double[24][1];
        for (int i = 0; i < x.length; i++) x[i][0] = i - 1;
        var y = new double[x.length];
        for (var terms : List.of(List.of(X, X), List.of(X.sqrt()), List.of(ScientificFormula.literal(1)))) {
            assertTrue(RobustEquationFit.fit(x, y, 0, terms).isEmpty());
            assertTrue(RobustEquationFit.leastSquares(x, y, terms).isEmpty());
        }
        assertTrue(RobustEquationFit.fit(Arrays.copyOf(x, 7), new double[7], 0, List.of(X)).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> RobustEquationFit.fit(x, y, 1, List.of(X)));
        assertThrows(IllegalArgumentException.class,
                () -> RobustEquationFit.fit(x, y, 0, List.of(ScientificFormula.input(1))));
        y[4] = Double.NaN;
        assertTrue(RobustEquationFit.fit(x, y, 0, List.of(X)).isEmpty());
    }
}
