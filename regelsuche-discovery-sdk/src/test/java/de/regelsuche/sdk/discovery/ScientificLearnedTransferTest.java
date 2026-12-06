package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificLearnedTransferStudy.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.BufferedWriter;
import java.io.DataInputStream;
import java.io.OutputStreamWriter;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

class ScientificLearnedTransferTest {
    private record Batch(int seed, Arm arm, Path dir, boolean stopped) {}

    @Test
    void independentlyDrawsSourceFitAndBothTargetTestRegions() {
        for (Task task : Task.values()) {
            var train = points(1709, task, 0);
            var interior = points(1709, task, 1);
            var outer = points(1709, task, 2);
            assertEquals(task.isSource() ? 240 : 36, train.length);
            assertEquals(256, interior.length);
            assertEquals(256, outer.length);
            assertTrue(Arrays.stream(train).allMatch(ScientificLearnedTransferStudy::inside));
            assertTrue(Arrays.stream(interior).allMatch(ScientificLearnedTransferStudy::inside));
            assertFalse(Arrays.stream(outer).anyMatch(ScientificLearnedTransferStudy::inside));
            assertFalse(Arrays.equals(train[0], interior[0]));
        }
        var x = points(1709, Task.CALIBRATION, 0);
        double[] source = targets(1709, Task.SOURCE, 0, x);
        double[] calibration = targets(1709, Task.CALIBRATION, 0, x);
        for (int i = 0; i < x.length; i++) assertEquals(1.6 * source[i] - 0.45, calibration[i]);
        assertFalse(Arrays.equals(targets(1709, Task.NOISE, 1, x), targets(1709, Task.NOISE, 2, x)));
    }

    @Test
    @EnabledIfSystemProperty(named = "learnedTransferOutput", matches = ".+")
    void scoresOnlyAfterAllArmsFreezeTheirBlindPredictions(@TempDir Path temp)
            throws IOException, InterruptedException, NoSuchAlgorithmException {
        Panel panel = Panel.valueOf(System.getProperty("learnedTransferPanel", "FIRST"));
        var batches = new ArrayList<Batch>();
        // Rotate launch order; each arm uses a fresh JVM and the same saturation limits.
        for (int i = 0; i < panel.seeds.size(); i++) {
            int seed = panel.seeds.get(i);
            for (int j = 0; j < Arm.values().length; j++) {
                Arm arm = Arm.values()[(i + j) % Arm.values().length];
                batches.add(runWorker(panel, seed, arm, Files.createDirectory(temp.resolve(seed + "-" + arm))));
            }
        }
        var rows = new ArrayList<String>();
        rows.add("seed\tarm\ttask\tstatus\tranked\tquery_wall_ns\tquery_thread_cpu_ns\tcumulative_process_cpu_ns"
                + "\tcumulative_worker_wall_ns\tmodel_family\texpression\tid_worst\tood_worst\tpass_0.1"
                + "\tpass_1e-6\tpredictions_sha256");
        for (Batch batch : batches) {
            for (Task task : panel.tasks) {
                if (!task.isSource() || batch.arm() == Arm.LEARNED) rows.add(score(batch, task));
            }
        }
        var path = Path.of(System.getProperty("learnedTransferOutput")).toAbsolutePath();
        Files.createDirectories(path.getParent());
        Files.write(path, rows, StandardCharsets.UTF_8);
        writeObservations(panel, batches, path.resolveSibling(path.getFileName() + ".points.tsv.gz"));
        assertEquals(67, rows.size());
    }

    private static void writeObservations(Panel panel, List<Batch> batches, Path output) throws IOException {
        try (var writer = new BufferedWriter(new OutputStreamWriter(
                new GZIPOutputStream(Files.newOutputStream(output)), StandardCharsets.UTF_8))) {
            writer.write("seed\ttask\tpartition\tpoint\tx\ty\tz\tobserved\tBASE\tRESIDUAL\tLEARNED\n");
            for (int seed : panel.seeds) {
                for (Task task : panel.tasks) {
                    if (task.isSource()) continue;
                    var predictions = frozenPredictions(batches, seed, task);
                    writePartition(writer, predictions, seed, task, 1);
                    writePartition(writer, predictions, seed, task, 2);
                }
            }
        }
    }

    private static ByteBuffer[] frozenPredictions(List<Batch> batches, int seed, Task task) throws IOException {
        var predictions = new ByteBuffer[Arm.values().length];
        for (Batch batch : batches) {
            if (batch.seed() != seed || !Files.exists(batch.dir().resolve(task + ".frozen"))) continue;
            Path file = batch.dir().resolve(task + ".predictions");
            if (Files.exists(file)) predictions[batch.arm().ordinal()] = ByteBuffer.wrap(Files.readAllBytes(file));
        }
        return predictions;
    }

