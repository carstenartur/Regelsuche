import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import javax.tools.ToolProvider;

/** Standalone Java 25 runner; all measurements are serial, in distinct JVMs. */
final class RunQualification {
    private static final String REVISION = "d3c481dc69471e0c47ff6f67f33d53bde941675e";
    private record Job(int arm, int[] geometry, int seed) {}
    private RunQualification() {}

    public static void main(String[] args) throws Exception {
        if (args.length == 1) {
            summary(Path.of(args[0])).forEach(System.out::println);
            return;
        }
        if (args.length != 3) throw new IllegalArgumentException("Usage: repoRoot cleanUpstream outputDirectory");
        Path root = Path.of(args[0]).toAbsolutePath();
        Path upstream = Path.of(args[1]).toAbsolutePath();
        Path folder = Path.of(args[2]).toAbsolutePath();
        if (!REVISION.equals(git(upstream, "rev-parse", "HEAD"))
                || !git(upstream, "status", "--porcelain", "--untracked-files=all").isEmpty()) {
            throw new IllegalArgumentException("Expected clean pinned upstream checkout " + REVISION);
        }
        Files.createDirectories(folder);
        String processor = System.getProperty("os.arch");
        Path cpuInfo = Path.of("/proc/cpuinfo");
        if (Files.isReadable(cpuInfo)) {
            try (var lines = Files.lines(cpuInfo)) {
                processor += " " + lines.filter(line -> line.startsWith("model name") || line.startsWith("CPU part"))
                        .findFirst().orElse("");
            }
        }
        Files.writeString(folder.resolve("host.txt"), System.getProperty("java.vm.name") + " "
                + Runtime.version() + "\n" + processor + "\n", StandardCharsets.UTF_8);
        Path result = folder.resolve("forks.csv");
        Files.createFile(result);
        Path classes = Files.createTempDirectory(folder, "classes-");
        Path study = root.resolve("research/benchmarks/backblaze-packed-parity");
        String sep = java.io.File.pathSeparator;
        String sourcePath = String.join(sep, root.resolve("regelsuche-core/src/main/java").toString(),
                root.resolve("regelsuche-math-algorithms/src/main/java").toString(),
                root.resolve("regelsuche-optimization-sdk/src/main/java").toString(),
                upstream.resolve("src/main/java").toString());
        int compiled = ToolProvider.getSystemJavaCompiler().run(null, null, null, "--release", "25", "-d",
                classes.toString(), "-sourcepath", sourcePath, study.resolve("PackedCodingLoop.java").toString(),
                study.resolve("ParityQualification.java").toString(), study.resolve("AdapterChecks.java").toString());
        if (compiled != 0) throw new IllegalStateException("Compilation failed");
        int[][] geometries = {{17,3,200000,0},{17,3,4096,7},{10,4,1048576,13}};
        List<Job> jobs = new ArrayList<>();
        for (int[] geometry : geometries) {
            for (int arm = 0; arm < 13; arm++) {
                for (int fork = 0; fork < 3; fork++) jobs.add(new Job(arm, geometry, 4107 + fork));
            }
        }
        Collections.shuffle(jobs, new Random(4711));
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var controls = new ProcessBuilder(java, "-XX:-UsePerfData", "-cp", classes.toString(),
                "qualification.AdapterChecks").inheritIO().start();
        if (controls.waitFor() != 0) throw new IllegalStateException("Adapter semantic checks failed");
        try (var csv = Files.newBufferedWriter(result, StandardCharsets.UTF_8)) {
            csv.write("arm,name,data,parity,bytes,seed,firstCallNs,medianMBps,w1,w2,w3,w4,w5\n");
            for (Job job : jobs) {
                int[] g = job.geometry();
                var process = new ProcessBuilder(java,"-XX:-UsePerfData","-Xms96m","-Xmx256m","-XX:ActiveProcessorCount=2","-cp",
                        classes.toString(),"qualification.ParityQualification",Integer.toString(job.arm()),
                        Integer.toString(g[0]),Integer.toString(g[1]),Integer.toString(g[2]),Integer.toString(g[3]),
                        Integer.toString(job.seed()),"200").redirectError(ProcessBuilder.Redirect.INHERIT).start();
                String row = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                if (process.waitFor() != 0 || row.lines().count() != 1) throw new IllegalStateException("Bad fork " + job);
                csv.write(row);
                csv.flush();
            }
        }
        List<String> report = summary(result);
        Files.write(folder.resolve("summary.tsv"), report, StandardCharsets.UTF_8);
        report.forEach(System.out::println);
    }

    private static List<String> summary(Path csv) throws IOException {
        var geometryNames = List.of("17+3/200000","17+3/4096","10+4/1048576");
        Map<String, double[][]> rates = new HashMap<>();
        var names = new String[13];
        for (String geometry : geometryNames) rates.put(geometry, new double[13][3]);
        for (String row : Files.readAllLines(csv, StandardCharsets.UTF_8).stream().skip(1).toList()) {
            String[] fields = row.split(",");
            int arm = Integer.parseInt(fields[0]);
            String geometry = fields[2] + "+" + fields[3] + "/" + fields[4];
            int fork = Integer.parseInt(fields[5]) - 4107;
            double[] windows = Arrays.stream(fields, 8, 13).mapToDouble(Double::parseDouble).sorted().toArray();
            double median = Double.parseDouble(fields[7]);
            if (fields.length != 13 || median != windows[2] || !Double.isFinite(median) || median <= 0
                    || rates.get(geometry)[arm][fork] != 0 || (names[arm] != null && !names[arm].equals(fields[1]))) {
                throw new IllegalArgumentException("Invalid or repeated qualification row: " + row);
            }
            names[arm] = fields[1];
            rates.get(geometry)[arm][fork] = median;
        }
        List<String> lines = new ArrayList<>();
        lines.add("geometry\tfastestOriginal\toriginalMin\toriginalMedian\toriginalMax"
                + "\tpackedMin\tpackedMedian\tpackedMax\tratio\tabove15PercentAndDisjoint");
        for (String geometry : geometryNames) {
            double[][] arms = rates.get(geometry);
            int best = 0;
            for (int arm = 0; arm < arms.length; arm++) {
                Arrays.sort(arms[arm]);
                if (arms[arm][0] <= 0) throw new IllegalArgumentException("Incomplete forks at " + geometry);
                if (arm < 12 && arms[arm][1] > arms[best][1]) best = arm;
            }
            var original = arms[best];
            var packed = arms[12];
            double ratio = packed[1] / original[1];
            lines.add(String.format(Locale.ROOT,"%s\t%s\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%b",
                    geometry,names[best],original[0],original[1],original[2],packed[0],packed[1],packed[2],
                    ratio,ratio >= 1.15 && packed[0] > original[2]));
        }
        return lines;
    }

    private static String git(Path dir, String... args) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("git","-C",dir.toString()));
        Collections.addAll(command,args);
        var process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        String response = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (process.waitFor() != 0) throw new IOException("Unable to inspect checkout");
        return response.strip();
    }
}
