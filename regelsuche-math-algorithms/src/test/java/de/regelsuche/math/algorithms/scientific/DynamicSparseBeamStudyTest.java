package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

/** Prospective correlated-support comparison, separate from the retained first dictionary panel. */
class DynamicSparseBeamStudyTest {
    private enum Family {
        CORRELATED_AFFINE, MASKED_AFFINE, CORRELATED_UNARY_SUM, MASKED_PRODUCT, COMPOSED_EXP, SHIFTED_FREQUENCY;

        double[] input(double u, double v, double w) {
            return switch (this) {
                case CORRELATED_AFFINE, CORRELATED_UNARY_SUM -> new double[]{u, .92 * u + .15 * v, w};
                case MASKED_AFFINE -> new double[]{u, v, u + .2 * v + .08 * w};
                case MASKED_PRODUCT -> new double[]{Math.exp(.6 * u), Math.exp(.6 * v), Math.exp(.48 * u + .12 * v + .03 * w)};
                default -> new double[]{u, v, w};
            };
        }

        double target(double[] x) {
            return switch (this) {
                case CORRELATED_AFFINE -> .7 + 2 * x[0] - 1.6 * x[1];
                case MASKED_AFFINE -> .4 + x[0] + .3 * x[1];
                case CORRELATED_UNARY_SUM -> .2 + Math.sin(x[0]) - .7 * Math.sin(x[1]);
                case MASKED_PRODUCT -> 1.3 * Math.pow(x[0], .8) * Math.pow(x[1], .2);
                case COMPOSED_EXP -> Math.exp(.3 * Math.sin(x[0]) + .4 * Math.cos(x[1]));
                case SHIFTED_FREQUENCY -> Math.sin(4.7 * x[0] + .35) * Math.cos(3.2 * x[1] - .2);
            };
        }
    }

    private enum Arm { NATIVE, GREEDY, MARGINAL_QR, BEAM }
    private record Data(double[][] x, double[] y) {}

