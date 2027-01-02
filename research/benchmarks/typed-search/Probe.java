import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.SearchFlow;
import de.regelsuche.math.algorithms.scientific.SearchScript;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.BiFunction;

public final class Probe {
    private static final com.sun.management.OperatingSystemMXBean OS =
            (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private static final int CAP = 4000;
    private static final int SLICE = 1500;
    private static final List<String> OPERATIONS = List.of("structure", "polynomial", "partition");

    private record Task(String name, double[][] x, double[] y, double[][] test) {}
    private record Method(String name, BiFunction<double[][], double[], ScientificFormula> fit) {}
    private record Trial(double[] fitted, double[] predicted, long cpuNanos) {}

    private static double[][] read(Path path) throws IOException {
        return Files.readAllLines(path).stream()
                .map(line -> Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble).toArray())
                .toArray(double[][]::new);
    }

    private static Task load(Path file) throws IOException {
        var training = read(file);
        int p = training[0].length - 1;
        var x = Arrays.stream(training).map(row -> Arrays.copyOf(row, p)).toArray(double[][]::new);
        var y = Arrays.stream(training).mapToDouble(row -> row[p]).toArray();
        return new Task(file.getFileName().toString(), x, y, read(Path.of("test").resolve(file.getFileName())));
    }

    private static Method script(String id, String body) {
        var program = SearchScript.parse("search experiment : Search := by\nbudget " + CAP + "\n" + body);
        return new Method(id, program::fit);
    }

    private static void pair(List<Method> methods, String id, String... steps) {
        var flow = new SearchFlow(CAP, Arrays.stream(steps).map(op -> new SearchFlow.Step(
                SearchFlow.Operation.valueOf(op.toUpperCase(java.util.Locale.ROOT)), SLICE)).toList());
        methods.add(new Method("java_" + id, (x, y) -> flow.fit(x, y).bestKnown().orElseThrow().formula()));
        var source = new StringBuilder();
        String input = "data";
        int index = 0;
        for (String step : steps) {
            String name = "stage" + index++;
            source.append("let ").append(name).append(" := ").append(step).append(' ')
                  .append(input).append(' ').append(SLICE).append('\n');
            input = name;
        }
        methods.add(script("dsl_" + id, source + "let winner := best " + input + "\nreturn winner"));
    }

    private static List<Method> methods() {
        var methods = new ArrayList<Method>();
        for (var op : OPERATIONS) pair(methods, op, op);
        pair(methods, "sp", "structure", "polynomial");
        pair(methods, "st", "structure", "partition");
        for (var op : OPERATIONS) {
            methods.add(script("res_" + op, """
                    let first := structure data %d
                    let base := best first
                    let errors := residuals data base
                    let extra := %s errors %d
                    let correction := best extra
                    let result := add base correction
                    return result
                    """.formatted(SLICE, op, SLICE)));
        }
        return methods;
    }

    private static long cpu() {
        long time = OS.getProcessCpuTime();
        if (time < 0) throw new IllegalStateException("Missing process CPU clock");
        return time;
    }

    private static Trial run(Task task, Method method) {
        long start = cpu();
        var model = method.fit.apply(task.x, task.y);
        double[] fitted = Arrays.stream(task.x).mapToDouble(model).toArray();
        double[] predicted = Arrays.stream(task.test).mapToDouble(model).toArray();
        long elapsed = cpu() - start;
        if (elapsed < 0 || elapsed > CAP * 1_000_000L) throw new IllegalStateException("CPU limit " + task.name);
        return new Trial(fitted, predicted, elapsed);
    }

    private static void predictions(List<Task> tasks, List<Method> methods, int run) throws IOException {
        try (var writer = Files.newBufferedWriter(Path.of("predictions" + run + ".csv"))) {
            var order = new ArrayList<>(methods);
            var random = new Random(9000L + run);
            for (var task : tasks) {
                Collections.shuffle(order, random);
                var trials = new java.util.HashMap<Method, Trial>();
                for (var method : order) trials.put(method, run(task, method));
                for (int j = 0; j < methods.size(); j++) {
                    var current = methods.get(j);
                    var trial = trials.get(current);
                    if (current.name.startsWith("dsl_")) {
                        var ref = trials.get(methods.get(j - 1));
                        if (!Arrays.equals(trial.fitted, ref.fitted) || !Arrays.equals(trial.predicted, ref.predicted))
                            throw new IllegalStateException(task.name + " " + current.name);
                    }
                    writer.write(task.name + "," + current.name + "," + trial.cpuNanos);
                    for (double value : trial.predicted) writer.write("," + value);
                    writer.newLine();
                }
            }
        }
    }

    // Precompiled plans, alternate first position. No parsing or file access inside a batch.
    private static void timing(List<Task> tasks, List<Method> methods, int run) throws IOException {
        try (BufferedWriter out = Files.newBufferedWriter(Path.of("time" + run + ".csv"))) {
            for (int batch = 0; batch < 4; batch++) {
                for (int pos = 0; pos <= 1; pos++) {
                    int arm = (pos + batch + run) % 2;
                    int hash = 1;
                    long start = cpu();
                    for (var task : tasks) {
                        for (int j = arm; j < 10; j += 2) {
                            var result = run(task, methods.get(j));
                            hash = 31 * hash + Arrays.hashCode(result.predicted);
                        }
                    }
                    out.write(run + "," + batch + "," + pos + "," + arm + "," + (cpu() - start) + "," + hash);
                    out.newLine();
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        int run = Integer.parseInt(args[0]);
        var tasks = new ArrayList<Task>();
        try (var files = Files.list(Path.of("train"))) {
            for (var file : files.sorted().toList()) tasks.add(load(file));
        }
        Collections.shuffle(tasks, new Random(2030L + run));
        var methods = methods();
        for (int i = 0; i < 10; i++) {
            for (var method : methods) run(tasks.get(i), method);
        }
        predictions(tasks, methods, run);
        timing(tasks, methods, run);
    }
}
