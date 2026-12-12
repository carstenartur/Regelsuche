package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Frozen paired development panel; external labels are used only after each search has returned. */
class DynamicSparseEquationStudyTest {
    private enum Family {
        AFFINE, ADDITIVE_UNARY, SIGNED_PRODUCT, EXP_ADDITIVE, RATIONAL_MIX,
        SHIFTED_ROOT, OSCILLATORY, PIECEWISE, NOISE;

        double value(double[] x) {
            return switch (this) {
                case AFFINE -> .3 + 1.2 * x[0] - .4 * x[1];
                case ADDITIVE_UNARY -> .3 + 2 * Math.sin(x[0]) - .7 * Math.cos(x[1]);
                case SIGNED_PRODUCT -> -3 * Math.pow(x[0], 1.25) * Math.pow(x[1], -.75);
                case EXP_ADDITIVE -> Math.exp(.8 * Math.sin(x[0]) + .7 * Math.cos(x[1]));
                case RATIONAL_MIX -> (.4 + Math.sin(x[0])) / (1.3 + x[1] * x[1]);
                case SHIFTED_ROOT -> Math.sqrt(.6 + x[0] + x[1]) + .3 * Math.cos(x[0]);
                case OSCILLATORY -> Math.sin(6 * x[0] + .2) * Math.cos(3 * x[1]);
                case PIECEWISE -> (x[0] < 1 ? -.4 + .8 * x[0] : .6 - .2 * x[0]) + .3 * x[1];
                case NOISE -> throw new IllegalStateException("independent noise needs a random source");
            };
        }
    }

    private enum Arm {
        NATIVE, BIDIRECTIONAL, FIXED_DICTIONARY, DYNAMIC_DICTIONARY,
        FAIR_BIDIRECTIONAL_DYNAMIC, INTERACTIVE_BIDIRECTIONAL_DYNAMIC, INTERACTIVE_DYNAMIC_BIDIRECTIONAL;

        List<EquationCandidateProvider> providers() {
            var dynamic = new DynamicSparseEquationCandidates(new DynamicSparseEquationCandidates.Limits(
                    96, 256, 4, this == FIXED_DICTIONARY ? 0 : 2, 24, 2_000_000, 20_000_000));
            var bidirectional = new BidirectionalEquationCandidates();
            return switch (this) {
                case NATIVE -> List.of();
                case BIDIRECTIONAL -> List.of(bidirectional);
                case FIXED_DICTIONARY, DYNAMIC_DICTIONARY -> List.of(dynamic);
                case FAIR_BIDIRECTIONAL_DYNAMIC, INTERACTIVE_BIDIRECTIONAL_DYNAMIC -> List.of(bidirectional, dynamic);
                case INTERACTIVE_DYNAMIC_BIDIRECTIONAL -> List.of(dynamic, bidirectional);
            };
        }

        EquationCandidateWorkBudget budget() {
            var allocation = switch (this) {
                case INTERACTIVE_BIDIRECTIONAL_DYNAMIC, INTERACTIVE_DYNAMIC_BIDIRECTIONAL -> EquationCandidateBudget.Allocation.INTERACTIVE;
                default -> EquationCandidateBudget.Allocation.FAIR;
            };
            return new EquationCandidateBudget(32, 255, 18, 24, 4, 4_000_000, 16, 0, 29_221,
                    allocation).withGenerationEvaluations(2_000_000);
        }
    }

    private record Data(double[][] x, double[] y) {}
    private record Score(double interpolation, double extrapolation) {
        double maximum() { return Math.max(interpolation, extrapolation); }
        boolean exactNumeric() { return maximum() <= 1e-10; }
    }

    @Test void pairedFrozenDictionaryAndInteractionComparison() throws IOException {
        var rows = new ArrayList<String>();
        rows.add("family\tseed\tnoise\tarm\tselected_exact_numeric\tselected_1percent\tinterpolation_nmse"
                + "\textrapolation_nmse\toracle_nmse\tmodels\tfitting_nodes\tgeneration_nodes\tdictionary_linear_work"
                + "\tdictionary_columns\tdictionary_rounds\tcandidates\tvalidation_predictions\tseconds\tformula");
        for (var family : Family.values()) {
            for (long seed : new long[]{39_017, 87_121}) {
                for (double noise : new double[]{0, .02}) run(family, seed, noise, rows);
            }
        }
        assertEquals(253, rows.size());
        String output = System.getProperty("regelsuche.dynamic.study.output");
        if (output != null) Files.write(Path.of(output), rows, StandardCharsets.UTF_8);
        rows.forEach(System.out::println);
    }