    private static final class Capture implements EquationCandidateProvider {
        private final DynamicSparseEquationCandidates delegate;
        private final List<EquationCandidateFeedback> feedback = new ArrayList<>();
        private List<ScientificFormula> proposals = List.of();
        Capture(int rounds, Arm arm) {
            var limits = new DynamicSparseEquationCandidates.Limits(96, 256, 2, rounds, 24, 2_000_000, 20_000_000);
            if (arm == Arm.MARGINAL_QR) limits = limits.withBeam(1, 8);
            if (arm == Arm.BEAM) limits = limits.withBeam(4, 8);
            delegate = new DynamicSparseEquationCandidates(limits);
        }
        @Override public String id() { return delegate.id(); }
        @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return delegate.propose(context); }
        @Override public Generation generate(EquationCandidateContext context, long assigned) {
            var generation = delegate.generate(context, assigned);
            proposals = generation.proposals();
            return generation;
        }
        @Override public void observe(EquationCandidateFeedback value) { feedback.add(value); }
    }

    @Test void frozenCorrelationAndMaskingComparison() throws IOException {
        var rows = new ArrayList<String>();
        rows.add("family\tseed\tnoise\tgrowth_rounds\tarm\traw_best_nmse\tfit_best_nmse\tprovider_best_nmse"
                + "\tall_best_nmse\tselected_nmse\tproposals\tfit_attempts\tfit_models\tretained_provider_models"
                + "\tfitting_nodes\tgeneration_nodes\tlinear_work\tqr_fits\tseconds\tselected_formula");
        for (var family : Family.values()) {
            for (long seed : new long[]{111_791, 177_127}) {
                for (double noise : new double[]{0, .02}) {
                    for (int rounds : new int[]{0, 2}) run(family, seed, noise, rounds, rows);
                }
            }
        }
        assertEquals(193, rows.size());
        String output = System.getProperty("regelsuche.dynamic.beam.output");
        if (output != null) Files.write(Path.of(output), rows, StandardCharsets.UTF_8);
        rows.forEach(System.out::println);
    }

    private static void run(Family family, long seed, double noise, int rounds, List<String> rows) {
        var training = data(family, 96, seed, -1.2, 1.2, noise);
        var interpolation = data(family, 128, seed + 100_003, -1.2, 1.2, 0);
        var extrapolation = data(family, 128, seed + 200_003, 1.4, 1.9, 0);
        for (var arm : Arm.values()) {
            var capture = new Capture(rounds, arm);
            var budget = new EquationCandidateBudget(32, 255, 18, 24, 4, 4_000_000, 16, 0, 29_221,
                    EquationCandidateBudget.Allocation.FAIR).withGenerationEvaluations(2_000_000);
            long start = System.nanoTime();
            var run = ScientificEquationSearch.discoverWithEvidence(training.x(), training.y(), referenceOptions(),
                    arm == Arm.NATIVE ? List.of() : List.of(capture), budget);
            double seconds = (System.nanoTime() - start) / 1e9;
            var selected = run.result().best().map(RankedEquation::model);
            // Freeze the library selection before consulting any external labels or intermediate oracle scores.
            double chosen = selected.map(model -> error(model::predict, interpolation, extrapolation)).orElse(Double.POSITIVE_INFINITY);
            double raw = capture.proposals.stream().mapToDouble(formula -> error(formula, interpolation, extrapolation))
                    .min().orElse(Double.POSITIVE_INFINITY);
            var fitted = capture.feedback.stream().flatMap(feedback -> feedback.fit().model().stream()).toList();
            var retained = run.result().ranked().stream().map(RankedEquation::model)
                    .filter(model -> model.family().equals("provider_dynamic_sparse")).toList();
            var work = run.evidence().optionalWork();
            long fitting = work.map(EquationSearchEvidence.Work::fittingEvaluations).orElse(0L);
            long generation = work.map(EquationSearchEvidence.Work::generationEvaluations).orElse(0L);
            long linear = count(run.evidence(), "linearWork");
            assertTrue(fitting <= budget.fitting().maxEvaluations());
            assertTrue(generation <= budget.maxGenerationEvaluations());
            assertTrue(linear <= 20_000_000);
            rows.add(String.format(Locale.ROOT,
                    "%s\t%d\t%.2f\t%d\t%s\t%.17g\t%.17g\t%.17g\t%.17g\t%.17g\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%.9f\t%s",
                    family, seed, noise, rounds, arm, raw, models(fitted, interpolation, extrapolation),
                    models(retained, interpolation, extrapolation), models(run.result().ranked().stream().map(RankedEquation::model).toList(), interpolation, extrapolation),
                    chosen, capture.proposals.size(), capture.feedback.size(), fitted.size(), retained.size(), fitting, generation, linear,
                    count(run.evidence(), "qrFits"), seconds, selected.map(EquationModel::expression).orElse("ABSTAIN")));
        }
    }

    private static long count(EquationSearchEvidence evidence, String key) {
        return evidence.generations().stream().mapToLong(generation -> generation.counters().getOrDefault(key, 0L)).sum();
    }

    private static double models(List<EquationModel> models, Data interpolation, Data extrapolation) {
        return models.stream().mapToDouble(model -> error(model::predict, interpolation, extrapolation)).min().orElse(Double.POSITIVE_INFINITY);
    }

    private static double error(ToDoubleFunction<double[]> function, Data interpolation, Data extrapolation) {
        return Math.max(error(function, interpolation), error(function, extrapolation));
    }

    private static double error(ToDoubleFunction<double[]> function, Data data) {
        var values = new double[data.y().length];
        for (int row = 0; row < values.length; row++) {
            values[row] = function.applyAsDouble(data.x()[row]);
            if (!Double.isFinite(values[row])) return Double.POSITIVE_INFINITY;
        }
        return BidirectionalEquationRun.normalizedError(values, data.y());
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
        var x = new double[count][];
        var y = new double[count];
        double meanSquare = 0;
        for (int row = 0; row < count; row++) {
            double u = low + (high - low) * random.nextDouble();
            double v = low + (high - low) * random.nextDouble();
            double w = low + (high - low) * random.nextDouble();
            x[row] = family.input(u, v, w);
            y[row] = family.target(x[row]);
            meanSquare += y[row] * y[row] / count;
        }
        double deviation = noise * Math.sqrt(meanSquare);
        for (int row = 0; row < count; row++) y[row] += deviation * residual.nextGaussian();
        return new Data(x, y);
    }
}
