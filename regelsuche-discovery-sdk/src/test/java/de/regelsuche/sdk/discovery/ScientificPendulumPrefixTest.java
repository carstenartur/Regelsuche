package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.FrequencyLawResult;
import de.regelsuche.sdk.discovery.ScientificConditionTransferStudyTest.Sample;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Leave each length out of both frequency laws. All models see the same prefix of a new recording. */
class ScientificPendulumPrefixTest {
    private record Prefix(double[] time, double[] angle) {
        static Prefix from(List<Sample> series, int count) {
            var prefix = series.subList(0, count);
            return new Prefix(prefix.stream().mapToDouble(row -> row.inputs()[0]).toArray(),
                    prefix.stream().mapToDouble(Sample::target).toArray());
        }

        double singleFrequency() {
            return RegelsucheDiscovery.fitWaveform(time, angle, true, 0.5, 20, 195)
                    .map(w -> w.tone().angularFrequency()).orElse(Double.NaN);
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "conditionPendulumDirectory", matches = ".+")
    void comparesFrozenFrequencyLawsWithPrefixOnlyFitsAcrossAllLengths() throws Exception {
        var lengths = List.of(0.236, 0.330, 0.426, 0.518, 0.607);
        var data = ScientificConditionTransferStudyTest.pendulumSamples(
                Path.of(System.getProperty("conditionPendulumDirectory")), lengths, null);
        var folder = Path.of(System.getProperty("pendulumPrefixOutput", "target/pendulum-prefix"));
        Files.createDirectories(folder);
        try (var out = Files.newBufferedWriter(folder.resolve("forecasts.tsv"), StandardCharsets.UTF_8)) {
            out.write("length_m\tseries\tprefix_s\tcalibration_n\tforecast_n\tmethod\tforecast\tomega_rad_s\trmse_rad\n");
            for (int held = 0; held < lengths.size(); held++) {
                var train = new ArrayList<Sample>();
                double cross = 0;
                double squared = 0;
                for (int other = 0; other < lengths.size(); other++) {
                    if (other == held) continue;
                    var rows = data.get(other);
                    train.addAll(rows);
                    double basis = 1 / Math.sqrt(lengths.get(other));
                    for (int i = 0; i < rows.size(); i += 80) {
                        double omega = Prefix.from(rows.subList(i, i + 80), 80).singleFrequency();
                        assertTrue(Double.isFinite(omega));
                        cross += basis * omega;
                        squared += basis * basis;
                    }
                }
                assertEquals(36 * 80, train.size());
                var law = RegelsucheDiscovery.discoverFrequencyLaw(
                        train.stream().map(Sample::inputs).toArray(double[][]::new),
                        train.stream().mapToDouble(Sample::target).toArray(), train.stream().mapToLong(Sample::series).toArray());
                var rows = data.get(held);
                for (int i = 0; i < rows.size(); i += 80) {
                    evaluate(out, rows.subList(i, i + 80), lengths.get(held), law, cross / squared);
                }
            }
        }
    }

    private static void evaluate(BufferedWriter out, List<Sample> run, double length, Optional<FrequencyLawResult> law,
            double calibratedFactor) throws IOException {
        for (int count : new int[]{5, 10, 20}) {
            var prefix = Prefix.from(run, count);
            double[] omega = {Double.NaN, law.map(f -> f.model().predict(run.getFirst().inputs())).orElse(Double.NaN),
                    Math.sqrt(9.80665 / length), calibratedFactor / Math.sqrt(length), prefix.singleFrequency()};
            var labels = List.of("prefix_mean", "learned_law", "classical", "calibrated_classical", "single_run");
            double mean = Arrays.stream(prefix.angle()).average().orElseThrow();
            for (int method = 0; method < omega.length; method++) {
                var fit = RegelsucheDiscovery.conditionWaveform(omega[method], prefix.time(), prefix.angle(), true);
                var suffix = run.subList(20, 80);
                double squared = 0;
                for (var row : suffix) {
                    double prediction = fit.isPresent() ? fit.get().predict(row.inputs()[0]) : mean;
                    squared += Math.pow(prediction - row.target(), 2);
                }
                double rmse = Math.sqrt(squared / suffix.size());
                assertTrue(Double.isFinite(rmse));
                out.write(String.format(Locale.ROOT, "%.3f\t%d\t%.2f\t%d\t%d\t%s\t%s\t%.12g\t%.12g%n",
                        length, run.getFirst().series(), 0.15 * count, count, suffix.size(), labels.get(method),
                        fit.isPresent() ? "wave" : method == 0 ? "mean" : "mean_fallback", omega[method], rmse));
            }
        }
    }
}
