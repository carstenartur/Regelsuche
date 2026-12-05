package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

/** Frozen transfer controls with whole trajectories, finite search budgets and irreducible noise. */
class ScientificForwardTransferTest {
    private record Law(String name, int groups, int rows, boolean pairedNoise,
                       ToDoubleFunction<double[]> response) {}
    private record Data(double[][] x, double[] y, long[] ids) {}
    private record Fit(Law law, EquationModel ordinary, EquationSearchResult expanded) {}

    private static final List<Law> LAWS = List.of(
            new Law("three-interactions", 12, 4, false,
                    x -> 0.375 + 1.75 * x[0] * x[1] - 1.125 * x[2] * x[3] + 0.625 * x[0] * x[3]),
            new Law("wave-plus-product", 20, 8, false, x -> 0.625 - 1.8 * Math.sin(x[0]) + 0.72 * x[1] * x[2]),
            new Law("noisy-slope", 20, 8, true, x -> 0.42 + 2 * x[2]),
            new Law("noisy-constant", 20, 8, true, x -> 0.42));

    @Test
    void comparesStepwiseModelsOnFreshSeriesAndStopsWhenExtraTermsCannotExplainNoise(TestReporter reporter) {
        var fits = new ArrayList<Fit>();
        var options = EquationSearchOptions.standard().withForwardSearch(8, 0.0);
        for (Law law : LAWS) {
            Data training = sample(law, law.groups(), law.rows(), 2465873L, false, law.pairedNoise());
            var previous = RegelsucheDiscovery.discoverEquations(training.x(), training.y(), training.ids());
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(
                    training.x(), training.y(), training.ids(), options);
            assertTrue(previous.forwardPath().isEmpty(), law.name());
            fits.add(new Fit(law, previous.best().orElseThrow().model(), result));
        }
        int accurateMultiTermPaths = 0;
        for (Fit fit : fits) {
            Law law = fit.law();
            List<Data> panels = List.of(sample(law, 16, 8, 172017L, false, false),
                    sample(law, 16, 8, 398011L, true, false));
            var path = fit.expanded().forwardPath();
            assertFalse(path.isEmpty(), law.name());
            for (int i = 0; i < path.size(); i++) assertEquals(i, path.get(i).terms());
            var firstEnough = fit.expanded().forwardAtValidationNmse(1e-12);
            double previousError = worst(fit.ordinary(), panels);
            double winnerError = worst(fit.expanded().best().orElseThrow().model(), panels);
            var errors = path.stream().map(step -> worst(step.equation().model(), panels)).toList();
            reporter.publishEntry(law.name(), "oldMax=" + previousError + ", winnerMax=" + winnerError
                    + ", stepMax=" + errors + ", firstBoth1e-12=" + firstEnough.map(step -> step.terms()));
            if (law.pairedNoise()) {
                assertEquals(law.name().equals("noisy-constant") ? 1 : 2, path.size(), law.name());
                assertTrue(fit.expanded().forwardAtValidationNmse(0.0).isEmpty(), law.name());
            } else {
                assertTrue(path.size() > 1 && path.size() <= 9, law.name());
                if (firstEnough.isPresent() && worst(firstEnough.orElseThrow().equation().model(), panels) < 1e-9) {
                    accurateMultiTermPaths++;
                }
            }
        }
        assertTrue(accurateMultiTermPaths >= 1, "A multi-term path must transfer to new series");
    }

    @Test
    void distinguishesTermBudgetsFromAHoldoutTarget() {
        Law law = LAWS.getFirst();
        Data training = sample(law, law.groups(), law.rows(), 2465873L, false, false);
        var zero = withBudget(training, 0, 0.0);
        var one = withBudget(training, 1, 0.0);
        var loose = withBudget(training, 8, 10.0);
        assertEquals(1, zero.forwardPath().size());
        assertEquals(2, one.forwardPath().size());
        assertEquals(1, loose.forwardPath().size());
        assertTrue(one.forwardAtValidationNmse(1e-12).isEmpty());
        assertEquals(0, loose.forwardAtValidationNmse(10.0).orElseThrow().terms());
    }

    private static EquationSearchResult withBudget(Data training, int terms, double tolerance) {
        return RegelsucheDiscovery.discoverEquationsWithOptions(training.x(), training.y(), training.ids(),
                EquationSearchOptions.standard().withForwardSearch(terms, tolerance));
    }

    private static double worst(EquationModel model, List<Data> panels) {
        double max = 0;
        for (Data panel : panels) {
            for (int i = 0; i < panel.y().length; i++) {
                max = Math.max(max, Math.abs(model.predict(panel.x()[i]) - panel.y()[i]));
            }
        }
        return max;
    }

    private static Data sample(Law law, int groups, int count, long seed, boolean external, boolean noise) {
        var random = new SplittableRandom(seed);
        var x = new double[groups * count][4];
        var y = new double[x.length];
        var ids = new long[x.length];
        for (int group = 0; group < groups; group++) {
            int extendedAxis = external ? group % 4 : -1;
            double setting = coordinate(random, 3, extendedAxis);
            for (int step = 0; step < count; step += noise ? 2 : 1) {
                int i = group * count + step;
                for (int axis = 0; axis < 3; axis++) x[i][axis] = coordinate(random, axis, extendedAxis);
                x[i][3] = setting;
                double truth = law.response().applyAsDouble(x[i]);
                y[i] = noise ? truth - 0.035 : truth;
                ids[i] = group;
                if (noise) {
                    x[i + 1] = x[i].clone();
                    y[i + 1] = truth + 0.035;
                    ids[i + 1] = group;
                }
            }
        }
        return new Data(x, y, ids);
    }

    private static double coordinate(SplittableRandom random, int axis, int extendedAxis) {
        double scale = axis == 0 ? 3.0 : 1.3;
        if (axis == extendedAxis) {
            return scale * (random.nextBoolean() ? 1 : -1) * random.nextDouble(1.25, 1.55);
        }
        return scale * random.nextDouble(-1.0, 1.0);
    }
}
