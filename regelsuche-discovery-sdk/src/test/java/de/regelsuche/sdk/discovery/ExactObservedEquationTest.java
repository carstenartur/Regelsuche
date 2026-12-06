package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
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
        var exact = result.ranked().stream().map(rank -> rank.model())
                .filter(model -> model.family().equals("observed_exact_polynomial")).findFirst().orElseThrow();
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
}
