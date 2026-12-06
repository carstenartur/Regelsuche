package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ExactObservedEquationTest {
    @Test
    void competesWithOtherModelsAndExportsAnExecutableRationalExpression() {
        double[][] x = new double[64][2];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = (i * 11) % 7;
            x[i][1] = 3.0 * (i - 32);
            double v = x[i][1];
            y[i] = v * v * v / 3.0 - 17.0 * v + 0.5;
        }
        var options = EquationSearchOptions.standard().withExactObservedPolynomials();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        var exact = result.observedPolynomialLaw().orElseThrow().model();
        assertEquals("observed_exact_polynomial", exact.family());
        assertTrue(exact.expression().contains("/"));
        var evaluator = RegelsucheDiscovery.prepareEquation(exact).newEvaluator();
        var selected = result.parsimonious().orElseThrow().model();
        for (int k : new int[]{-110, 0, 125}) {
            double[] point = {-16, k};
            double expected = k * k * k / 3.0 - 17.0 * k + 0.5;
            assertEquals(expected, evaluator.applyAsDouble(point), 1e-8);
            assertEquals(expected, selected.predict(point), 1e-8);
        }
    }

    @Test
    void distinguishesAmbiguousObservedLawsFromTheOrdinaryPrediction() {
        double[][] x = new double[64][2];
        for (int i = 0; i < x.length; i++) x[i] = new double[]{i, i};
        double[] y = Arrays.stream(x).mapToDouble(row -> 2 * row[0] + 3).toArray();
        var options = EquationSearchOptions.standard();
        assertTrue(RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options).observedPolynomialLaw().isEmpty());
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options.withExactObservedPolynomials());
        var observed = result.observedPolynomials();
        assertEquals(2, observed.size());
        assertEquals(observed.getFirst(), result.observedPolynomialLaw().orElseThrow());
        assertTrue(result.ranked().indexOf(observed.getFirst()) < result.ranked().indexOf(observed.getLast()));
        assertEquals(2, observed.stream().map(candidate -> candidate.model().predict(new double[]{1, 2})).distinct().count());
        y[17] += .25;
        var corrupted = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options.withExactObservedPolynomials());
        assertTrue(corrupted.observedPolynomials().isEmpty());
        assertTrue(corrupted.parsimonious().isPresent());
    }
}
