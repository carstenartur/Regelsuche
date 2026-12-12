package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Fixed development panel; enable explicitly to retain all observations as a TSV. */
class PolynomialFeedbackRefinementStudyTest {
    private record Series(double[] input, double[] truth, double[] observed) {}

    @Test
    @EnabledIfSystemProperty(named = "feedbackRefinementReport", matches = ".+")
    void compareFixedPairedCases() throws Exception {
        List<String> rows = new ArrayList<>();
        rows.add("family\tseed\tnoise\tstatus\ttrain_before\ttrain_after\tvalidation_before"
                + "\tvalidation_after\texternal_clean_before\texternal_clean_after\texternal_clean_selected"
                + "\texternal_noisy_before\texternal_noisy_after\texternal_noisy_selected\tselected"
                + "\tevaluations\tsensitivity_passes\twork\tbaseline_seconds\trefinement_seconds");
        for (String family : List.of("linear", "explicit-cubic", "implicit-cubic")) {
            PolynomialFeedback.Model truth = truth(family);
            for (double noise : new double[] {0.002, 0.02}) {
                for (long seed = 12001; seed <= 12004; seed++) {
                    Series fitting = series(truth, 1024, seed, noise);
                    Series validation = series(truth, 512, seed + 100_000, noise);
                    Series external = series(truth, 512, seed + 200_000, noise);
                    long start = System.nanoTime();
                    var initial = PolynomialFeedback.fit(fitting.input, fitting.observed, truth.shape());
                    double baselineSeconds = (System.nanoTime() - start) / 1e9;
                    if (initial.isEmpty()) {
                        rows.add(family + "\t" + seed + "\t" + noise + "\tNO_BASELINE");
                        continue;
                    }
                    var baseline = initial.orElseThrow();
                    start = System.nanoTime();
                    var refined = PolynomialFeedbackRefinement.refine(baseline, fitting.input,
                            fitting.observed, 8, PolynomialFeedbackRefinement.Options.defaults());
                    double refinementSeconds = (System.nanoTime() - start) / 1e9;
                    double valBefore = error(baseline, validation, false);
                    double valAfter = error(refined.model(), validation, false);
                    boolean accept = valAfter < valBefore;
                    var selected = accept ? refined.model() : baseline;
                    rows.add(String.join("\t", family, Long.toString(seed), Double.toString(noise),
                            refined.status().name(), Double.toString(refined.initialRmse()),
                            Double.toString(refined.finalRmse()), Double.toString(valBefore), Double.toString(valAfter),
                            Double.toString(error(baseline, external, true)),
                            Double.toString(error(refined.model(), external, true)),
                            Double.toString(error(selected, external, true)),
                            Double.toString(error(baseline, external, false)),
                            Double.toString(error(refined.model(), external, false)),
                            Double.toString(error(selected, external, false)), accept ? "refined" : "baseline",
                            Integer.toString(refined.evaluations()), Integer.toString(refined.sensitivityEvaluations()),
                            Long.toString(refined.work()), Double.toString(baselineSeconds),
                            Double.toString(refinementSeconds)));
                }
            }
        }
        assertEquals(25, rows.size());
        Path output = Path.of(System.getProperty("feedbackRefinementReport"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.write(output, rows, StandardCharsets.UTF_8);
    }

    private static PolynomialFeedback.Model truth(String family) {
        return switch (family) {
            case "linear" -> new PolynomialFeedback.Model(new PolynomialFeedback.Shape(1, 0, 1, false),
                    new double[] {0.01, 0.12, 0.96});
            case "explicit-cubic" -> new PolynomialFeedback.Model(new PolynomialFeedback.Shape(1, 0, 3, false),
                    new double[] {0, 0.3, 0.75, 0, -0.08});
            case "implicit-cubic" -> new PolynomialFeedback.Model(new PolynomialFeedback.Shape(1, 0, 3, true),
                    new double[] {0, 0.35, 0.8, 0.02, -0.04, 0.2});
            default -> throw new IllegalArgumentException(family);
        };
    }

    private static Series series(PolynomialFeedback.Model model, int count, long seed, double noise) {
        double[] input = PolynomialFeedbackRefinementTest.input(count, seed);
        double[] truth = model.simulate(input, new double[] {0});
        double[] observed = truth.clone();
        var random = new Random(seed ^ 0x7f4a7c15L);
        for (int i = 0; i < observed.length; i++) observed[i] += noise * random.nextGaussian();
        return new Series(input, truth, observed);
    }

    private static double error(PolynomialFeedback.Model model, Series series, boolean clean) {
        double[] predicted = model.simulate(series.input, Arrays.copyOf(series.observed, 8));
        return PolynomialFeedbackRefinementTest.rmse(clean ? series.truth : series.observed, predicted, 8);
    }
}
