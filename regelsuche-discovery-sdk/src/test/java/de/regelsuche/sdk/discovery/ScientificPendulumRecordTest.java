package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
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

/** Chronological forecasts on the published experimental Pohl torsion pendulum record. */
class ScientificPendulumRecordTest {
    @Test
    @EnabledIfSystemProperty(named = "scientificPendulumRecord", matches = ".+")
    void forecastsLaterAnglesFromThreePrefixes() throws IOException, NoSuchAlgorithmException {
        Path source = Path.of(System.getProperty("scientificPendulumRecord"));
        byte[] data = Files.readAllBytes(source);
        assertEquals("b294a614559c87b13ade89eb918ab332fb94ec7999ef6bcf55d8ac5ff1b0ddd8",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)));
        var lines = new String(data, StandardCharsets.UTF_8).lines().toList();
        assertEquals("time_s,phi_rad,sigma_phi_rad", lines.getFirst());
        assertEquals(301, lines.size());
        double[][] x = new double[300][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            String[] fields = lines.get(i + 1).split(",");
            x[i][0] = Double.parseDouble(fields[0]);
            y[i] = Double.parseDouble(fields[1]);
            assertTrue(i == 0 || x[i][0] > x[i - 1][0]);
        }
        var before = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3)
                .withOuterFunctions().withSignalDiagnostics();
        Path directory = Path.of(System.getProperty("scientificPendulumOutput", "target/scientific-pendulum"));
        Files.createDirectories(directory);
        try (var out = Files.newBufferedWriter(directory.resolve("pohl.tsv"), StandardCharsets.UTF_8)) {
            line(out, "fit_count", "test_count", "fit_end_s", "option", "selection", "family", "rmse_rad", "max_abs_rad");
            for (int split : new int[] {100, 150, 200}) {
                for (var options : List.of(before, before.withDynamicSignalDiagnostics())) {
                    var result = RegelsucheDiscovery.discoverEquationsWithOptions(
                            Arrays.copyOf(x, split), Arrays.copyOf(y, split), options);
                    for (boolean relative : new boolean[] {false, true}) {
                        var selected = relative ? result.relativeErrorSelection() : result.best();
                        EquationModel model = selected.orElseThrow().model();
                        double sumSquares = 0;
                        double maximum = 0;
                        for (int i = split; i < x.length; i++) {
                            double error = model.predict(x[i]) - y[i];
                            assertTrue(Double.isFinite(error));
                            sumSquares += error * error;
                            maximum = Math.max(maximum, Math.abs(error));
                        }
                        line(out, split, x.length - split, x[split - 1][0], options.dynamicSignalDiagnostics() ? "dynamic" : "prior",
                                relative ? "relative" : "regular", model.family(), Math.sqrt(sumSquares / (x.length - split)), maximum);
                    }
                }
            }
        }
    }
}
