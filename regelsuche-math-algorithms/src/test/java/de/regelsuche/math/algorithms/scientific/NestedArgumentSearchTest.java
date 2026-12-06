package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class NestedArgumentSearchTest {
    @Test
    void anArithmeticCoordinateCanPredictShuffledRowsThroughAnOuterFunction() {
        ToDoubleFunction<double[]> law = r -> 1.27 + 2.2 * Math.sin((r[2] + r[0]) / r[1]);
        checkLaw(3, law);
    }

    @Test
    void adaptsFrequencyAndPhaseToTheScaleOfAnInnerCoordinate() {
        ToDoubleFunction<double[]> law = r -> -2.1 + 0.9 * Math.cos(2.78 * (r[0] - r[2]) * r[1] + 0.61);
        checkLaw(3, law);
    }

    @Test
    void findsAVaryingEnvelopeAroundANonlinearResponse() {
        ToDoubleFunction<double[]> law = r -> 2.4 * r[3] * (1 - Math.cos((r[0] - r[1]) * r[2]));
        checkLaw(4, law);
    }

    @Test
    void anIntegerPowerHypothesisCoversBothSignsAfterRoundingObservations() {
        var random = new Random(107);
        double[][] x = new double[240][];
        double[] y = new double[x.length];
        var base = ScientificFormula.input(0).subtract(ScientificFormula.input(1));
        var response = ScientificFormula.input(2).divide(ScientificFormula.input(3)).cos();
        for (int i = 0; i < x.length; i++) {
            x[i] = row(random, 4, 2);
            y[i] = 1.8 * Math.pow(base.applyAsDouble(x[i]), 3) * response.applyAsDouble(x[i])
                    * (1 + 2e-5 * random.nextGaussian());
        }
        var result = new ArrayList<EquationModel>();
        PowerProductSearch.fitNestedFactor(x, y, base, response, result);
        assertEquals(1, result.size());
        var chosen = result.getFirst();
        assertTrue(chosen.expression().contains("**3.0"));
        for (double first : new double[]{1, 2, 3}) {
            double[] point = {first, 2, 1, 3};
            assertEquals(1.8 * Math.pow(first - 2, 3) * Math.cos(1.0 / 3), chosen.predict(point), 0.001);
            assertEquals(chosen.predict(point), chosen.formula().orElseThrow().applyAsDouble(point));
        }
    }

    private static void checkLaw(int dimensions, ToDoubleFunction<double[]> law) {
        var random = new Random(21973);
        var x = new double[240][];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i] = row(random, dimensions, 3);
            y[i] = law.applyAsDouble(x[i]);
        }
        var fit = ScientificEquationSearch.discoverWithOptions(x, y,
                EquationSearchOptions.standard().withNestedArguments());
        var chosen = fit.relativeErrorSelection().orElseThrow().model();
        assertEquals("nested_argument", chosen.family());
        assertTrue(chosen.formula().isPresent());
        for (int i = 0; i < 100; i++) {
            var point = row(random, dimensions, 5);
            double expected = law.applyAsDouble(point);
            assertEquals(expected, chosen.predict(point), 1e-6 * Math.max(1, Math.abs(expected)));
        }
    }

    private static double[] row(Random random, int dimensions, double range) {
        var result = new double[dimensions];
        for (int i = 0; i < dimensions; i++) result[i] = 0.35 + random.nextDouble() * range;
        return result;
    }
}
