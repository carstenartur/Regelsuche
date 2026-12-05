package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ForwardEquationSearchTest {
    @Test
    void growsNestedSupportRefitsEarlierTermsAndStopsAtTheRequestedAccuracy() {
        double[][] train = sample(61723, 480, 1.0);
        double[] y = Arrays.stream(train).mapToDouble(ForwardEquationSearchTest::law).toArray();
        var path = ForwardEquationSearch.fit(train, y);
        assertEquals(4, path.size());
        assertEquals(path.getFirst().predict(train[0]), path.getFirst().predict(train[1]));
        double lastLoss = Double.POSITIVE_INFINITY;
        for (var stage : path) {
            assertEquals("forward_additive", stage.family());
            double loss = 0;
            for (int i = 0; i < train.length; i++) loss += Math.pow(stage.predict(train[i]) - y[i], 2);
            assertTrue(loss < lastLoss);
            lastLoss = loss;
        }
        var firstTerm = path.get(1);
        var finalModel = path.getLast();
        double[] origin = new double[4];
        double[] firstAxis = {1, 0, 0, 0};
        double earlySlope = firstTerm.predict(firstAxis) - firstTerm.predict(origin);
        double finalSlope = finalModel.predict(firstAxis) - finalModel.predict(origin);
        assertEquals(6, finalSlope, 1e-10);
        assertTrue(Math.abs(earlySlope - finalSlope) > 1e-5);
        for (double[] point : sample(51092, 280, 1.8)) assertEquals(law(point), finalModel.predict(point), 1e-10);
        assertEquals(1, ForwardEquationSearch.fit(train, y, 1, 10).size());
        assertEquals(1, ForwardEquationSearch.fit(train, y, 0, 0).size());
        var budgeted = ForwardEquationSearch.fit(train, y, 0, 2);
        var loose = ForwardEquationSearch.fit(train, y, .02, 10);
        assertEquals(expressions(path.subList(0, 3)), expressions(budgeted));
        assertEquals(expressions(path.subList(0, 2)), expressions(loose));
    }

    @Test
    void handlesConstantTargetsIndependentNoiseAndDependentColumns() {
        double[][] x = sample(19843, 640, 1.0);
        double[] y = new double[x.length];
        Arrays.fill(y, 3.4);
        assertEquals(1, ForwardEquationSearch.fit(x, y).size());
        var noise = new SplittableRandom(19844);
        for (int i = 0; i < y.length; i++) y[i] = noise.nextDouble(-1, 1);
        assertEquals(1, ForwardEquationSearch.fit(x, y).size());
        for (int i = 0; i < y.length; i++) {
            x[i][1] = x[i][0];
            y[i] = 2.2 * x[i][0] - 0.8;
        }
        var path = ForwardEquationSearch.fit(x, y);
        assertEquals(2, path.size());
        assertEquals(2.2 * 2 - 0.8, path.getLast().predict(new double[] {2, 2, 0, 0}), 1e-12);
    }

    private static List<String> expressions(List<EquationModel> models) {
        return models.stream().map(EquationModel::expression).toList();
    }

    private static double law(double[] x) {
        return 0.27 + 6 * x[0] + 0.53 * x[1] * x[1] + 0.07 * Math.sin(x[2] * x[3]);
    }

    private static double[][] sample(long seed, int n, double bound) {
        var rng = new SplittableRandom(seed);
        double[][] x = new double[n][4];
        for (double[] row : x) {
            for (int j = 0; j < row.length; j++) row[j] = rng.nextDouble(-bound, bound);
        }
        return x;
    }
}
