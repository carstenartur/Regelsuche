import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import javax.tools.ToolProvider;

/** Standalone Java 25 runner; all measurements are serial, in distinct JVMs. */
final class RunQualification {
    private static final String REVISION = "d3c481dc69471e0c47ff6f67f33d53bde941675e";
    private record Job(int arm, int[] geometry, int seed) {}
    private RunQualification() {}

    public static void main(String[] args) throws Exception {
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
