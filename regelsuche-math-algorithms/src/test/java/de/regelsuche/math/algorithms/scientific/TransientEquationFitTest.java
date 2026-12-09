package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.TransientEquationFit.Shape;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TransientEquationFitTest {
    private static final List<ScientificFormula> LINEAR = List.of(ScientificFormula.input(0));

    private static double gaussian(double t, double center, double width) {
        double z = (t - center) / width;
        return Math.exp(-.5 * z * z);
    }

    @Test void nearZeroNoiseDoesNotHideAnEventBehindTheRobustLossCap() {
        var x = new double[240][1];
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            double t = x[i][0] = (i - 130.0) / 130;
            y[i] = .1 - .24 * t + gaussian(t, .083, .035);
        }
        var result = TransientEquationFit.fit(x, y, 0, LINEAR).orElseThrow();
        assertEquals(1, result.events().size());
        var event = result.events().getFirst();
        assertEquals(Shape.GAUSSIAN, event.shape());
        assertEquals(.083, event.center(), 1e-8);
        assertEquals(.035, event.width(), 1e-8);
        assertEquals(1, event.basis(0).applyAsDouble(new double[] {event.center()}), 1e-15);
        assertEquals(5, result.fit().model().fittedParameterCount());
        assertThrows(UnsupportedOperationException.class, () -> result.events().clear());
        for (int i = 0; i < y.length; i++) {
            double t = x[i][0] + .003;
            assertEquals(.1 - .24 * t + gaussian(t, .083, .035),
                    result.fit().model().predict(new double[] {t}), 1e-8);
        }
    }

    @Test void separatesTwoSignedExcursionsAndLeavesAnIsolatedFaultDownweighted() {
        var x = new double[320][1];
        var y = new double[x.length];
        var noise = new Random(2761);
        for (int i = 0; i < y.length; i++) {
            double t = x[i][0] = (160. - i + .15 * noise.nextDouble()) / 160;
            y[i] = .2 + .4 * t - .8 * gaussian(t, -.45, .05) + gaussian(t, .25, .035)
                    + .008 * noise.nextGaussian();
        }
        y[120] += 5;
        var copy = y.clone();
        var result = TransientEquationFit.fit(x, y, 0, LINEAR).orElseThrow();
        assertEquals(2, result.events().size());
        assertEquals(-.45, result.events().getFirst().center(), .005);
        assertEquals(.25, result.events().getLast().center(), .005);
        assertEquals(8, result.fit().model().fittedParameterCount());
        assertTrue(result.fit().weights()[120] < .05);
        assertTrue(result.fit().weights()[119] > .25);
        assertEquals(1.3, result.fit().model().predict(new double[] {.25}), .035);
        assertEquals(-.78, result.fit().model().predict(new double[] {-.45}), .035);
        assertArrayEquals(copy, y);
        assertEquals(RobustEquationFit.Source.MAD, result.fit().source());
    }

    @Test void preservesRobustFallbackForSpikesStepsPlateausAndAlternatingBursts() {
        for (int scenario = 0; scenario < 5; scenario++) {
            var x = new double[200][1];
            var y = new double[x.length];
            var random = new Random(66);
            for (int i = 0; i < y.length; i++) {
                double t = x[i][0] = i / 200.;
                y[i] = 4 - t + .005 * random.nextGaussian() + switch (scenario) {
                    case 0 -> i == 102 ? 3 : 0;
                    case 1 -> i >= 100 ? .6 : 0;
                    case 2 -> i >= 80 && i <= 96 ? .7 : 0;
                    case 3 -> i >= 80 && i <= 96 ? (i % 2 == 0 ? 1 : -1) : 0;
                    default -> gaussian(t, .998, .026);
                };
            }
            assertFallback(x, y);
        }
    }

    @Test void declinesAmbiguousTimingGapsDuplicatesAndUnknownAxes() {
        var x = new double[240][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double t = x[i][0] = i < 120 ? i - 126 : i - 114;
            y[i] = .25 * t + gaussian(t, 0, 9);
        }
        assertFallback(x, y);
        x[120][0] = x[119][0];
        assertFallback(x, y);
        assertThrows(IllegalArgumentException.class, () -> TransientEquationFit.fit(x, y, -1, LINEAR));
        assertThrows(IllegalArgumentException.class, () -> TransientEquationFit.fit(x, y, 1, LINEAR));
        assertTrue(TransientEquationFit.fit(x, y, 0, List.of(LINEAR.getFirst(), LINEAR.getFirst())).isEmpty());
    }

    @Test void retainsAHeavyTailedPulseInDifferentResponseUnits() {
        for (double unit : new double[] {1e-9, 1, 1e9}) {
            var x = new double[256][1];
            var y = new double[x.length];
            var random = new Random(71);
            for (int i = 0; i < y.length; i++) {
                double t = x[i][0] = (i - 128.) / 128.;
                double z = (t + .2) / .04;
                y[i] = unit * (.1 + .2 * t - .9 / (1 + z * z) + .005 * random.nextGaussian());
            }
            var result = TransientEquationFit.fit(x, y, 0, LINEAR).orElseThrow();
            var event = result.events().getFirst();
            assertEquals(Shape.LORENTZIAN, event.shape());
            assertEquals(-.2, event.center(), .003);
            assertEquals(.04, event.width(), .005);
            assertEquals(-.84, result.fit().model().predict(new double[] {-.2}) / unit, .025);
        }
    }

    private static void assertFallback(double[][] x, double[] y) {
        var expected = RobustEquationFit.fit(x, y, 0, LINEAR).orElseThrow();
        var result = TransientEquationFit.fit(x, y, 0, LINEAR).orElseThrow();
        assertTrue(result.events().isEmpty(), result.events().toString());
        assertEquals(expected.model().expression(), result.fit().model().expression());
        assertArrayEquals(expected.weights(), result.fit().weights());
    }
}
