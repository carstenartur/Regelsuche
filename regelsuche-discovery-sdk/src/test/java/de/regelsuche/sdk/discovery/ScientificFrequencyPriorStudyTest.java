package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.ConditionedWaveform;
import de.regelsuche.sdk.discovery.ScientificConditionTransferStudyTest.Sample;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Transfer a frequency prior while withholding the entire target length or encoder capture. */
class ScientificFrequencyPriorStudyTest {
    private static final List<Double> LENGTHS = List.of(0.236, 0.330, 0.426, 0.518, 0.607);
    private static final String CAPTURE_PREFIX = "pendulum 1_period_test_";
    private static final String ENCODER_SHA256 = "cfd235a84f728a58148751cd2683728bd2cfc80d4896fc052d6502126daab83e";

    private record Run(String id, int group, double[] time, double[] angle) {
        int firstTwelveSeconds() {
            int count = 0;
            while (count < time.length && time[count] - time[0] <= 12) count++;
            return count;
        }

        double frequency(int count) {
            return free(Arrays.copyOf(time, count), Arrays.copyOf(angle, count)).orElseThrow().tone().angularFrequency();
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "frequencyPriorStudyOutput", matches = ".+")
    void evaluatesWithheldRunsAcrossPrefixLengthsAndForecastHorizons() throws Exception {
        var output = Path.of(System.getProperty("frequencyPriorStudyOutput"));
        Files.createDirectories(output);
        try (var out = Files.newBufferedWriter(output.resolve("forecasts.tsv"), StandardCharsets.UTF_8)) {
            out.write("dataset\trun\tstart\tprefix\thorizon\tnoise_sd_rad\tmethod\tprior_rad_s\tfit_rad_s\trmse_rad\n");
            List<Run> xu = xuRuns(Path.of(System.getProperty("conditionPendulumDirectory")));
            double[] omega = xu.stream().mapToDouble(run -> run.frequency(80)).toArray();
            for (Run held : xu) evaluate(out, "xu", held, 0, xuPrior(xu, omega, held.group()));

            List<Run> encoder = encoderRuns(Path.of(System.getProperty("encoderPendulumDirectory")));
            double[] observed = encoder.stream().mapToDouble(run -> run.frequency(run.firstTwelveSeconds())).toArray();
            int windows = 0;
            int captures = 0;
            for (Run held : encoder) {
                double[] other = encoder.stream().filter(r -> r.group() != held.group())
                        .mapToDouble(r -> observed[r.group()]).sorted().toArray();
                assertEquals(4, other.length);
                double prior = (other[1] + other[2]) / 2;
                if (held.time().length >= 40) captures++;
                for (int start = 0; start + 40 <= held.time().length; start += 40) {
                    evaluate(out, "encoder", held, start, prior);
                    windows++;
                }
            }
            assertEquals(45, xu.size());
            assertEquals(23, windows);
            assertEquals(4, captures);
        }
    }

    private static List<Run> xuRuns(Path directory) throws Exception {
        var byLength = ScientificConditionTransferStudyTest.pendulumSamples(directory, LENGTHS, null);
        var runs = new ArrayList<Run>();
        for (int group = 0; group < byLength.size(); group++) {
            var rows = byLength.get(group);
            for (int start = 0; start < rows.size(); start += 80) {
                var series = rows.subList(start, start + 80);
                runs.add(new Run(Long.toString(series.getFirst().series()), group,
                        series.stream().mapToDouble(sample -> sample.inputs()[0]).toArray(),
                        series.stream().mapToDouble(Sample::target).toArray()));
            }
        }
        return runs;
    }

    private static double xuPrior(List<Run> runs, double[] omega, int heldGroup) {
        double cross = 0;
        double squared = 0;
        int training = 0;
        for (int i = 0; i < runs.size(); i++) {
            int group = runs.get(i).group();
            if (group == heldGroup) continue;
            double basis = 1 / Math.sqrt(LENGTHS.get(group));
            cross += basis * omega[i];
            squared += basis * basis;
            training++;
        }
        assertEquals(36, training);
        return cross / squared / Math.sqrt(LENGTHS.get(heldGroup));
    }

