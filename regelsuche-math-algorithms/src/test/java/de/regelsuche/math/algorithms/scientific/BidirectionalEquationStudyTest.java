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

/** Fixed targeted capability comparison; external outcomes never enter discovery or fitting. */
class BidirectionalEquationStudyTest {
    private enum Family {
        EXP_ROOT_DIVIDE, LOG_ROOT_SHIFT, ROOT_COS_DIVIDE, EXP_RATIO_SHIFT, SINE_ROOT_RATIO,
        LOG_PRODUCT, NEGATIVE_ROOT_EXP, RECIPROCAL_SINE, EXP_SINE_SHIFT, ROOT_LOG_PRODUCT,
        AFFINE, NOISE;

        double value(double[] x) {
            return switch (this) {
                case EXP_ROOT_DIVIDE -> Math.exp(.3 + 1.4 * Math.sqrt(x[0] + x[1])) / x[2];
                case LOG_ROOT_SHIFT -> Math.log(.4 + 1.1 * Math.sqrt(x[0])) + Math.sin(x[1]);
                case ROOT_COS_DIVIDE -> Math.sqrt(2 + .7 * Math.cos(x[0])) / x[1];
                case EXP_RATIO_SHIFT -> Math.exp(.2 + .6 * x[0] / x[1]) + x[2];
                case SINE_ROOT_RATIO -> Math.sin(x[0]) / (1.2 + .8 * Math.sqrt(x[1]));
                case LOG_PRODUCT -> Math.log(.7 + 1.2 * x[0] * x[1]) * x[2];
                case NEGATIVE_ROOT_EXP -> -Math.sqrt(1.7 + .3 * Math.exp(x[0])) / x[1];
                case RECIPROCAL_SINE -> 1 / (1.3 + .8 * Math.sin(x[0])) / x[1];
                case EXP_SINE_SHIFT -> Math.exp(.4 + .9 * Math.sin(x[0])) + x[1];
                case ROOT_LOG_PRODUCT -> Math.sqrt(1.2 + .6 * Math.log(x[0])) * x[1];
                case AFFINE -> .3 + 1.2 * x[0] - .4 * x[1] + .8 * x[2];
                case NOISE -> throw new IllegalStateException("noise needs independent observations");
            };
        }
    }

    private record Data(double[][] x, double[] y) {}
    private record Score(double interpolation, double extrapolation) {
        boolean recovered() { return interpolation <= 1e-10 && extrapolation <= 1e-10; }
        double maximum() { return Math.max(interpolation, extrapolation); }
    }

    @Test void pairedCapabilityComparison() throws IOException {
        var rows = new ArrayList<String>();
        rows.add("family\tseed\tarm\tselected\toracle\tinterpolation_nmse\textrapolation_nmse\toracle_nmse"
                + "\tmodels\tpreprocessing_units\tforward_terms\tbackward_terms\tseconds\tformula");
        for (var family : Family.values()) {
            for (long seed : new long[]{19071, 39043}) run(family, seed, rows);
        }
        assertEquals(73, rows.size());
        String output = System.getProperty("regelsuche.hybrid.study.output");
        if (output != null) Files.write(Path.of(output), rows, StandardCharsets.UTF_8);
        rows.forEach(System.out::println);
    }

    private static void run(Family family, long seed, List<String> rows) {
        var training = data(family, 144, seed, .5, 1.5);
        var interpolation = data(family, 128, seed + 100_003, .5, 1.5);
        var extrapolation = data(family, 128, seed + 200_003, 1.55, 1.95);
        var options = referenceOptions();
        var budget = EquationCandidateBudget.standard();
        for (String arm : List.of("native", "forward", "bidirectional")) {
            var limits = BidirectionalEquationCandidates.Limits.standard();
            if (arm.equals("forward")) limits = new BidirectionalEquationCandidates.Limits(limits.maxRows(),
                    limits.maxForward(), limits.maxBackward(), 0, limits.maxMatches(), limits.maxProposals(), limits.maxEvaluations());
            var provider = new BidirectionalEquationCandidates(limits);
            List<EquationCandidateProvider> providers = arm.equals("native") ? List.of() : List.of(provider);
            long start = System.nanoTime();
            var result = ScientificEquationSearch.discoverWithOptions(training.x, training.y, options, providers, budget);
            double seconds = (System.nanoTime() - start) / 1e9;
            var chosen = result.best();
            var selected = chosen.map(c -> score(c.model(), interpolation, extrapolation))
                    .orElse(new Score(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY));
            double oracle = result.ranked().stream().mapToDouble(c -> score(c.model(), interpolation, extrapolation).maximum())
                    .min().orElse(Double.POSITIVE_INFINITY);
            if (family == Family.NOISE) assertFalse(selected.recovered());
            if (family == Family.AFFINE) assertTrue(selected.recovered(), arm);
            var d = provider.diagnostics();
            rows.add(String.format(Locale.ROOT, "%s\t%d\t%s\t%b\t%b\t%.17g\t%.17g\t%.17g\t%d\t%d\t%d\t%d\t%.9f\t%s",
                    family, seed, arm, selected.recovered(), oracle <= 1e-10, selected.interpolation,
                    selected.extrapolation, oracle, result.ranked().size(), d.evaluationUnits(), d.forwardTerms(),
                    d.backwardTerms(), seconds, chosen.map(c -> c.model().expression()).orElse("ABSTAIN")));
        }
    }

    private static EquationSearchOptions referenceOptions() {
        return EquationSearchOptions.broadSearch().withJointCoordinatePairs().withRecombinedResponses()
                .withExpandedCoordinateLaws().withProjectedCoordinateLaws().withShortDecimalCoefficients()
                .withNestedCoordinateLaws().withInnerCoordinateCoefficients().withSharedSubexpressions()
                .withTranslatedResponses();
    }

    private static Data data(Family family, int count, long seed, double low, double high) {
        var random = new Random(seed);
        var noise = new Random(seed + 401_537);
        var x = new double[count][3];
        var y = new double[count];
        for (int i = 0; i < count; i++) {
            for (int j = 0; j < 3; j++) x[i][j] = low + (high - low) * random.nextDouble();
            y[i] = family == Family.NOISE ? noise.nextGaussian() : family.value(x[i]);
        }
        return new Data(x, y);
    }

    private static Score score(EquationModel model, Data interpolation, Data extrapolation) {
        return new Score(error(model, interpolation), error(model, extrapolation));
    }

    private static double error(EquationModel model, Data data) {
        var predicted = new double[data.y.length];
        for (int i = 0; i < predicted.length; i++) {
            predicted[i] = model.predict(data.x[i]);
            if (!Double.isFinite(predicted[i])) return Double.POSITIVE_INFINITY;
        }
        return BidirectionalEquationRun.normalizedError(predicted, data.y);
    }
}
