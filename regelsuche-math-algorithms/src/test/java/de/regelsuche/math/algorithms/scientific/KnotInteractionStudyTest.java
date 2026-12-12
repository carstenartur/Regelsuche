package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Constructed train/validation study; true formulas never enter candidate discovery. */
@EnabledIfSystemProperty(named = "capability.interaction.study", matches = "true")
class KnotInteractionStudyTest {
    private static final EquationCandidateBudget BUDGET = new EquationCandidateBudget(
            768, 127, 24, 24, 30, 20_000_000, 32, 6, 4721, EquationCandidateBudget.Allocation.FAIR);
    private static final String[] FAMILIES = {"positive_product", "absolute_product", "affine_knot",
        "opposite_products", "additive_knots", "single_knot", "affine", "quadratic", "gaussian_pulse",
        "product_oscillation", "noise", "three_axis_product"};
    private record Sample(int family, double[][] trainX, double[] trainY, double[][] innerX, double[] innerY,
                          double[][] outerX, double[] outerY) {}
    private record Score(double inner, double outer, int nonfinite) {
        double maximum() { return Math.max(inner, outer); }
    }

    @Test void compareFrozenFamiliesAtEqualPreprocessingAndCommonCaps() throws IOException {
        boolean confirmation = System.getProperty("capability.interaction.phase", "development").equals("confirmation");
        long[] seeds = confirmation ? new long[]{71603, 71669} : new long[]{71403, 71471};
        var lines = new ArrayList<String>();
        lines.add("family\tseed\tnoise\tarm\tselected_inner\tselected_outer\toracle\tnonfinite\tcandidates"
                + "\tcommon_nodes\tadditive_work\tinteraction_work\tadditive_qr\tinteraction_qr\tscreened_products"
                + "\tadditive_termination\tinteraction_termination\tcomplexity\tparameters\twall_nanos\texpression");
        for (int family = 0; family < FAMILIES.length; family++) {
            for (long seed : seeds) for (double noise : new double[]{0, .01}) {
                var sample = sample(family, seed, noise);
                lines.add(run(sample, seed, noise, false));
                lines.add(run(sample, seed, noise, true));
            }
        }
        Path output = Path.of(System.getProperty("capability.interaction.output", "target/knot-interaction-study.tsv"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.write(output, lines, StandardCharsets.UTF_8);
        assertEquals(97, lines.size());
    }

    private static String run(Sample sample, long seed, double noise, boolean added) {
        var additiveRuns = new ArrayList<AdditiveKnotCandidates.Result>();
        var interactionRuns = new ArrayList<KnotInteractionCandidates.Result>();
        EquationCandidateProvider additive = new EquationCandidateProvider() {
            @Override public String id() { return "additive_knots"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                var result = new AdditiveKnotCandidates(new AdditiveKnotCandidates.Limits(12, 4, 16, added ? 1_000_000 : 2_000_000))
                        .analyze(context);
                additiveRuns.add(result);
                return result.proposals();
            }
        };
        EquationCandidateProvider interactions = new EquationCandidateProvider() {
            @Override public String id() { return "knot_interactions"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                var result = new KnotInteractionCandidates(new KnotInteractionCandidates.Limits(6, 4, 8, 8, 1_000_000)).analyze(context);
                interactionRuns.add(result);
                return result.proposals();
            }
        };
        long start = System.nanoTime();
        var result = ScientificEquationSearch.discoverWithOptions(sample.trainX(), sample.trainY(),
                EquationSearchOptions.broadSearch().withSearchDiagnostics(),
                added ? List.of(additive, interactions) : List.of(additive), BUDGET);
        long elapsed = System.nanoTime() - start;
        var selected = result.best();
        var score = selected.map(r -> score(r.model(), sample)).orElse(new Score(Double.POSITIVE_INFINITY,
                Double.POSITIVE_INFINITY, sample.innerX().length + sample.outerX().length));
        double oracle = result.ranked().stream().mapToDouble(r -> score(r.model(), sample).maximum()).min().orElse(Double.POSITIVE_INFINITY);
        long nodes = result.diagnostics().stages().stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
        var additiveRun = additiveRuns.isEmpty() ? null : additiveRuns.getFirst();
        var interactionRun = interactionRuns.isEmpty() ? null : interactionRuns.getFirst();
        return String.format(Locale.ROOT, "%s\t%d\t%s\t%s\t%.17g\t%.17g\t%.17g\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%d\t%d\t%d\t%s",
                FAMILIES[sample.family()], seed, noise, added ? "additive_and_interactions" : "additive", score.inner(), score.outer(),
                oracle, score.nonfinite(), result.ranked().size(), nodes,
                additiveRun == null ? 0 : additiveRun.preprocessingWork(), interactionRun == null ? 0 : interactionRun.preprocessingWork(),
                additiveRun == null ? 0 : additiveRun.qrFits(), interactionRun == null ? 0 : interactionRun.qrFits(),
                interactionRun == null ? 0 : interactionRun.screenedProducts(),
                additiveRun == null ? "NONE" : additiveRun.termination(), interactionRun == null ? "NONE" : interactionRun.termination(),
                selected.map(r -> r.model().complexity()).orElse(-1), selected.map(r -> r.model().fittedParameterCount()).orElse(-1),
                elapsed, selected.map(r -> r.model().expression()).orElse("EMPTY"));
    }

    private static Sample sample(int family, long seed, double noise) {
        var random = new SplittableRandom(seed + family * 1009L);
        double[] p = {random.nextDouble(-.6, -.2), random.nextDouble(.3, .7), random.nextDouble(1.1, 1.7),
            random.nextDouble(.5, .9)};
        int dimensions = family == 5 ? 1 : family == 4 || family == 11 ? 3 : 2;
        var x = rows(192, dimensions, 1.5, random);
        var y = values(family, p, x, random);
        double sd = Math.sqrt(variance(y) / y.length);
        for (int i = 0; i < y.length; i++) y[i] += noise * sd * gaussian(random);
        var inner = rows(192, dimensions, 1.5, random);
        var outer = rows(192, dimensions, 2.25, random);
        return new Sample(family, x, y, inner, values(family, p, inner, random), outer, values(family, p, outer, random));
    }
    private static double[][] rows(int count, int dimensions, double range, SplittableRandom random) {
        var x = new double[count][dimensions];
        for (var row : x) for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(-range, range);
        return x;
    }
    private static double[] values(int family, double[] p, double[][] x, SplittableRandom random) {
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            double a = x[i][0] - p[0], b = x[i].length > 1 ? x[i][1] - p[1] : 0;
            y[i] = switch (family) {
                case 0 -> .1 + p[2] * Math.max(0, a) * Math.max(0, b);
                case 1 -> .2 + .1 * x[i][0] - .2 * x[i][1] + p[2] * Math.abs(a) * Math.abs(b);
                case 2 -> .3 + p[2] * x[i][0] * Math.abs(b);
                case 3 -> .1 + p[2] * Math.max(0, a) * Math.max(0, b)
                        - p[3] * Math.max(0, -x[i][0] - .2) * Math.max(0, .1 - x[i][1]);
                case 4 -> .2 + .1 * x[i][0] - .2 * x[i][1] + p[2] * Math.abs(a) + 1.4 * Math.abs(b);
                case 5 -> .6 + .2 * x[i][0] + p[2] * Math.abs(a);
                case 6 -> .2 + p[2] * x[i][0] + p[3] * x[i][1];
                case 7 -> .4 + .3 * x[i][0] + p[2] * x[i][0] * x[i][0] + p[3] * x[i][0] * x[i][1];
                case 8 -> .2 + p[2] * Math.exp(-(a * a + b * b) / .16);
                case 9 -> .2 + p[2] * Math.cos(3 * x[i][0] * x[i][1]);
                case 10 -> gaussian(random);
                case 11 -> .1 + p[2] * Math.max(0, a) * Math.max(0, b) * Math.max(0, x[i][2] + p[3]);
                default -> throw new IllegalArgumentException("unknown study family");
            };
        }
        return y;
    }
    private static double gaussian(SplittableRandom random) {
        return Math.sqrt(-2 * Math.log(Math.max(Double.MIN_VALUE, random.nextDouble()))) * Math.cos(2 * Math.PI * random.nextDouble());
    }
    private static Score score(EquationModel model, Sample sample) {
        int nonfinite = 0;
        for (var row : sample.innerX()) if (!Double.isFinite(model.predict(row))) nonfinite++;
        for (var row : sample.outerX()) if (!Double.isFinite(model.predict(row))) nonfinite++;
        return new Score(nmse(model::predict, sample.innerX(), sample.innerY()), nmse(model::predict, sample.outerX(), sample.outerY()), nonfinite);
    }
    private static double nmse(ToDoubleFunction<double[]> function, double[][] x, double[] y) {
        double error = 0;
        for (int i = 0; i < y.length; i++) {
            double prediction = function.applyAsDouble(x[i]);
            if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
            double delta = prediction - y[i];
            error += delta * delta;
        }
        double denominator = variance(y);
        return denominator == 0 ? error == 0 ? 0 : Double.POSITIVE_INFINITY : error / denominator;
    }
    private static double variance(double[] y) {
        double mean = 0, result = 0;
        for (double v : y) mean += v / y.length;
        for (double v : y) result += (v - mean) * (v - mean);
        return result;
    }
}
