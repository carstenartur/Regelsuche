package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

/** Preselected transfer laws on independently generated measurement series, including coupled controls. */
class ScientificCompositionTransferTest {
    private static final int ROWS_PER_SERIES = 32;

    private record Law(String name, ToDoubleFunction<double[]> response) {}
    private record Series(double[][] inputs, long[] ids) {}
    private record Fit(Law law, EquationSearchResult result) {}

    private static final List<Law> LAWS = List.of(
            new Law("sine-plus-saturation", x -> 1.35 * Math.sin(1.7 * x[0]) + 0.62 * Math.tanh(x[2])),
            new Law("quadratic-times-exponential", x -> (0.7 + 0.16 * x[0] * x[0]) * Math.exp(-0.8 * x[1])),
            new Law("affine-over-quadratic", x -> (1.2 + 0.65 * x[0]) / (2.4 + 0.13 * x[1] * x[1])),
            new Law("factored-three-variable", x -> (Math.sin(x[0]) + 0.6 * x[1]) * (1 + 0.2 * x[2])),
            new Law("square-plus-shifted-sine", x -> x[0] * x[0] + Math.sin(x[1] + x[2])),
            new Law("coupled-oscillations", x -> Math.sin(x[0] * x[1]) + 0.4 * Math.cos(x[1] * x[2])),
            new Law("linear-contrast", x -> 1.8 * x[0] - 0.72 * x[2]),
            new Law("coupled-phase", x -> 0.9 * Math.cos(x[0] * x[1] + 0.3 * x[2] * x[2])));

    @Test
    void comparesLawsOnNewSeriesAfterAllFits(TestReporter reporter) {
        var fits = new ArrayList<Fit>();
        for (int index = 0; index < LAWS.size(); index++) {
            Law law = LAWS.get(index);
            Series train = sample(18, 71003L + index * 71L, false);
            double[] observed = Arrays.stream(train.inputs()).mapToDouble(law.response()).toArray();
            var result = RegelsucheDiscovery.discoverEquations(train.inputs(), observed, train.ids());
            assertEquals(observed.length,
                    result.fitRows() + result.interiorValidationRows() + result.edgeValidationRows());
            fits.add(new Fit(law, result));
        }
        for (int index = 0; index < fits.size(); index++) {
            Fit fit = fits.get(index);
            double[][] interior = sample(8, 81283L + index * 73L, false).inputs();
            double[][] exterior = sample(8, 93523L + index * 79L, true).inputs();
            var previous = ScientificCompositionBenchmarkTest.previousFamilies(fit.result());
            double previousWorst = worstError(fit.law(), previous.best().orElseThrow().model(), interior, exterior);
            double previousRelativeWorst = worstError(fit.law(), previous.relativeErrorSelection().orElseThrow().model(),
                    interior, exterior);
            EquationModel best = fit.result().best().orElseThrow().model();
            EquationModel relative = fit.result().relativeErrorSelection().orElseThrow().model();
            double ordinaryWorst = worstError(fit.law(), best, interior, exterior);
            double relativeWorst = worstError(fit.law(), relative, interior, exterior);
            boolean available = fit.result().ranked().stream().anyMatch(candidate ->
                    worstError(fit.law(), candidate.model(), interior, exterior) <= 0.10);
            reporter.publishEntry(fit.law().name(), "previousWorst=" + previousWorst
                    + ", previousRelativeWorst=" + previousRelativeWorst + ", expandedWorst=" + ordinaryWorst
                    + ", expandedRelativeWorst=" + relativeWorst + ", anyPass=" + available + ", defaultFamily=" + best.family()
                    + ", relativeFamily=" + relative.family());
            if (fit.law().name().equals("linear-contrast") || fit.law().name().equals("square-plus-shifted-sine")) {
                assertTrue(ordinaryWorst <= 0.10 && relativeWorst <= 0.10, fit.law().name());
            }
        }
    }

    private static Series sample(int groups, long seed, boolean exterior) {
        var random = new SplittableRandom(seed);
        double[][] inputs = new double[groups * ROWS_PER_SERIES][3];
        long[] ids = new long[inputs.length];
        for (int series = 0; series < groups; series++) {
            int extended = exterior ? series % 3 : -1;
            double setting = coordinate(random, extended == 2);
            for (int step = 0; step < ROWS_PER_SERIES; step++) {
                int row = series * ROWS_PER_SERIES + step;
                inputs[row][0] = coordinate(random, extended == 0);
                inputs[row][1] = coordinate(random, extended == 1);
                inputs[row][2] = setting;
                ids[row] = series;
            }
        }
        return new Series(inputs, ids);
    }

    private static double coordinate(SplittableRandom random, boolean exterior) {
        if (!exterior) return random.nextDouble(-1.2, 1.2);
        return (random.nextBoolean() ? 1 : -1) * random.nextDouble(1.55, 2.0);
    }

    private static double worstError(Law law, EquationModel model, double[][]... panels) {
        double worst = 0;
        for (double[][] panel : panels) {
            for (double[] row : panel) {
                double expected = law.response().applyAsDouble(row);
                double predicted = model.predict(row);
                if (!Double.isFinite(predicted)) return Double.POSITIVE_INFINITY;
                if (expected == predicted) continue;
                if (expected == 0) return Double.POSITIVE_INFINITY;
                worst = Math.max(worst, Math.abs((predicted - expected) / expected));
            }
        }
        return worst;
    }
}