    private static void writePartition(BufferedWriter writer, ByteBuffer[] predictions,
                                       int seed, Task task, int partition) throws IOException {
        var x = points(seed, task, partition);
        var observed = targets(seed, task, partition, x);
        for (int i = 0; i < x.length; i++) {
            writer.write(seed + "\t" + task + "\t" + partition + "\t" + i);
            for (double coordinate : x[i]) writer.write("\t" + coordinate);
            writer.write("\t" + observed[i]);
            for (ByteBuffer bytes : predictions) {
                writer.write(bytes == null ? "\t" : "\t" + bytes.getDouble());
            }
            writer.write('\n');
        }
    }

    private static Batch runWorker(Panel panel, int seed, Arm arm, Path dir) throws IOException, InterruptedException {
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        long begin = System.nanoTime();
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xmx360m", "-XX:ActiveProcessorCount=2", "-cp", classpath,
                ScientificLearnedTransferStudy.class.getName(), dir.toString(), arm.name(), Integer.toString(seed), panel.name())
                .redirectErrorStream(true).redirectOutput(dir.resolve("worker.log").toFile()).start();
        boolean stopped = false;
        try {
            while (!process.waitFor(50, TimeUnit.MILLISECONDS)) {
                var cpu = process.info().totalCpuDuration();
                if (System.nanoTime() - begin > WALL_LIMIT_NS
                        || cpu.isPresent() && cpu.orElseThrow().toNanos() > CPU_LIMIT_NS) {
                    process.destroyForcibly().waitFor();
                    stopped = true;
                    break;
                }
            }
            if (!stopped) assertEquals(0, process.exitValue(), Files.readString(dir.resolve("worker.log")));
        } finally {
            if (process.isAlive()) process.destroyForcibly().waitFor();
        }
        return new Batch(seed, arm, dir, stopped);
    }

    private static String score(Batch batch, Task task) throws IOException, NoSuchAlgorithmException {
        var fields = new ArrayList<>(List.of(Integer.toString(batch.seed()), batch.arm().name(), task.name()));
        Path frozen = batch.dir().resolve(task + ".frozen");
        if (!Files.exists(frozen)) {
            assertTrue(batch.stopped() || Files.exists(batch.dir().resolve("budget")), "Missing frozen result");
            // All earlier complete rows remain eligible; the unavailable row cannot pass.
            fields.addAll(List.of("BUDGET", "", "", "", "", "", "", "", "", "", "0", "0", "-"));
            return String.join("\t", fields);
        }
        String[] stored = Files.readString(frozen).split("\t", -1);
        assertEquals(7, stored.length);
        fields.add(stored[3].isEmpty() ? "EMPTY" : "FROZEN");
        fields.addAll(List.of(stored[0], stored[1], stored[2], stored[5], stored[6], stored[3], stored[4]));
        assertTrue(Long.parseLong(stored[5]) <= CPU_LIMIT_NS);
        assertTrue(Long.parseLong(stored[6]) <= WALL_LIMIT_NS);
        if (task.isSource() || stored[3].isEmpty()) {
            fields.addAll(List.of("", "", stored[3].isEmpty() ? "0" : "", stored[3].isEmpty() ? "0" : "", "-"));
        } else {
            Path predictions = batch.dir().resolve(task + ".predictions");
            byte[] bytes = Files.readAllBytes(predictions);
            assertEquals(2 * CHECK_POINTS * Double.BYTES, bytes.length);
            try (var input = new DataInputStream(new java.io.ByteArrayInputStream(bytes))) {
                double id = worst(input, batch.seed(), task, 1);
                double ood = worst(input, batch.seed(), task, 2);
                double worst = Math.max(id, ood);
                fields.addAll(List.of(Double.toString(id), Double.toString(ood), worst <= 0.1 ? "1" : "0",
                        worst <= 1e-6 ? "1" : "0", HexFormat.of().formatHex(
                                MessageDigest.getInstance("SHA-256").digest(bytes))));
            }
        }
        assertEquals(16, fields.size());
        return String.join("\t", fields);
    }

    private static double worst(DataInputStream input, int seed, Task task, int partition) throws IOException {
        double maximum = 0;
        for (double y : targets(seed, task, partition, points(seed, task, partition))) {
            double prediction = input.readDouble();
            double error = Double.isFinite(prediction)
                    ? Math.abs(prediction - y) / Math.max(1, Math.abs(y)) : Double.POSITIVE_INFINITY;
            maximum = Math.max(maximum, error);
        }
        return maximum;
    }
}
