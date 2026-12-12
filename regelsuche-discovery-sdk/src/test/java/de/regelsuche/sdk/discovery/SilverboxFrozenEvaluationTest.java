package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.PolynomialFeedback;
import java.io.OutputStream;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Fixed-coefficient evaluation only: this driver never invokes fitting or selection. */
class SilverboxFrozenEvaluationTest {
    @Test
    @EnabledIfSystemProperty(named = "silverboxFrozenSamples", matches = ".+")
    void simulateOnlyTheHashPinnedModelsAndThreeOfficialSegments() throws Exception {
        byte[] source = Files.readAllBytes(Path.of(System.getProperty("silverboxFrozenModels")));
        assertEquals("d64591ca0e8789f538b34dc05c846ed20367e30fc5a3edd105af86d9e51acffd", sha256(source));
        List<String> lines = new String(source, StandardCharsets.UTF_8).lines().toList();
        assertEquals(3, lines.size());
        List<String> header = Arrays.asList(lines.getFirst().split("\t", -1));
        byte[] bytes = Files.readAllBytes(Path.of(System.getProperty("silverboxFrozenSamples")));
        assertEquals(131072 * 16, bytes.length);
        assertEquals("464675f5955b7db971509a68b046be85af61fe5d119baab8ccffb4a0222a86bc", sha256(bytes));
        ByteBuffer data = ByteBuffer.wrap(bytes);
        double[] input = new double[131072], output = new double[input.length];
        for (int i = 0; i < input.length; i++) {
            input[i] = data.getDouble();
            output[i] = data.getDouble();
        }
        Path directory = Path.of(System.getProperty("silverboxFrozenOutput"));
        Files.createDirectories(directory);
        Path index = directory.resolve("native-index.tsv");
        Files.writeString(index, "profile\tarm\tsegment\tsource_start\tlength\twarmup\toffset_doubles"
                + "\tnonfinite\tnative_rmse_mV\tprediction_sha256\n", StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW);
        long offset = 0;
        try (OutputStream binary = Files.newOutputStream(directory.resolve("native-predictions.bin"),
                StandardOpenOption.CREATE_NEW)) {
            for (String line : lines.subList(1, lines.size())) {
                String[] row = line.split("\t", -1);
                String profile = row[header.indexOf("profile")];
                var shape = new PolynomialFeedback.Shape(Integer.parseInt(row[header.indexOf("output_lags")]),
                        Integer.parseInt(row[header.indexOf("input_lag")]),
                        Integer.parseInt(row[header.indexOf("degree")]),
                        Boolean.parseBoolean(row[header.indexOf("implicit")]));
                for (String arm : List.of("baseline", "refined")) {
                    String field = arm.equals("baseline") ? "refitting_seed" : "final_model";
                    var model = new PolynomialFeedback.Model(shape, coefficients(row[header.indexOf(field)]));
                    for (Segment segment : segments()) {
                        double[] predicted = model.simulate(Arrays.copyOfRange(input, segment.start(), segment.end()),
                                Arrays.copyOfRange(output, segment.start(), segment.start() + 50));
                        ByteBuffer vector = ByteBuffer.allocate(predicted.length * Double.BYTES);
                        double sum = 0;
                        int nonfinite = 0;
                        for (int i = 0; i < predicted.length; i++) {
                            vector.putDouble(predicted[i]);
                            if (!Double.isFinite(predicted[i])) nonfinite++;
                            if (i >= 50) {
                                double error = predicted[i] - output[segment.start() + i];
                                sum += error * error;
                            }
                        }
                        byte[] payload = vector.array();
                        binary.write(payload);
                        String entry = String.join("\t", profile, arm, segment.name(),
                                Integer.toString(segment.start()), Integer.toString(predicted.length), "50",
                                Long.toString(offset), Integer.toString(nonfinite),
                                Double.toString(1000 * Math.sqrt(sum / (predicted.length - 50))), sha256(payload));
                        Files.writeString(index, entry + "\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
                        offset += predicted.length;
                    }
                }
            }
        }
        assertEquals(376652, offset);
    }

    private record Segment(String name, int start, int end) {}

    private static List<Segment> segments() {
        return List.of(new Segment("multisine", 105712, 127400), new Segment("arrow_full", 100, 40575),
                new Segment("arrow_no_extrapolation", 100, 32100));
    }

    private static double[] coefficients(String value) {
        List<Double> values = new ArrayList<>();
        for (String token : value.substring(1, value.length() - 1).split(",")) {
            values.add(Double.valueOf(token.strip()));
        }
        double[] result = new double[values.size()];
        for (int i = 0; i < result.length; i++) result[i] = values.get(i);
        return result;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
