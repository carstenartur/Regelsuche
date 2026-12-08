package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.PolynomialFeedback;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

class SilverboxStudyTest {
    @Test
    @EnabledIfSystemProperty(named = "silverboxSamples", matches = ".+")
    void evaluateFrozenOfficialPartitions() throws Exception {
        byte[] bytes = Files.readAllBytes(Path.of(System.getProperty("silverboxSamples")));
        assertEquals(
                "464675f5955b7db971509a68b046be85af61fe5d119baab8ccffb4a0222a86bc",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
        ByteBuffer data = ByteBuffer.wrap(bytes);
        double[] u = new double[131072], y = new double[u.length];
        for (int i = 0; i < u.length; i++) {
            u[i] = data.getDouble();
            y[i] = data.getDouble();
        }
        List<String> report = new ArrayList<>();
        report.add(
                "profile\toutputLags\tinputLag\tdegree\timplicit\tcoefficients\tvalidation_mV"
                    + "\tmultisine_mV\tarrow_full_mV\tarrow_no_extrap_mV\tcoefficients_V");
        for (boolean linear : List.of(true, false)) {
            long start = System.nanoTime();
            var result =
                    RegelsucheDiscovery.discoverFeedbackLaw(
                                    Arrays.copyOfRange(u, 40650, 105712),
                                    Arrays.copyOfRange(y, 40650, 105712),
                                    48000,
                                    50,
                                    menu(linear),
                                    0.05)
                            .orElseThrow();
            System.out.printf(
                    java.util.Locale.ROOT,
                    "Silverbox %s selection and refit: %.3f s%n",
                    linear ? "linear" : "feedback",
                    (System.nanoTime() - start) / 1e9);
            var model = result.refitted();
            var shape = model.shape();
            double arrow = score(model, u, y, 100, 40575);
            // Same hash-pinned raw observations, training split and locked selection as the archived study.
            assertEquals(linear ? 14.389203074142 : 0.326364950644, arrow, 1e-6);
            String row =
                    String.join(
                            "\t",
                            linear ? "linear" : "feedback",
                            Integer.toString(shape.outputLags()),
                            Integer.toString(shape.inputLag()),
                            Integer.toString(shape.degree()),
                            Boolean.toString(shape.implicitCubic()),
                            Integer.toString(shape.size()),
                            Double.toString(1000 * result.validationRmse()),
                            Double.toString(score(model, u, y, 105712, 127400)),
                            Double.toString(arrow),
                            Double.toString(score(model, u, y, 100, 32100)),
                            Arrays.toString(model.coefficients()));
            report.add(row);
        }
        Path output = Path.of(System.getProperty("silverboxReport", "target/silverbox.tsv"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.write(output, report, StandardCharsets.UTF_8);
    }

    private static List<PolynomialFeedback.Shape> menu(boolean linear) {
        List<PolynomialFeedback.Shape> shapes = new ArrayList<>();
        for (int[] taps : new int[][] {{2, 2}, {2, 4}, {3, 4}, {3, 8}, {4, 4}, {6, 8}, {12, 8}}) {
            for (int degree = 1; degree <= (linear ? 1 : 3); degree++) {
                shapes.add(new PolynomialFeedback.Shape(taps[0], taps[1], degree, false));
                if (!linear)
                    shapes.add(new PolynomialFeedback.Shape(taps[0], taps[1], degree, true));
            }
        }
        return shapes;
    }

    private static double score(
            PolynomialFeedback.Model model, double[] u, double[] y, int start, int end) {
        double[] simulated =
                model.simulate(
                        Arrays.copyOfRange(u, start, end),
                        Arrays.copyOfRange(y, start, start + 50));
        double sum = 0;
        for (int i = 50; i < simulated.length; i++) sum += Math.pow(y[start + i] - simulated[i], 2);
        return 1000 * Math.sqrt(sum / (end - start - 50));
    }
}
