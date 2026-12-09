package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SensorLagTest {
    @Test
    void preservesSignUnitsAndInvertedPolarityAcrossDifferentClocksAndSamplingRates() {
        double[] t = grid(501);
        double[] y = Arrays.stream(t).map(SensorLagTest::wave).toArray();
        for (double lag : new double[] {-.07354, 0, .0451}) {
            double[] u = grid(348), v = new double[u.length];
            for (int i = 0; i < u.length; i++) {
                u[i] = 2.09 - u[i] + .00008 * Math.sin(i);
                v[i] = 6 - 2 * wave(u[i] - lag) + .12 * u[i];
            }
            var alignment = SensorLag.estimate(t, y, u, v, .2).orElseThrow();
            assertEquals(lag, alignment.lag(), .001);
            assertTrue(alignment.correlation() < -.97);
            assertTrue(alignment.overlap() > 300 && alignment.overlap() <= u.length);
            assertEquals(-alignment.lag(), SensorLag.estimate(u, v, t, y, .2).orElseThrow().lag(), 1e-10);
            assertEquals(2.09, u[0]);
        }
    }

    @Test
    void masksGapsAndLimitsTheInfluenceOfIsolatedSpikes() {
        double[] t = grid(501);
        double[] y = Arrays.stream(t).map(SensorLagTest::wave).toArray();
        double[] u = Arrays.stream(t).filter(x -> x < .55 || x > .85).toArray();
        double[] v = Arrays.stream(u).map(x -> wave(x - .061)).toArray();
        y[13] = -500;
        v[72] = 1000;
        var alignment = SensorLag.estimate(t, y, u, v, .2).orElseThrow();
        assertEquals(.061, alignment.lag(), .002);
        assertTrue(alignment.overlap() <= u.length);
        assertTrue(SensorLag.estimate(t, y, u, v, .02).isEmpty());
    }

    @Test
    void weakerCorrelationsNeedCorroborationInBothHalves() {
        double[] t = grid(2049), y = new double[t.length], v = new double[t.length];
        var random = new Random(9631);
        for (int i = 0; i < t.length; i++) {
            y[i] = random.nextGaussian();
            v[i] = .45 * y[i] + random.nextGaussian();
        }
        var result = SensorLag.estimate(t, y, t, v, .08).orElseThrow();
        assertTrue(result.correlation() > .30 && result.correlation() < .55);
        assertEquals(0, result.lag(), .0001);
        for (int i = 0; i < t.length; i++) v[i] += i < t.length / 2 ? .55 * y[i] : -.45 * y[i];
        assertTrue(SensorLag.estimate(t, y, t, v, .08).isEmpty());
    }

    @Test
    void declinesPeriodicFlatLinearShortOrUnrelatedTracesAndDisjointTimeRanges() {
        double[] t = grid(501);
        double[] y = Arrays.stream(t).map(SensorLagTest::wave).toArray();
        double[] periodic = Arrays.stream(t).map(x -> Math.sin(40 * x)).toArray();
        assertTrue(SensorLag.estimate(t, periodic, t, periodic, .2).isEmpty());
        assertTrue(SensorLag.estimate(t, y, t, t, .2).isEmpty());
        assertTrue(SensorLag.estimate(t, y, t, new double[t.length], .2).isEmpty());
        assertTrue(SensorLag.estimate(t, y, grid(31), grid(31), .2).isEmpty());
        assertTrue(SensorLag.estimate(t, y, t, new Random(77).doubles(t.length).toArray(), .2).isEmpty());
        assertTrue(SensorLag.estimate(t, y, Arrays.stream(t).map(x -> x + 5).toArray(), y, .2).isEmpty());
    }

    @Test
    void largeDcOffsetDoesNotTurnRoundingOnAStraightRampIntoAFalseMatch() {
        double[] t = IntStream.range(0, 128).asDoubleStream().toArray();
        double[] ramp = Arrays.stream(t).map(x -> 1e8 + x).toArray();
        assertTrue(SensorLag.estimate(t, ramp, t, ramp, 10).isEmpty());
    }

    @Test
    void rejectsMalformedInputsAndExcessiveGrids() {
        double[] t = grid(501), y = Arrays.stream(t).map(SensorLagTest::wave).toArray();
        assertThrows(IllegalArgumentException.class, () -> SensorLag.estimate(t, y, t, y, 0));
        assertThrows(IllegalArgumentException.class, () -> SensorLag.estimate(t, y, t, y, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> SensorLag.estimate(t, y, t, grid(40), .1));
        assertThrows(IllegalArgumentException.class, () -> new SensorLag.Estimate(0, 1.1, 42));
        t[500] = 1e12;
        assertTrue(SensorLag.estimate(t, y, t, y, .2).isEmpty());
        t[500] = t[499];
        assertTrue(SensorLag.estimate(t, y, t, y, .2).isEmpty());
        t[500] = 2;
        y[12] = Double.NaN;
        assertTrue(SensorLag.estimate(t, y, t, y, .2).isEmpty());
    }

    private static double[] grid(int n) {
        return IntStream.range(0, n).mapToDouble(i -> 2. * i / (n - 1)).toArray();
    }

    private static double wave(double t) {
        return Math.sin(37 * t + 12 * t * t) + .85 * Math.cos(21 * t + .2) + .18 * Math.cos(101 * t);
    }
}
