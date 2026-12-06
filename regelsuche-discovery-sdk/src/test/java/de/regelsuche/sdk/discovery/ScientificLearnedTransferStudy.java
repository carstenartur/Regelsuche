package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/** Isolated SDK worker for the preregistered transfer comparison. Writes predictions without final labels. */
public final class ScientificLearnedTransferStudy {
    enum Arm { BASE, RESIDUAL, LEARNED }
    enum Task {
        SOURCE(0), PRODUCT(1), COSINE(2), ENVELOPE(3), RECIPROCAL(4), CALIBRATION(5), INDEPENDENT(6), NOISE(7),
        MIXED_SOURCE(0), LINEAR_DRIFT(1), QUADRATIC_BACKGROUND(2), RATIONAL_NUISANCE(3),
        SATURATION(4), RESCALE(5), OTHER(6), WHITE_NOISE(7);

        final int streamIndex;
        Task(int streamIndex) { this.streamIndex = streamIndex; }
        boolean isSource() { return streamIndex == 0; }
    }

    enum Panel {
        FIRST(List.of(1709, 5749, 9811), List.of(Task.SOURCE, Task.PRODUCT, Task.COSINE, Task.ENVELOPE,
                Task.RECIPROCAL, Task.CALIBRATION, Task.INDEPENDENT, Task.NOISE)),
        FOLLOW_UP(List.of(3583, 8663, 12703), List.of(Task.MIXED_SOURCE, Task.LINEAR_DRIFT,
                Task.QUADRATIC_BACKGROUND, Task.RATIONAL_NUISANCE, Task.SATURATION, Task.RESCALE,
                Task.OTHER, Task.WHITE_NOISE));

        final List<Integer> seeds;
        final List<Task> tasks;
        Panel(List<Integer> seeds, List<Task> tasks) {
            this.seeds = seeds;
            this.tasks = tasks;
        }
    }

    static final int CHECK_POINTS = 256;
    static final long CPU_LIMIT_NS = 45_000_000_000L;
    static final long WALL_LIMIT_NS = 180_000_000_000L;
    private static final int SOURCE_ROWS = 240;
    private static final int TARGET_ROWS = 36;
    private static final long START = System.nanoTime();

    private ScientificLearnedTransferStudy() {}

    static long streamSeed(int seed, Task task, int partition) {
        return 100_000L * seed + 100L * task.streamIndex + partition;
    }

    static double[][] points(int seed, Task task, int partition) {
        int n = partition == 0 ? (task.isSource() ? SOURCE_ROWS : TARGET_ROWS) : CHECK_POINTS;
        double[][] rows = new double[n][3];
        var random = new SplittableRandom(streamSeed(seed, task, partition));
        double extent = partition == 2 ? 2.6 : 1.4;
        for (double[] row : rows) {
            do {
                for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(-extent, extent);
            } while (partition == 2 && inside(row));
        }
        return rows;
    }

    static boolean inside(double[] row) {
        return Arrays.stream(row).allMatch(value -> value >= -1.4 && value < 1.4);
    }

    static double[] targets(int seed, Task task, int partition, double[][] rows) {
        double a = 0.75 + new SplittableRandom(seed).nextDouble(0.75);
        var noise = new SplittableRandom(streamSeed(seed, task, partition) + 10_000_000L);
        double[] targets = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            double x = rows[i][0];
            double y = rows[i][1];
            double z = rows[i][2];
            double f = a * z * z + Math.sin(x + y);
            double g = a * x * y + Math.sin(z);
            targets[i] = switch (task) {
                case SOURCE -> f;
                case PRODUCT -> f + 0.65 * x * y;
                case COSINE -> f - 0.8 * Math.cos(z);
                case ENVELOPE -> (1 + 0.3 * x) * f;
                case RECIPROCAL -> 1 / (2 + f);
                case CALIBRATION -> 1.6 * f - 0.45;
                case INDEPENDENT -> 0.3 + y * y + Math.cos(z - x);
                case NOISE, WHITE_NOISE -> noise.nextDouble(-1, 1);
                case MIXED_SOURCE -> g;
                case LINEAR_DRIFT -> g + 0.55 * y;
                case QUADRATIC_BACKGROUND -> g - 0.4 * x * x;
                case RATIONAL_NUISANCE -> g + 0.25 * z / (2.9 + y);
                case SATURATION -> Math.tanh(g);
                case RESCALE -> 1.75 * g + 0.225;
                case OTHER -> x * y + 0.5 * z * z;
            };
        }
        return targets;
    }

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args[0]);
        Arm arm = Arm.valueOf(args[1]);
        int seed = Integer.parseInt(args[2]);
        var clock = ManagementFactory.getThreadMXBean();
        if (!clock.isCurrentThreadCpuTimeSupported()) throw new IllegalStateException("Thread CPU unavailable");
        if (!clock.isThreadCpuTimeEnabled()) clock.setThreadCpuTimeEnabled(true);
        EquationSearchOptions options = EquationSearchOptions.standard();
        if (arm != Arm.BASE) options = options.withResidualRefinement();
        for (Task task : Panel.valueOf(args[3]).tasks) {
            if (task.isSource() && arm != Arm.LEARNED) continue;
            var x = points(seed, task, 0);
            var y = targets(seed, task, 0, x);
            long cpuStart = clock.getCurrentThreadCpuTime();
            long start = System.nanoTime();
            EquationSearchResult fit = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
            long wall = System.nanoTime() - start;
            long cpu = clock.getCurrentThreadCpuTime() - cpuStart;
            var best = fit.best().map(ranked -> ranked.model());
            if (task.isSource()) options = options.withPrior(fit);
            if (!task.isSource() && best.isPresent()) {
                writePredictions(dir, seed, task, best.orElseThrow());
            }
            String meta = String.join("\t", Integer.toString(fit.ranked().size()), Long.toString(wall),
                    Long.toString(cpu), best.map(EquationModel::family).orElse(""),
                    best.map(EquationModel::expression).orElse(""));
            Files.writeString(dir.resolve(task + ".tmp"), meta, StandardCharsets.UTF_8);
            long processCpu = ProcessHandle.current().info().totalCpuDuration().orElseThrow().toNanos();
            long elapsed = System.nanoTime() - START;
            if (processCpu > CPU_LIMIT_NS || elapsed > WALL_LIMIT_NS) {
                Files.writeString(dir.resolve("budget"), processCpu + "\t" + elapsed, StandardCharsets.UTF_8);
                return;
            }
            Files.writeString(dir.resolve(task + ".tmp"), "\t" + processCpu + "\t" + elapsed,
                    StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
            Files.move(dir.resolve(task + ".tmp"), dir.resolve(task + ".frozen"), StandardCopyOption.ATOMIC_MOVE);
        }
    }

    private static void writePredictions(Path dir, int seed, Task task, EquationModel model) throws IOException {
        try (var out = new DataOutputStream(Files.newOutputStream(dir.resolve(task + ".predictions")))) {
            for (int partition = 1; partition <= 2; partition++) {
                for (double[] row : points(seed, task, partition)) out.writeDouble(model.predict(row));
            }
        }
    }
}