    private static void run(Family family, long seed, double noise, List<String> rows) {
        var training = data(family, 96, seed, .5, 1.5, noise);
        var interpolation = data(family, 128, seed + 100_003, .5, 1.5, 0);
        var extrapolation = data(family, 128, seed + 200_003, 1.6, 2, 0);
        for (var arm : Arm.values()) {
            var budget = arm.budget();
            long start = System.nanoTime();
            var run = ScientificEquationSearch.discoverWithEvidence(training.x(), training.y(),
                    referenceOptions(), arm.providers(), budget);
            double seconds = (System.nanoTime() - start) / 1e9;
            // Freeze the library's validation winner before reading external predictions.
            var chosen = run.result().best();
            var selected = chosen.map(candidate -> score(candidate.model(), interpolation, extrapolation))
                    .orElse(new Score(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY));
            double oracle = run.result().ranked().stream().mapToDouble(candidate ->
                    score(candidate.model(), interpolation, extrapolation).maximum()).min().orElse(Double.POSITIVE_INFINITY);
            if (family == Family.NOISE) assertFalse(selected.exactNumeric());
            if (family == Family.AFFINE && noise == 0) assertTrue(selected.exactNumeric(), arm.name());
            var work = run.evidence().optionalWork();
            long fitting = work.map(EquationSearchEvidence.Work::fittingEvaluations).orElse(0L);
            long generation = work.map(EquationSearchEvidence.Work::generationEvaluations).orElse(0L);
            assertTrue(fitting <= budget.fitting().maxEvaluations());
            assertTrue(generation <= budget.maxGenerationEvaluations());
            long validation = run.evidence().stages().stream().mapToLong(EquationSearchEvidence.Stage::validationPredictions).sum();
            rows.add(String.format(Locale.ROOT,
                    "%s\t%d\t%.2f\t%s\t%b\t%b\t%.17g\t%.17g\t%.17g\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%.9f\t%s",
                    family, seed, noise, arm, selected.exactNumeric(), selected.maximum() <= .01,
                    selected.interpolation(), selected.extrapolation(), oracle, run.result().ranked().size(), fitting, generation,
                    dictionaryCount(run.evidence(), "linearWork"), dictionaryCount(run.evidence(), "columns"),
                    dictionaryCount(run.evidence(), "rounds"), work.map(EquationSearchEvidence.Work::candidates).orElse(0),
                    validation, seconds, chosen.map(candidate -> candidate.model().expression()).orElse("ABSTAIN")));
        }
    }

    private static long dictionaryCount(EquationSearchEvidence evidence, String key) {
        return evidence.generations().stream().filter(generation -> generation.provider().equals("dynamic_sparse"))
                .mapToLong(generation -> generation.counters().getOrDefault(key, 0L)).sum();
    }

    private static EquationSearchOptions referenceOptions() {
        return EquationSearchOptions.broadSearch().withJointCoordinatePairs().withRecombinedResponses()
                .withExpandedCoordinateLaws().withProjectedCoordinateLaws().withShortDecimalCoefficients()
                .withNestedCoordinateLaws().withInnerCoordinateCoefficients().withSharedSubexpressions()
                .withTranslatedResponses();
    }

    private static Data data(Family family, int count, long seed, double low, double high, double noise) {
        var random = new Random(seed);
        var residual = new Random(seed + 401_537);
        var x = new double[count][2];
        var y = new double[count];
        double meanSquare = 0;
        for (int row = 0; row < count; row++) {
            for (int column = 0; column < 2; column++) x[row][column] = low + (high - low) * random.nextDouble();
            y[row] = family == Family.NOISE ? residual.nextGaussian() : family.value(x[row]);
            meanSquare += y[row] * y[row] / count;
        }
        double deviation = noise * Math.sqrt(meanSquare);
        for (int row = 0; row < count; row++) y[row] += deviation * residual.nextGaussian();
        return new Data(x, y);
    }

    private static Score score(EquationModel model, Data interpolation, Data extrapolation) {
        return new Score(error(model, interpolation), error(model, extrapolation));
    }

    private static double error(EquationModel model, Data data) {
        var predicted = new double[data.y().length];
        for (int row = 0; row < predicted.length; row++) {
            predicted[row] = model.predict(data.x()[row]);
            if (!Double.isFinite(predicted[row])) return Double.POSITIVE_INFINITY;
        }
        return BidirectionalEquationRun.normalizedError(predicted, data.y());
    }
}
