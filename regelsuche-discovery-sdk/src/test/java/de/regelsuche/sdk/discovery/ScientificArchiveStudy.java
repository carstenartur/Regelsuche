package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive.Unit;
import java.util.ArrayList;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** One single-threaded arm of the prospective comparison. CI and the Maven worker use the SDK entry point. */
public final class ScientificArchiveStudy {
    private static final EquationSearchOptions OPTIONS = EquationSearchOptions.standard();
    private static final Unit BASE = new Unit("measurement", 1, 0);
    private static final List<Unit> CHANGED = List.of(new Unit("measurement", .01, 3),
            new Unit("measurement", 10, -2), new Unit("measurement", 2, 1), new Unit("measurement", .25, -5));

    private ScientificArchiveStudy() {}

    static double source(int seed, int kind, double u, double v, double w) {
        return switch (kind) {
            case 0 -> (.75 + new SplittableRandom(seed).nextDouble(.75)) * u * v + Math.sin(w);
            case 1 -> u + v + w;
            case 2 -> u * u + w;
            case 3 -> u * v - .4 * w;
            default -> throw new IllegalArgumentException("unknown source");
        };
    }

    private static double[][] rows(long seed, int n, int width, double extent) {
        var random = new SplittableRandom(seed);
        double[][] x = new double[n][width];
        for (var row : x) for (int col = 0; col < width; col++) row[col] = random.nextDouble(-extent, extent);
        return x;
    }

    static EquationSearchOptions acquire(int seed, String arm, boolean changed) {
        if (arm.equals("cold")) return OPTIONS;
        if (!arm.equals("mixed") && !arm.equals("irrelevant")) throw new IllegalArgumentException("unknown arm");
        var entries = new ArrayList<ScientificLawArchive.Entry>();
        for (int kind : List.of(arm.equals("mixed") ? 0 : 3, 1, 2)) {
            var x = rows(seed * 15887L + kind, 128, 3, 1.4);
            var y = Arrays.stream(x).mapToDouble(r -> source(seed, kind, r[0], r[1], r[2])).toArray();
            var learned = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, OPTIONS);
            var units = Collections.nCopies(3, changed ? BASE : Unit.ANONYMOUS);
            ScientificLawArchive.Entry.from("run-" + kind, units, learned).ifPresent(entries::add);
        }
        Collections.rotate(entries, seed % entries.size());
        return withArchive(new ScientificLawArchive(entries), changed);
    }

    private static EquationSearchOptions withArchive(ScientificLawArchive archive, boolean changed) {
        var target = changed ? CHANGED : Collections.nCopies(4, Unit.ANONYMOUS);
        return OPTIONS.withTransferArchive(new ScientificLawArchive.Query(archive, target, 24, 4));
    }

    private record Data(double[][] x, double[] y) {}

    private static Data observations(int seed, long stream, int task, int count, double extent, boolean changed) {
        double[][] x = rows(stream, count, 4, extent);
        double[] y = new double[count];
        int[] cols = {0, 1, 2, 3};
        var permutation = new SplittableRandom(seed);
        for (int i = cols.length - 1; i > 0; i--) {
            int j = permutation.nextInt(i + 1);
            int swap = cols[i]; cols[i] = cols[j]; cols[j] = swap;
        }
        var noise = new SplittableRandom(stream + 7);
        for (int i = 0; i < count; i++) {
            var r = x[i];
            double shape = source(seed, 0, r[cols[0]], r[cols[1]], r[cols[2]]);
            y[i] = switch (task) {
                case 0 -> Math.sin(shape);
                case 1 -> Math.tanh(shape);
                case 2 -> shape * r[cols[3]];
                case 3 -> Math.sqrt(Math.abs(shape));
                case 4 -> r[cols[0]] * r[cols[2]];
                case 5 -> noise.nextDouble(-1, 1);
                default -> throw new IllegalArgumentException("unknown task");
            };
            if (changed) {
                for (int j = 0; j < r.length; j++) r[j] = (r[j] - CHANGED.get(j).offset()) / CHANGED.get(j).scale();
            }
        }
        return new Data(x, y);
    }

    /** Arguments are seed, archive arm, changed-unit flag, and target index. */
    public static void main(String[] args) throws Exception {
        int seed = Integer.parseInt(args[0]);
        String arm = args[1];
        boolean changed = Boolean.parseBoolean(args[2]);
        int task = Integer.parseInt(args[3]);
        if (args.length == 6 && args[4].equals("save")) {
            long started = System.nanoTime();
            var archive = acquire(seed, arm, changed).archiveQuery().map(ScientificLawArchive.Query::archive)
                    .orElseGet(() -> new ScientificLawArchive(List.of()));
            Files.write(Path.of(args[5]), RegelsucheDiscovery.encodeLawArchive(archive));
            System.out.println(System.nanoTime() - started);
            return;
        }
        long stream = seed * 48589L + 19L * task;
        var train = observations(seed, stream, task, 48, 1.4, changed);
        long start = System.nanoTime();
        EquationSearchOptions options;
        long sourceTime = 0;
        if (args.length == 7 && args[4].equals("load")) {
            sourceTime = Long.parseLong(args[6]);
            var archive = RegelsucheDiscovery.decodeLawArchive(Files.readAllBytes(Path.of(args[5])));
            options = arm.equals("cold") ? OPTIONS : withArchive(archive, changed);
        } else {
            options = acquire(seed, arm, changed);
        }
        long queryStart = System.nanoTime();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(), options);
        long end = System.nanoTime();
        var model = result.best().orElseThrow().model();
        var check = observations(seed, stream + 1, task, 256, 2.8, changed);
        double worst = 0;
        for (int i = 0; i < check.y().length; i++) {
            double truth = check.y()[i];
            worst = Math.max(worst, Math.abs(model.predict(check.x()[i]) - truth) / Math.max(1, Math.abs(truth)));
        }
        System.out.println(String.join("\t", Integer.toString(seed), arm, Boolean.toString(changed),
                Integer.toString(task), Long.toString(sourceTime + queryStart - start), Long.toString(end - queryStart),
                Double.toString(worst), Boolean.toString(worst <= 1e-6 && sourceTime + end - start <= 45_000_000_000L),
                model.family(), model.expression()));
    }
}
