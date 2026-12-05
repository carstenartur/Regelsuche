package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
        assertTrue(ForwardEquationSearch.fit(x, y, 0, 10, 3).alternatives().isEmpty());
        for (int i = 0; i < y.length; i++) {
            x[i][1] = x[i][0];
            y[i] = 2.2 * x[i][0] - 0.8;
        }
        var path = ForwardEquationSearch.fit(x, y);
        assertEquals(2, path.size());
        assertEquals(2.2 * 2 - 0.8, path.getLast().predict(new double[] {2, 2, 0, 0}), 1e-12);
    }

    @Test
    void keepsAnAlternativeThatRecoversTwoInteractionsDespiteACorrelatedMeasurement() {
        var unseen = proxyMeasurements(6172352, 256, 2.3, 2);
        var x = proxyMeasurements(802734, 48, 1.7, .4);
        double[] y = Arrays.stream(x).mapToDouble(ForwardEquationSearchTest::interaction).toArray();
        var narrow = EquationSearchOptions.standard().withForwardSearch(2, 1e-12);
        var wide = EquationSearchOptions.standard().withForwardSearch(2, 1e-12, 3);
        var original = ScientificEquationSearch.discoverWithOptions(x, y, narrow);
        var branched = ScientificEquationSearch.discoverWithOptions(x, y, wide);
        assertEquals(narrow, EquationSearchOptions.standard().withForwardSearch(2, 1e-12, 1));
        assertThrows(IllegalArgumentException.class, () -> narrow.withForwardSearch(2, 1e-12, 0));
        assertThrows(IllegalArgumentException.class, () -> narrow.withForwardSearch(2, 1e-12, 5));
        assertTrue(original.forwardAlternatives().isEmpty());
        assertEquals(original.forwardPath().stream().map(s -> s.equation().model().expression()).toList(),
                branched.forwardPath().stream().map(s -> s.equation().model().expression()).toList());
        assertTrue(original.forwardAtValidationNmse(1e-12).isEmpty());
        assertTrue(maxError(original.best().orElseThrow().model(), unseen) > 5.7);
        assertTrue(original.ranked().stream().allMatch(fit -> maxError(fit.model(), unseen) > 3));
        var shortest = branched.forwardAtValidationNmse(1e-12).orElseThrow();
        assertEquals(2, shortest.terms());
        assertTrue(branched.forwardAlternatives().contains(shortest));
        assertTrue(branched.ranked().contains(shortest.equation()));
        assertEquals("forward_beam", shortest.equation().model().family());
        assertTrue(maxError(shortest.equation().model(), unseen) < 1e-12);
        assertEquals(shortest.equation(), branched.best().orElseThrow());
        assertEquals(0, branched.forwardAtValidationNmse(2).orElseThrow().terms());
        for (int depth : List.of(1, 2)) {
            assertTrue(branched.forwardAlternatives().stream().filter(s -> s.terms() == depth).count() <= 3);
        }

        // With a weaker proxy the original path already finds the law. An equally short path stays preferred.
        var weak = proxyMeasurements(802734, 48, 1.7, .85);
        var control = ScientificEquationSearch.discoverWithOptions(weak, y, wide);
        var chosen = control.forwardAtValidationNmse(1e-12).orElseThrow();
        assertTrue(control.forwardPath().contains(chosen));
        assertTrue(maxError(chosen.equation().model(), unseen) < 1e-12);
    }

    private static double[][] proxyMeasurements(long seed, int rows, double bound, double noise) {
        var random = new SplittableRandom(seed);
        var x = new double[rows][4];
        for (var row : x) {
            for (int i = 0; i < 3; i++) row[i] = random.nextDouble(-bound, bound);
            row[3] = interaction(row) + noise * random.nextDouble(-bound * bound, bound * bound);
        }
        return x;
    }

    private static double interaction(double[] row) {
        return .375 + 2 * Math.sin(row[0] * row[1]) - Math.sin(row[1] * row[2]);
    }

    private static double maxError(EquationModel model, double[][] points) {
        return Arrays.stream(points).mapToDouble(row -> Math.abs(model.predict(row) - interaction(row))).max().orElseThrow();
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
