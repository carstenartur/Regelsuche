package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.CoefficientMeasurement.Agreement;
import java.util.SplittableRandom;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

@SuppressWarnings("deprecation") // Explicit compatibility check of the SDK entry points.
class ScientificOutputPowerTest {
    private static double[][] settings(int count, long seed, double extent) {
        var r = new SplittableRandom(seed);
        double[][] x = new double[count][2];
        for (double[] row : x) {
            row[0] = r.nextDouble(-extent, extent);
            row[1] = r.nextDouble(-extent, extent);
        }
        return x;
    }

    private static double[] targets(double[][] x, DoubleBinaryOperator law) {
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) y[i] = law.applyAsDouble(x[i][0], x[i][1]);
        return y;
    }

    @Test
    void bothOutputPowersRecoverLawsOfEitherSignOnFreshInputs() {
        double[][] train = settings(480, 7653241, 1.7);
        double[][] test = settings(500, 6537299, 2);
        DoubleBinaryOperator[] laws = {
                (x, z) -> Math.sqrt(3 + .5 * Math.sin(x) + .25 * z * z),
                (x, z) -> -Math.sqrt(2 + .2 * Math.cos(x) + .5 * z * z),
                (x, z) -> Math.pow(2 + .6 * Math.sin(x) + .25 * z, 2),
                (x, z) -> -Math.pow(1.75 + .3 * Math.cos(x) + .4 * z, 2)
        };
        for (int i = 0; i < laws.length; i++) {
            DoubleBinaryOperator law = laws[i];
            double[] y = targets(train, law);
            var ordinary = RegelsucheDiscovery.discoverEquations(train, y);
            var expanded = RegelsucheDiscovery.discoverEquationsWithOutputPowers(train, y);
            var best = expanded.best().orElseThrow();
            assertEquals(i < 2 ? "sqrt_additive" : "squared_additive", best.model().family());
            assertTrue(best.selectionScore() < ordinary.best().orElseThrow().selectionScore());
            for (double[] row : test) {
                double expected = law.applyAsDouble(row[0], row[1]);
                assertEquals(expected, best.model().predict(row), 1e-8 * Math.abs(expected));
            }
        }
    }

    @Test
    void extendedEntryPointKeepsWholeSeriesAndRespectsMixedFitSigns() {
        double[][] x = settings(480, 573021, 1.7);
        long[] groups = new long[x.length];
        for (int i = 0; i < groups.length; i++) groups[i] = i / 40;
        double[] y = targets(x, (a, b) -> -Math.sqrt(2 + .2 * Math.cos(a) + .5 * b * b));
        var grouped = RegelsucheDiscovery.discoverEquationsWithOutputPowers(x, y, groups);
        assertEquals("sqrt_additive", grouped.best().orElseThrow().model().family());
        assertEquals(0, grouped.interiorValidationRows() % 40);
        assertEquals(0, grouped.edgeValidationRows() % 40);
        assertThrows(NullPointerException.class, () -> RegelsucheDiscovery.discoverEquationsWithOutputPowers(x, y, null));
        assertThrows(IllegalArgumentException.class,
                () -> RegelsucheDiscovery.discoverEquationsWithOutputPowers(x, y, new long[x.length]));

        double[] mixed = targets(x, (a, b) -> a + b);
        var original = RegelsucheDiscovery.discoverEquations(x, mixed, groups);
        var expanded = RegelsucheDiscovery.discoverEquationsWithOutputPowers(x, mixed, groups);
        assertEquals(original.ranked().size(), expanded.ranked().size());
        assertEquals(original.best().orElseThrow().model().expression(), expanded.best().orElseThrow().model().expression());
        assertEquals(original.best().orElseThrow().selectionScore(), expanded.best().orElseThrow().selectionScore());
    }

    @Test
    void aFollowUpMeasurementCanDistinguishTheWrappedFreeAndSharedSensorGains() {
        var random = new SplittableRandom(91247);
        double[][] train = new double[480][2];
        for (double[] row : train) {
            row[0] = random.nextDouble(.2, 1.8);
            row[1] = .64 * row[0] + random.nextDouble(-.05, .05);
        }
        double[][] feasible = {{.2, 1.8}, {1.8, .15}};
        for (boolean squareRoot : new boolean[] {true, false}) {
            DoubleUnaryOperator response = squareRoot ? Math::sqrt : v -> -v * v;
            DoubleBinaryOperator law = (a, b) -> response.applyAsDouble(a + 2 * b + .0015 * (b - .64 * a));
            var result = RegelsucheDiscovery.discoverEquationsWithOutputPowers(train, targets(train, law));
            var pair = result.coefficientComparisons().stream()
                    .filter(c -> c.restricted().model().family().equals(squareRoot ? "sqrt_additive" : "squared_additive"))
                    .filter(c -> c.unrestricted().model().fittedParameterCount() == 2
                            && c.restricted().model().fittedParameterCount() == 1)
                    .filter(c -> Math.abs(c.unrestricted().model().predict(feasible[0]) - law.applyAsDouble(.2, 1.8)) < 1e-8)
                    .findFirst().orElseThrow();
            assertEquals(pair.restricted().model().family(), pair.unrestricted().model().family());
            var measurement = pair.designMeasurement(feasible, 1e-5).orElseThrow();
            double[] point = feasible[measurement.candidateIndex()];
            assertEquals(Agreement.UNRESTRICTED_ONLY, measurement.assess(law.applyAsDouble(point[0], point[1])));
        }
    }
}
