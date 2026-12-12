package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

/** Post-panel diagnosis of actual proposal, common-fit, validation-pool and selected-model stages. */
class DynamicSparsePipelineDiagnosisTest {
    private record Data(double[][] x, double[] y) {}
    private record Score(double error, String expression) {}

    private static final class Capture implements EquationCandidateProvider {
        private final DynamicSparseEquationCandidates delegate;
        private final List<EquationCandidateFeedback> feedback = new ArrayList<>();
        private List<ScientificFormula> proposals = List.of();
        Capture(int rounds) {
            delegate = new DynamicSparseEquationCandidates(new DynamicSparseEquationCandidates.Limits(
                    96, 256, 4, rounds, 24, 2_000_000, 20_000_000));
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

    @Test void recordPipelineStagesWithoutChangingTheFrozenSearch() throws IOException {
        var rows = new ArrayList<String>();
        rows.add("family\tseed\tnoise\tgrowth_rounds\tproposals\tcommon_fit_attempts\tcommon_fit_models\tretained_provider_models"
                + "\traw_best_nmse\tfit_best_nmse\tretained_best_nmse\tall_retained_best_nmse\tselected_nmse"
                + "\tselected_family\tfit_statuses\traw_best_formula\tfit_best_formula\tretained_best_formula\tselected_formula");
        for (String family : List.of("AFFINE", "ADDITIVE_UNARY", "SIGNED_PRODUCT", "EXP_ADDITIVE", "RATIONAL_MIX",
                "SHIFTED_ROOT", "OSCILLATORY", "PIECEWISE", "NOISE")) {
            for (long seed : new long[]{39_017, 87_121}) {
                for (double noise : new double[]{0, .02}) {
                    for (int rounds : new int[]{0, 2}) run(family, seed, noise, rounds, rows);
                }
            }
        }
        String output = System.getProperty("regelsuche.dynamic.diagnosis.output");
        if (output != null) Files.write(Path.of(output), rows, StandardCharsets.UTF_8);
        rows.forEach(System.out::println);
    }

    private static void run(String family, long seed, double noise, int rounds, List<String> rows) {
        var training = data(family, 96, seed, .5, 1.5, noise);
        var interpolation = data(family, 128, seed + 100_003, .5, 1.5, 0);
        var extrapolation = data(family, 128, seed + 200_003, 1.6, 2, 0);
        var capture = new Capture(rounds);
        var budget = new EquationCandidateBudget(32, 255, 18, 24, 4, 4_000_000, 16, 0, 29_221,
                EquationCandidateBudget.Allocation.FAIR).withGenerationEvaluations(2_000_000);
        var run = ScientificEquationSearch.discoverWithEvidence(training.x(), training.y(), referenceOptions(), List.of(capture), budget);
        // All scoring below happens after generation, fitting and the library's selection have completed.
        var raw = minimum(capture.proposals.stream().map(formula -> score(formula, formula.expression(), interpolation, extrapolation)).toList());
        var fitted = capture.feedback.stream().flatMap(feedback -> feedback.fit().model().stream()).toList();
        var fit = models(fitted, interpolation, extrapolation);
        var retained = run.result().ranked().stream().map(RankedEquation::model)
                .filter(model -> model.family().equals("provider_dynamic_sparse")).toList();
        var keep = models(retained, interpolation, extrapolation);
        var all = models(run.result().ranked().stream().map(RankedEquation::model).toList(), interpolation, extrapolation);
        var selected = run.result().best().map(RankedEquation::model);
        var chosen = selected.map(model -> score(model::predict, model.expression(), interpolation, extrapolation))
                .orElse(new Score(Double.POSITIVE_INFINITY, "ABSTAIN"));
        var statuses = new TreeMap<String, Long>();
        capture.feedback.forEach(feedback -> statuses.merge(feedback.fit().status().name(), 1L, Long::sum));
        assertTrue(capture.feedback.size() <= capture.proposals.size());
        assertTrue(run.evidence().optionalWork().orElseThrow().fittingEvaluations() <= budget.fitting().maxEvaluations());
        rows.add(String.format(Locale.ROOT,
                "%s\t%d\t%.2f\t%d\t%d\t%d\t%d\t%d\t%.17g\t%.17g\t%.17g\t%.17g\t%.17g\t%s\t%s\t%s\t%s\t%s\t%s",
                family, seed, noise, rounds, capture.proposals.size(), capture.feedback.size(), fitted.size(), retained.size(),
                raw.error(), fit.error(), keep.error(), all.error(), chosen.error(), selected.map(EquationModel::family).orElse("ABSTAIN"),
                statuses, raw.expression(), fit.expression(), keep.expression(), chosen.expression()));
    }

    private static Score models(List<EquationModel> models, Data interpolation, Data extrapolation) {
        return minimum(models.stream().map(model -> score(model::predict, model.expression(), interpolation, extrapolation)).toList());
    }

    private static Score minimum(List<Score> scores) {
        return scores.stream().min(Comparator.comparingDouble(Score::error).thenComparing(Score::expression))
                .orElse(new Score(Double.POSITIVE_INFINITY, "NONE"));
    }

    private static Score score(ToDoubleFunction<double[]> function, String expression, Data interpolation, Data extrapolation) {
        return new Score(Math.max(error(function, interpolation), error(function, extrapolation)), expression);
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

    // Kept separate from the frozen panel source; parameters reproduce that protocol exactly.
    private static Data data(String family, int count, long seed, double low, double high, double noise) {
        var random = new Random(seed);
        var residual = new Random(seed + 401_537);
        var x = new double[count][2];
        var y = new double[count];
        double meanSquare = 0;
        for (int row = 0; row < count; row++) {
            for (int column = 0; column < 2; column++) x[row][column] = low + (high - low) * random.nextDouble();
            y[row] = family.equals("NOISE") ? residual.nextGaussian() : value(family, x[row]);
            meanSquare += y[row] * y[row] / count;
        }
        double deviation = noise * Math.sqrt(meanSquare);
        for (int row = 0; row < count; row++) y[row] += deviation * residual.nextGaussian();
        return new Data(x, y);
    }

    private static double value(String family, double[] x) {
        return switch (family) {
            case "AFFINE" -> .3 + 1.2 * x[0] - .4 * x[1];
            case "ADDITIVE_UNARY" -> .3 + 2 * Math.sin(x[0]) - .7 * Math.cos(x[1]);
            case "SIGNED_PRODUCT" -> -3 * Math.pow(x[0], 1.25) * Math.pow(x[1], -.75);
            case "EXP_ADDITIVE" -> Math.exp(.8 * Math.sin(x[0]) + .7 * Math.cos(x[1]));
            case "RATIONAL_MIX" -> (.4 + Math.sin(x[0])) / (1.3 + x[1] * x[1]);
            case "SHIFTED_ROOT" -> Math.sqrt(.6 + x[0] + x[1]) + .3 * Math.cos(x[0]);
            case "OSCILLATORY" -> Math.sin(6 * x[0] + .2) * Math.cos(3 * x[1]);
            case "PIECEWISE" -> (x[0] < 1 ? -.4 + .8 * x[0] : .6 - .2 * x[0]) + .3 * x[1];
            default -> throw new IllegalArgumentException("unknown diagnostic family");
        };
    }
}
