package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class GrowthProfileSearchTest {
    @Test
    void fitsSignedAmplitudesAndOffsetsInOriginalUnits() {
        var exponential = check("profiled_exponential", x -> 6.5 - 2.75 * Math.exp(0.43 * x), -1.4, 3.5);
        assertEquals(0.43, ((SignalComponent.Exponential) exponential.signalComponent().orElseThrow()).rate(), 1e-10);
        var power = check("profiled_power", x -> 3.1 - 1.4 * Math.pow(x, 2.35), 0.4, 2.5);
        assertEquals(2.35, ((SignalComponent.Power) power.signalComponent().orElseThrow()).exponent(), 1e-10);
        assertTrue(Double.isNaN(power.predict(new double[] {-1})));
    }

    @Test
    void narrowIntervalsCanSupportBothFamiliesUntilNewMeasurementsDistinguishThem() {
        var law = (DoubleUnaryOperator) x -> 3 - 2 * Math.exp(.9 * x);
        var x = sample(.99, 1.01);
        var fitted = GrowthProfileSearch.fit(x, targets(x, law));
        var exp = fitted.stream().filter(m -> m.family().equals("profiled_exponential")).findFirst().orElseThrow();
        var pow = fitted.stream().filter(m -> m.family().equals("profiled_power")).findFirst().orElseThrow();
        for (double u : new double[] {.9907, .9965, 1.0085}) {
            assertEquals(law.applyAsDouble(u), exp.predict(new double[] {u}), 1e-7);
            assertEquals(law.applyAsDouble(u), pow.predict(new double[] {u}), 1e-6);
        }
        assertTrue(Math.abs(pow.predict(new double[] {4}) - exp.predict(new double[] {4})) > 1);
    }

    @Test
    void keepsMeasurementNoiseInTheLossAndDeclinesConstantOrUnderdeterminedSeries() {
        var x = sample(-1.1, 2.1);
        var law = (DoubleUnaryOperator) u -> -.4 + 1.15 * Math.exp(-.75 * u);
        var y = targets(x, law);
        var noise = new Random(71908);
        for (int i = 0; i < y.length; i++) y[i] += .004 * noise.nextGaussian();
        var fitted = GrowthProfileSearch.fit(x, y);
        assertEquals(1, fitted.size());
        for (double u : new double[] {-1.7, -1.4, 2.5, 3.1}) {
            assertEquals(law.applyAsDouble(u), fitted.getFirst().predict(new double[] {u}), .025);
        }
        assertTrue(GrowthProfileSearch.fit(x, new double[y.length]).isEmpty());
        assertTrue(GrowthProfileSearch.fit(x, targets(x, u -> 2 * u - 5)).isEmpty());
        for (int i = 0; i < x.length; i++) x[i][0] = i % 3 + 1;
        assertTrue(GrowthProfileSearch.fit(x, y).isEmpty());
    }

    private static EquationModel check(String family, DoubleUnaryOperator law, double low, double high) {
        double[][] x = sample(low, high);
        var models = GrowthProfileSearch.fit(x, targets(x, law));
        var fit = models.stream().filter(m -> m.family().equals(family)).findFirst().orElseThrow();
        for (int i = 0; i < 80; i++) {
            double u = low + (high - low) * (i + .47) / 60;
            assertEquals(law.applyAsDouble(u), fit.predict(new double[] {u}), 1e-10);
        }
        return fit;
    }

    private static double[][] sample(double low, double high) {
        var random = new Random(81912);
        double[][] inputs = new double[144][1];
        for (double[] row : inputs) row[0] = low + (high - low) * random.nextDouble();
        return inputs;
    }

    private static double[] targets(double[][] x, DoubleUnaryOperator function) {
        return Arrays.stream(x).mapToDouble(row -> function.applyAsDouble(row[0])).toArray();
    }
}
