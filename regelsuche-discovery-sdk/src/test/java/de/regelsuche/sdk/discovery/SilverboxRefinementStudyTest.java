package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.PolynomialFeedback;
import de.regelsuche.math.algorithms.scientific.PolynomialFeedbackRefinement;
import de.regelsuche.math.algorithms.scientific.PolynomialFeedbackSelection;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Receives only the official training partition; no official test samples are accepted. */
class SilverboxRefinementStudyTest {
    @Test
    @EnabledIfSystemProperty(named = "silverboxTraining", matches = ".+")
    void compareTheFrozenQrAndRefinedArmsOnTrainingValidationOnly() throws Exception {
        byte[] bytes = Files.readAllBytes(Path.of(System.getProperty("silverboxTraining")));
        assertEquals(65062 * 16, bytes.length);
        assertEquals("ce8406d138c0ae825cf2c3b0e0450698f90cf248aef0fa4044b2160c21d8ed3f",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
        ByteBuffer data = ByteBuffer.wrap(bytes);
        double[] input = new double[65062], output = new double[input.length];
        for (int i = 0; i < input.length; i++) {
            input[i] = data.getDouble();
            output[i] = data.getDouble();
        }
        Path report = Path.of(System.getProperty("silverboxRefinementReport", "target/silverbox-refinement.tsv"));
        Files.createDirectories(report.toAbsolutePath().getParent());
        Files.writeString(report, "profile\toutput_lags\tinput_lag\tdegree\timplicit\tcoefficients"
                + "\tbaseline_validation_mV\trefined_validation_mV\trefinement_selected"
                + "\tfitting_status\tfitting_initial_mV\tfitting_final_mV\tfitting_iterations"
                + "\tfitting_evaluations\tfitting_sensitivities\tfitting_work"
                + "\trefitting_status\trefitting_initial_mV\trefitting_final_mV\trefitting_iterations"
                + "\trefitting_evaluations\trefitting_sensitivities\trefitting_work"
                + "\tseconds\tfitting_seed\tfitting_refined\trefitting_seed\tfinal_model\n",
                StandardCharsets.UTF_8);
        for (boolean linear : List.of(true, false)) {
            long start = System.nanoTime();
            var result = RegelsucheDiscovery.discoverRefinedFeedbackLaw(input, output, 48000, 50,
                    menu(linear), .05, PolynomialFeedbackRefinement.Options.defaults()).orElseThrow();
            double elapsed = (System.nanoTime() - start) / 1e9;
            // These are previously published TRAINING-validation errors, not test scores.
            assertEquals(linear ? 6.1678014014523335 : .23772072345442688,
                    result.initialSelection().validationRmse() * 1000, 1e-10);
            String profile = linear ? "linear" : "feedback";
            Files.writeString(report, row(profile, result, elapsed) + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.APPEND);
            System.out.printf(Locale.ROOT,
                    "Silverbox TRAIN/VAL %s: %.12f -> %.12f mV, refined=%s, final=%s, %.3f s%n",
                    profile, result.initialSelection().validationRmse() * 1000,
                    result.refinedValidationRmse() * 1000, result.refinementSelected(),
                    result.refittingRefinement().map(value -> value.status().name()).orElse("NOT_SELECTED"),
                    elapsed);
        }
    }

    private static String row(String profile, PolynomialFeedbackSelection.Result result, double elapsed) {
        var shape = result.refitted().shape();
        var fitting = result.fittingRefinement();
        var refitting = result.refittingRefinement();
        List<String> fields = new ArrayList<>(List.of(profile,
                Integer.toString(shape.outputLags()), Integer.toString(shape.inputLag()),
                Integer.toString(shape.degree()), Boolean.toString(shape.implicitCubic()),
                Integer.toString(shape.size()), Double.toString(result.initialSelection().validationRmse() * 1000),
                Double.toString(result.refinedValidationRmse() * 1000), Boolean.toString(result.refinementSelected()),
                fitting.status().name(), Double.toString(fitting.initialRmse() * 1000),
                Double.toString(fitting.finalRmse() * 1000), Integer.toString(fitting.iterations()),
                Integer.toString(fitting.evaluations()), Integer.toString(fitting.sensitivityEvaluations()),
                Long.toString(fitting.work())));
        if (refitting.isPresent()) {
            var value = refitting.orElseThrow();
            fields.addAll(List.of(value.status().name(), Double.toString(value.initialRmse() * 1000),
                    Double.toString(value.finalRmse() * 1000), Integer.toString(value.iterations()),
                    Integer.toString(value.evaluations()), Integer.toString(value.sensitivityEvaluations()),
                    Long.toString(value.work())));
        } else fields.addAll(List.of("NOT_SELECTED", "NA", "NA", "0", "0", "0", "0"));
        fields.addAll(List.of(Double.toString(elapsed),
                Arrays.toString(result.initialSelection().fitted().coefficients()),
                Arrays.toString(fitting.model().coefficients()),
                Arrays.toString(result.refittingSeed().coefficients()),
                Arrays.toString(result.refitted().coefficients())));
        return String.join("\t", fields);
    }

    private static List<PolynomialFeedback.Shape> menu(boolean linear) {
        List<PolynomialFeedback.Shape> shapes = new ArrayList<>();
        for (int[] taps : new int[][] {{2, 2}, {2, 4}, {3, 4}, {3, 8}, {4, 4}, {6, 8}, {12, 8}}) {
            for (int degree = 1; degree <= (linear ? 1 : 3); degree++) {
                shapes.add(new PolynomialFeedback.Shape(taps[0], taps[1], degree, false));
                if (!linear) shapes.add(new PolynomialFeedback.Shape(taps[0], taps[1], degree, true));
            }
        }
        return shapes;
    }
}