    private static List<Run> encoderRuns(Path directory) throws Exception {
        var checksum = MessageDigest.getInstance("SHA-256");
        var runs = new ArrayList<Run>();
        try (var files = Files.list(directory)) {
            for (Path path : files.sorted().toList()) {
                String name = path.getFileName().toString();
                if (!(name.startsWith(CAPTURE_PREFIX) && name.endsWith(".csv"))) continue;
                byte[] raw = Files.readAllBytes(path);
                checksum.update(name.getBytes(StandardCharsets.UTF_8));
                checksum.update((byte) 0);
                checksum.update(raw);
                var lines = new String(raw, StandardCharsets.UTF_8).lines().toList();
                var header = List.of(lines.getFirst().split(","));
                int timeColumn = header.indexOf("time_ms");
                int angleColumn = header.indexOf("theta_rad");
                assertTrue(timeColumn >= 0 && angleColumn >= 0);
                int count = Math.ceilDiv(lines.size() - 1, 15);
                double[] time = new double[count];
                double[] angle = new double[count];
                for (int i = 0; i < count; i++) {
                    String[] values = lines.get(1 + 15 * i).split(",");
                    time[i] = Double.parseDouble(values[timeColumn]) / 1000;
                    angle[i] = Double.parseDouble(values[angleColumn]);
                }
                runs.add(new Run(name.substring(CAPTURE_PREFIX.length(), name.length() - 4), runs.size(), time, angle));
            }
        }
        assertEquals(5, runs.size());
        assertEquals(ENCODER_SHA256, HexFormat.of().formatHex(checksum.digest()));
        return runs;
    }

    private static Optional<ConditionedWaveform> free(double[] times, double[] angles) {
        return RegelsucheDiscovery.fitWaveform(times, angles, true, 0.5, 20, 195);
    }

    private static void evaluate(BufferedWriter out, String dataset, Run run, int start, double prior)
            throws IOException {
        for (int count : new int[]{5, 10, 20}) {
            double[] time = Arrays.copyOfRange(run.time(), start, start + count);
            for (double noise : new double[]{0, 0.03}) {
                double[] angle = Arrays.copyOfRange(run.angle(), start, start + count);
                var random = new Random(731L * run.id().hashCode() + start);
                for (int i = 0; i < count; i++) angle[i] += noise * random.nextGaussian();
                var fixed = RegelsucheDiscovery.conditionWaveform(prior, time, angle, true).orElseThrow();
                var single = free(time, angle).orElseThrow();
                var combined = RegelsucheDiscovery.fitWaveformWithPrior(time, angle, true, 0.5, 20, 195,
                        prior, 0.2 * prior, 0.01).orElseThrow();
                for (int horizon : new int[]{5, 20}) {
                    score(out, dataset, run, start, count, horizon, noise, prior, "fixed", fixed);
                    score(out, dataset, run, start, count, horizon, noise, prior, "free", single);
                    score(out, dataset, run, start, count, horizon, noise, prior, "combined", combined);
                }
            }
        }
    }

    private static void score(BufferedWriter out, String dataset, Run run, int start, int count, int horizon,
            double noise, double prior, String method, ConditionedWaveform fit) throws IOException {
        double squared = 0;
        for (int i = start + count; i < start + count + horizon; i++) {
            double error = fit.predict(run.time()[i]) - run.angle()[i];
            squared += error * error;
        }
        double rmse = Math.sqrt(squared / horizon);
        assertTrue(Double.isFinite(rmse));
        out.write(String.format(Locale.ROOT, "%s\t%s\t%d\t%d\t%d\t%.2f\t%s\t%.12g\t%.12g\t%.12g%n",
                dataset, run.id(), start, count, horizon, noise, method, prior, fit.tone().angularFrequency(), rmse));
    }
}
