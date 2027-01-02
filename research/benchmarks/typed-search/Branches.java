import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.SearchFlow;
import de.regelsuche.math.algorithms.scientific.SearchScript;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Compare recomputation, resumption and hand-written sharing on the same three residual plans. */
public final class Branches {
    private static final com.sun.management.OperatingSystemMXBean OS =
            (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private static final List<String> OPERATIONS = List.of("structure", "polynomial", "partition");
    private static final List<SearchScript> SCRIPTS = OPERATIONS.stream().map(op -> SearchScript.parse("""
            search experiment : Search := by
            budget 4000
            let first := structure data 1500
            let base := best first
            let errors := residuals data base
            let extra := %s errors 1500
            let correction := best extra
            let result := add base correction
            return result
            """.formatted(op))).toList();
    private static final List<SearchFlow> JAVA = OPERATIONS.stream()
            .map(op -> SearchFlow.parse("fit all 4000\n" + op + " 1500")).toList();
    private record Task(double[][] x, double[] y, double[][] test) {}
    private record Result(List<double[]> outputs, long nanos) {}

    private static double[][] read(Path path) throws IOException {
        return Files.readAllLines(path).stream()
                .map(line -> Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble).toArray())
                .toArray(double[][]::new);
    }

    private static List<ScientificFormula> manual(Task t) {
        var base = JAVA.getFirst().fit(t.x, t.y).bestKnown().orElseThrow().formula();
        var errors = t.y.clone();
        for (int i = 0; i < errors.length; i++) errors[i] -= base.applyAsDouble(t.x[i]);
        return JAVA.stream().map(p -> base.add(p.fit(t.x, errors).bestKnown().orElseThrow().formula())).toList();
    }

    private static List<ScientificFormula> resume(Task t) {
        var start = SCRIPTS.getFirst().debug(t.x, t.y);
        start.runUntil(Set.of(6));
        var shared = start.checkpoint();
        return SCRIPTS.stream().map(p -> shared.resume(p).finish()).toList();
    }

    private static Result run(Task t, int arm) {
        long start = OS.getProcessCpuTime();
        var models = switch (arm) {
            case 0 -> SCRIPTS.stream().map(p -> p.fit(t.x, t.y)).toList();
            case 1 -> resume(t);
            case 2 -> manual(t);
            default -> throw new IllegalArgumentException();
        };
        var outputs = models.stream().map(m -> Arrays.stream(t.test).mapToDouble(m).toArray()).toList();
        long elapsed = OS.getProcessCpuTime() - start;
        if (start < 0 || elapsed < 0 || elapsed > 12_000_000_000L) throw new IllegalStateException("CPU budget");
        return new Result(outputs, elapsed);
    }

    public static void main(String[] args) throws IOException {
        var tasks = new ArrayList<Task>();
        try (var files = Files.list(Path.of("train"))) {
            for (var file : files.sorted().toList()) {
                var xy = read(file);
                int p = xy[0].length - 1;
                tasks.add(new Task(Arrays.stream(xy).map(row -> Arrays.copyOf(row, p)).toArray(double[][]::new),
                        Arrays.stream(xy).mapToDouble(row -> row[p]).toArray(), read(Path.of("test").resolve(file.getFileName()))));
            }
        }
        if (tasks.size() != 154) throw new IllegalStateException("Missing inputs");
        int seed = Integer.parseInt(args[0]);
        Collections.shuffle(tasks, new Random(seed));
        for (int batch = -1; batch < 3; batch++) {
            var totals = new long[3];
            for (int i = 0; i < tasks.size(); i++) {
                var task = tasks.get(i);
                Result previous = null;
                for (int pos = 0; pos < 3; pos++) {
                    int arm = (i + batch + seed + pos) % 3;
                    var result = run(task, arm);
                    if (previous != null && !Arrays.deepEquals(previous.outputs.toArray(), result.outputs.toArray()))
                        throw new IllegalStateException("Pair mismatch");
                    totals[arm] += result.nanos;
                    previous = result;
                }
            }
            if (batch >= 0) System.out.println(seed + "," + batch + "," + totals[0] + "," + totals[1] + "," + totals[2]);
        }
    }
}
