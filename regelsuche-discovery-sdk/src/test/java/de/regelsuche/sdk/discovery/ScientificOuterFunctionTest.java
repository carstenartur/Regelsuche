package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class ScientificOuterFunctionTest {
    @Test
    void recoversNestedLawsOnIndependentWiderMeasurements() {
        check("exp_forward", Math::exp);
        check("negative_exp_forward", v -> -Math.exp(v));
        check("log_forward", Math::log);
        check("reciprocal_forward", v -> 1.0 / v);
    }

    private static void check(String expectedFamily, DoubleUnaryOperator outer) {
        double[][] x = sample(81071, 192, 0.8);
        double[] y = Arrays.stream(x).mapToDouble(row -> outer.applyAsDouble(inner(row))).toArray();
        var base = EquationSearchOptions.standard().withForwardSearch(2, 1e-12);
        var previous = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, base).best().orElseThrow();
        var options = base.withOuterFunctions();
        assertTrue(options.outerFunctions());
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        var fit = result.ranked().stream().filter(r -> r.model().family().equals(expectedFamily)).findFirst().orElseThrow();
        var winner = result.best().orElseThrow();
        assertTrue(fit.edgeNmse() < 1e-24);
        double previousError = 0;
        for (double[] row : sample(27171, 256, 1.15)) {
            double expected = outer.applyAsDouble(inner(row));
            previousError = Math.max(previousError, Math.abs(expected - previous.model().predict(row)));
            assertEquals(expected, fit.model().predict(row), 2e-12);
            assertEquals(expected, winner.model().predict(row), 2e-12);
        }
        if (expectedFamily.equals("log_forward") || expectedFamily.equals("negative_exp_forward")) {
            assertTrue(previousError > 1e-3);
        } else {
            assertTrue(previousError < 2e-12);
        }
    }

    private static double inner(double[] row) {
        return 2.0 + 0.45 * row[0] * row[1] - 0.75 * row[2];
    }

    @Test
    void respectsTheTermBudgetAndTheDomainOfEveryInverseLink() {
        double[][] x = sample(81072, 128, 1);
        double[] y = Arrays.stream(x).mapToDouble(ScientificOuterFunctionTest::inner).toArray();
        var base = EquationSearchOptions.standard();
        assertFalse(base.outerFunctions());
        var zeroTerms = base.withForwardSearch(0, 0).withOuterFunctions();
        var noTerms = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, zeroTerms);
        assertTrue(noTerms.ranked().stream().noneMatch(r -> r.model().family().endsWith("_forward")));
        for (int i = 0; i < y.length; i++) y[i] = 1000 * ((i % 3) - 1);
        var noRealInverse = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, base.withOuterFunctions());
        assertTrue(noRealInverse.ranked().stream().noneMatch(r -> r.model().family().endsWith("_forward")));
    }

    private static double[][] sample(long seed, int rows, double bound) {
        var source = new Random(seed);
        double[][] x = new double[rows][3];
        for (double[] row : x) {
            for (int i = 0; i < row.length; i++) row[i] = (2 * source.nextDouble() - 1) * bound;
        }
        return x;
    }
}
