package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SpectralNoiseTest {
    @Test void estimatesWhiteNoiseInResponseUnitsDespiteSparseLargeSpikes() {
        var time = times(3073);
        var random = new Random(80738);
        double[] residuals = Arrays.stream(time).map(t -> 10 + .4 * random.nextGaussian()).toArray();
        for (int i = 3; i < time.length; i += 67) residuals[i] = Math.copySign(1e250, i % 2 - .5);
        var original = residuals.clone();
        var estimate = SpectralNoise.estimate(time, residuals).orElseThrow();
        assertTrue(estimate.broadband());
        assertEquals(.4, estimate.sigma(), .04);
        assertArrayEquals(original, residuals);
        assertArrayEquals(times(3073), time);
    }

    @Test void missingRowsHaveZeroWeightAndReversingOrderMakesNoDifference() {
        var random = new Random(17329);
        double[] time = IntStream.range(0, 2048).filter(i -> i % 4 != 2).mapToDouble(i -> .03 * i).toArray();
        var y = Arrays.stream(time).map(t -> 3 * random.nextGaussian()).toArray();
        assertTrue(SpectralNoise.estimate(time, y).isEmpty());
        var estimate = SpectralNoise.estimateOnLattice(time, y).orElseThrow();
        assertTrue(estimate.broadband());
        assertEquals(3, estimate.sigma(), .3);
        assertEquals(estimate, SpectralNoise.estimateOnLattice(reversed(time), reversed(y)).orElseThrow());
    }

    @Test void detectsDominantLinesAndColoredResidualsWithoutTreatingThemAsWhite() {
        var random = new Random(836);
        var time = times(4096);
        var signal = Arrays.stream(time).map(t -> Math.sin(.371 * t) + .05 * random.nextGaussian()).toArray();
        var estimate = SpectralNoise.estimate(time, signal).orElseThrow();
        assertEquals(.05, estimate.sigma(), .006);
        assertFalse(estimate.broadband());
        double[] colored = new double[time.length];
        for (int i = 1; i < colored.length; i++) colored[i] = .94 * colored[i - 1] + random.nextGaussian();
        assertFalse(SpectralNoise.estimate(time, colored).orElseThrow().broadband());
    }

    @Test void scalesWithoutSquaringRawResiduals() {
        var time = times(1024);
        var random = new Random(4377);
        var y = Arrays.stream(time).map(t -> random.nextGaussian()).toArray();
        var reference = SpectralNoise.estimate(time, y).orElseThrow();
        for (double scale : new double[]{1e-250, 1e250}) {
            var scaled = SpectralNoise.estimate(time, Arrays.stream(y).map(v -> v * scale).toArray()).orElseThrow();
            assertEquals(reference.sigma(), scaled.sigma() / scale, 1e-12);
            assertEquals(reference.broadband(), scaled.broadband());
        }
    }

    @Test void declinesUnresolvedNoiseAndAmbiguousOrInvalidSampling() {
        var time = times(128);
        var random = new Random(891);
        var y = Arrays.stream(time).map(t -> random.nextGaussian()).toArray();
        assertTrue(SpectralNoise.estimate(time, new double[128]).isEmpty());
        assertTrue(SpectralNoise.estimate(times(63), Arrays.copyOf(y, 63)).isEmpty());
        assertTrue(SpectralNoise.estimate(time, new double[127]).isEmpty());
        for (double invalid : new double[]{time[12], 13.05, Double.NaN, Double.POSITIVE_INFINITY, 310}) {
            var altered = time.clone();
            altered[13] = invalid;
            assertTrue(SpectralNoise.estimateOnLattice(altered, y).isEmpty());
        }
        y[12] = Double.NaN;
        assertTrue(SpectralNoise.estimate(time, y).isEmpty());
    }

    private static double[] times(int n) {
        return IntStream.range(0, n).asDoubleStream().toArray();
    }

    private static double[] reversed(double[] values) {
        return IntStream.range(0, values.length).mapToDouble(i -> values[values.length - 1 - i]).toArray();
    }
}
