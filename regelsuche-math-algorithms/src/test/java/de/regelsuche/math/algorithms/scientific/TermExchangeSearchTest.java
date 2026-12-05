package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.Test;

class TermExchangeSearchTest {
    @Test
    void replacesCorrelatedProxyWithASecondIndependentCoordinate() {
        var random = new Random(90751);
        double[][] x = new double[128][5];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double a = random.nextGaussian();
            double b = random.nextGaussian();
            y[i] = a + b;
            for (int proxy = 0; proxy < 3; proxy++) {
                x[i][proxy] = 1.3 * a + 0.7 * b + 0.06 * random.nextGaussian();
            }
            x[i][3] = a;
            x[i][4] = b;
        }
        var columns = new ArrayList<SparseAdditiveSearch.Column>();
        for (int i = 0; i < x[0].length; i++) {
            int axis = i;
            SparseAdditiveSearch.add(columns, x, "x" + i, 1, row -> row[axis]);
        }
        var greedy = ForwardEquationSearch.fitDictionary(x, y, columns, "forward", 2);
        double[][] independent = {{8, -3, 4, 1, 2}, {-3, 10, 1, -2, 1}};
        assertFalse(greedy.stream().anyMatch(m -> predictsBoth(m, independent)));
        double[] unitWeights = new double[y.length];
        Arrays.fill(unitWeights, 1);
        double magnitude = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        var candidates = TermExchangeSearch.fit(columns, y, magnitude, unitWeights);
        assertTrue(candidates.stream().anyMatch(m -> m.fittedParameterCount() == 2 && predictsBoth(m, independent)));
    }

    private static boolean predictsBoth(EquationModel model, double[][] observations) {
        for (double[] input : observations) {
            if (!(Math.abs(model.predict(input) - input[3] - input[4]) < 1e-12)) return false;
        }
        return true;
    }
}
