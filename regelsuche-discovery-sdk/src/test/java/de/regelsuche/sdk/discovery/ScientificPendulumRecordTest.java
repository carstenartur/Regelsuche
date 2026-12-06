package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Compare chronological forecasts from paired public SDK calls on two published experimental datasets. */
class ScientificPendulumRecordTest {
    private record Trace(double[][] time, double[] angle) {
        static Trace read(byte[] data, String header, int size) {
            var lines = new String(data, StandardCharsets.UTF_8).lines().toList();
            assertEquals(header, lines.getFirst());
            assertEquals(size + 1, lines.size());
            double[][] time = new double[size][1];
            double[] angle = new double[size];
            for (int i = 0; i < size; i++) {
                String[] fields = lines.get(i + 1).split(",");
                time[i][0] = Double.parseDouble(fields[0]);
                angle[i] = Double.parseDouble(fields[1]);
                assertTrue(i == 0 || time[i][0] > time[i - 1][0]);
            }
            return new Trace(time, angle);
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "scientificPendulumRecord", matches = ".+")
    void forecastsLaterAnglesFromThreePrefixes() throws IOException, NoSuchAlgorithmException {
        Path source = Path.of(System.getProperty("scientificPendulumRecord"));
        byte[] data = Files.readAllBytes(source);
        assertEquals("b294a614559c87b13ade89eb918ab332fb94ec7999ef6bcf55d8ac5ff1b0ddd8",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)));
        Trace trace = Trace.read(data, "time_s,phi_rad,sigma_phi_rad", 300);
        try (var out = output("pohl.tsv")) {
            for (int split : new int[] {100, 150, 200}) evaluate(out, "pohl", trace, split);
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "scientificPendulumCollection", matches = ".+")
    void forecastsAllFiveLengthsThreeDampingConditionsAndThreeRepetitions() throws IOException, NoSuchAlgorithmException {
        Path directory = Path.of(System.getProperty("scientificPendulumCollection"));
        List<Path> paths;
        try (var stream = Files.list(directory)) {
            paths = stream.filter(p -> p.getFileName().toString().endsWith(".csv")).sorted().toList();
        }
        assertEquals(45, paths.size());
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (var out = output("pendulums.tsv")) {
            for (Path p : paths) {
                byte[] data = Files.readAllBytes(p);
                String name = p.getFileName().toString();
                digest.update(name.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
                digest.update(data);
                evaluate(out, name, Trace.read(data, "time,angle,angular_velocity,is_peak", 6_000), 4_000);
            }
        }
        assertEquals("63b267650c12100712596ff93e179c4c22054c29071880c4827a398cc902ef55",
                HexFormat.of().formatHex(digest.digest()));
    }

    private static BufferedWriter output(String name) throws IOException {
        Path directory = Path.of(System.getProperty("scientificPendulumOutput", "target/scientific-pendulum"));
        Files.createDirectories(directory);
        var out = Files.newBufferedWriter(directory.resolve(name), StandardCharsets.UTF_8);
        line(out, "record", "fit_count", "test_count", "fit_end_s", "option", "selection", "family", "rmse_rad", "max_abs_rad");
        return out;
    }

    private static void evaluate(BufferedWriter out, String name, Trace trace, int split) throws IOException {
        var prior = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3).withOuterFunctions().withSignalDiagnostics();
        var dynamic = prior.withDynamicSignalDiagnostics();
        boolean compareJoint = Boolean.getBoolean("scientificPendulumJoint");
        var profiles = compareJoint ? List.of(dynamic, dynamic.withJointFrequencies()) : List.of(prior, dynamic);
        for (var options : profiles) {
            String profile = options == dynamic ? "dynamic" : compareJoint ? "joint" : "prior";
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(
                    Arrays.copyOf(trace.time(), split), Arrays.copyOf(trace.angle(), split), options);
            for (boolean relative : new boolean[] {false, true}) {
                var selected = relative ? result.relativeErrorSelection() : result.best();
                EquationModel model = selected.orElseThrow().model();
                double sumSquares = 0;
                double maximum = 0;
                for (int i = split; i < trace.angle().length; i++) {
                    double error = model.predict(trace.time()[i]) - trace.angle()[i];
                    assertTrue(Double.isFinite(error));
                    sumSquares += error * error;
                    maximum = Math.max(maximum, Math.abs(error));
                }
                int testCount = trace.angle().length - split;
                line(out, name, split, testCount, trace.time()[split - 1][0], profile,
                        relative ? "relative" : "regular", model.family(), Math.sqrt(sumSquares / testCount), maximum);
            }
        }
    }
}
