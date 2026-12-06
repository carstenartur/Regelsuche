package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Matrix;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Independent wave laws and controls fixed in docs/research/joint-wave-response/protocol.md. */
class ScientificWaveTransferTest {
    private record Frozen(String name, EquationSearchResult result, long nanos) {}
    private record Score(EquationModel model, double in, double out) {
        double worst() { return Math.max(in, out); }
    }

    @Test
    @EnabledIfSystemProperty(named = "waveTransferData", matches = ".+")
    void scoresEveryFrozenSearchOnBothExternalDomains() throws IOException {
        var data = Path.of(System.getProperty("waveTransferData"));
        var output = Path.of(System.getProperty("waveTransferOutput", "target/wave-transfer.tsv"));
        var options = ScientificPairedComparisonTest.profile(System.getProperty("waveTransferProfile", "modulated"));
        var cases = new ArrayList<Frozen>();
        for (String law : List.of("A", "B", "C", "D", "E", "F")) {
            for (int seed : List.of(73, 819, 3307)) {
                String name = law + "-" + seed;
                Matrix train = matrix(data.resolve("train"), name);
                long start = System.nanoTime();
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(
                        train.x(), train.y(), options);
                cases.add(new Frozen(name, result, System.nanoTime() - start));
            }
        }
        Files.createDirectories(output.toAbsolutePath().getParent());
        try (var rows = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            line(rows, "case", "selector", "candidates", "fit_ns", "family", "expression",
                    "id_max_relative", "ood_max_relative", "pass_10_percent", "pass_1e_minus_6");
            for (Frozen entry : cases) {
                Matrix id = matrix(data.resolve("id"), entry.name());
                Matrix ood = matrix(data.resolve("ood"), entry.name());
                Score standard = score(entry.result().best().orElseThrow().model(), id, ood);
                Score relative = score(entry.result().relativeErrorSelection().orElseThrow().model(), id, ood);
                Score pool = standard;
                for (var candidate : entry.result().ranked()) {
                    var score = score(candidate.model(), id, ood);
                    if (score.worst() < pool.worst()) pool = score;
                }
                write(rows, entry, "standard", standard);
                write(rows, entry, "relative", relative);
                write(rows, entry, "pool", pool);
            }
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "waveTransferTiming", matches = ".+")
    void timesBothProfilesInAlternatingOrderInOneJvm() throws IOException {
        Path data = Path.of(System.getProperty("waveTransferData"));
        Path output = Path.of(System.getProperty("waveTransferTiming"));
        var previous = ScientificPairedComparisonTest.profile("compositional");
        var modulated = ScientificPairedComparisonTest.profile("modulated");
        var clock = java.lang.management.ManagementFactory.getThreadMXBean();
        org.junit.jupiter.api.Assumptions.assumeTrue(clock.isCurrentThreadCpuTimeSupported());
        if (!clock.isThreadCpuTimeEnabled()) clock.setThreadCpuTimeEnabled(true);
        Files.createDirectories(output.toAbsolutePath().getParent());
        try (var rows = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            line(rows, "round", "case", "profile", "elapsed_ns", "cpu_ns", "candidates");
            // The first round warms both profiles. The next two rounds reverse each paired ordering.
            for (int round = 0; round < 3; round++) {
                int index = 0;
                for (String law : List.of("A", "B", "C", "D", "E", "F")) {
                    for (int seed : List.of(73, 819, 3307)) {
                        String name = law + "-" + seed;
                        Matrix train = matrix(data.resolve("train"), name);
                        for (int arm = 0; arm < 2; arm++) {
                            boolean before = (index + round + arm) % 2 == 0;
                            long cpu = clock.getCurrentThreadCpuTime();
                            long start = System.nanoTime();
                            var result = RegelsucheDiscovery.discoverEquationsWithOptions(
                                    train.x(), train.y(), before ? previous : modulated);
                            long wall = System.nanoTime() - start;
                            long threadCpu = clock.getCurrentThreadCpuTime() - cpu;
                            line(rows, round, name, before ? "previous" : "next", wall, threadCpu, result.ranked().size());
                        }
                        index++;
                    }
                }
            }
        }
    }

    private static Matrix matrix(Path dir, String name) throws IOException {
        var lines = Files.readAllLines(dir.resolve(name + ".csv"), StandardCharsets.UTF_8);
        assertEquals(256, lines.size());
        double[][] x = new double[lines.size()][3];
        double[] y = new double[lines.size()];
        for (int i = 0; i < lines.size(); i++) {
            String[] numbers = lines.get(i).split(",", -1);
            assertEquals(4, numbers.length);
            for (int j = 0; j < 3; j++) x[i][j] = Double.parseDouble(numbers[j]);
            y[i] = Double.parseDouble(numbers[3]);
        }
        return new Matrix(x, y);
    }

    private static Score score(EquationModel model, Matrix id, Matrix ood) {
        return new Score(model, ScientificPoolDiagnostics.worst(model, id, Double.POSITIVE_INFINITY),
                ScientificPoolDiagnostics.worst(model, ood, Double.POSITIVE_INFINITY));
    }

    private static void write(BufferedWriter rows, Frozen entry, String selector, Score score) throws IOException {
        line(rows, entry.name(), selector, entry.result().ranked().size(), entry.nanos(), score.model().family(),
                score.model().expression(), score.in(), score.out(), score.worst() <= .1 ? 1 : 0,
                score.worst() <= 1e-6 ? 1 : 0);
    }
}
