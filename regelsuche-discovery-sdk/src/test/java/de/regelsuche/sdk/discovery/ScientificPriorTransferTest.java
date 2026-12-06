package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

class ScientificPriorTransferTest {
    private static final ToDoubleFunction<double[]> SOURCE = x -> x[0] * x[0] + Math.sin(x[1] + x[2]);
    private static final ToDoubleFunction<double[]> TARGET = x -> 1.75 * SOURCE.applyAsDouble(x) - 0.4375;

    @Test
    void calibratesIndependentSeriesAndKeepsTheOrdinarySearchForAnUnrelatedResponse(TestReporter reporter) {
        double[][] sourceRows = points(19193, 384, 1.8);
        var prior = RegelsucheDiscovery.discoverEquations(sourceRows, targets(sourceRows, SOURCE));
        var options = EquationSearchOptions.standard().withPrior(prior);
        double[][] next = points(37139, 18, 1.4);
        long[] series = new long[next.length];
        for (int i = 0; i < series.length; i++) series[i] = i / 2;
        var ordinary = RegelsucheDiscovery.discoverEquations(next, targets(next, TARGET), series);
        var transferred = RegelsucheDiscovery.discoverEquationsWithOptions(next, targets(next, TARGET), series, options);
        double[][] test = points(87123, 512, 2.8);
        double ordinaryWorst = worst(ordinary.best().orElseThrow().model(), test, TARGET);
        var model = transferred.best().orElseThrow().model();
        double transferredWorst = worst(model, test, TARGET);
        reporter.publishEntry("max-absolute-error", ordinaryWorst + " -> " + transferredWorst);
        assertTrue(ordinaryWorst > 0.1);
        assertTrue(transferredWorst < 1e-10, model::expression);
        assertEquals("recalibrated_equation", model.family());
        assertEquals(ordinary.fitRows(), transferred.fitRows());
        assertEquals(ordinary.edgeValidationRows(), transferred.edgeValidationRows());

        ToDoubleFunction<double[]> different = x -> 2 * x[1] - 0.75;
        var other = RegelsucheDiscovery.discoverEquationsWithOptions(next, targets(next, different), options);
        assertTrue(worst(other.best().orElseThrow().model(), test, different) < 1e-10);
        assertTrue(other.ranked().stream().anyMatch(r -> r.model().family().equals("transferred_equation")));
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.discoverEquationsWithOptions(
                new double[16][2], new double[16], options));
    }

    @Test
    void residualSearchOffersTheSameFrozenWinnerAsExplicitModelRefinement() {
        int seed = 1709;
        var sourceTask = ScientificLearnedTransferStudy.Task.SOURCE;
        var targetTask = ScientificLearnedTransferStudy.Task.COSINE;
        var x = ScientificLearnedTransferStudy.points(seed, sourceTask, 0);
        var residuals = EquationSearchOptions.standard().withResidualRefinement();
        var prior = RegelsucheDiscovery.discoverEquationsWithOptions(x,
                ScientificLearnedTransferStudy.targets(seed, sourceTask, 0, x), residuals);
        var next = ScientificLearnedTransferStudy.points(seed, targetTask, 0);
        var target = ScientificLearnedTransferStudy.targets(seed, targetTask, 0, next);
        var explicit = RegelsucheDiscovery.refineEquation(prior.best().orElseThrow().model(), next, target);
        var byPrior = RegelsucheDiscovery.discoverEquationsWithOptions(next, target, residuals.withPrior(prior));
        var ood = ScientificLearnedTransferStudy.points(seed, targetTask, 2);
        var expected = ScientificLearnedTransferStudy.targets(seed, targetTask, 2, ood);
        for (var result : java.util.List.of(explicit, byPrior)) {
            var winner = result.best().orElseThrow().model();
            for (int i = 0; i < ood.length; i++) assertEquals(expected[i], winner.predict(ood[i]), 1e-9,
                    winner::expression);
        }
    }

    private static double[][] points(long seed, int count, double extent) {
        var random = new SplittableRandom(seed);
        double[][] rows = new double[count][3];
        for (double[] row : rows) {
            for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(-extent, extent);
        }
        return rows;
    }

    private static double[] targets(double[][] rows, ToDoubleFunction<double[]> law) {
        return Arrays.stream(rows).mapToDouble(law).toArray();
    }

    private static double worst(EquationModel model, double[][] points, ToDoubleFunction<double[]> law) {
        return Arrays.stream(points).mapToDouble(row -> Math.abs(model.predict(row) - law.applyAsDouble(row)))
                .max().orElseThrow();
    }
}
