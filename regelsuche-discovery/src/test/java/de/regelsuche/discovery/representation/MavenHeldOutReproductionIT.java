package de.regelsuche.discovery.representation;

import static de.regelsuche.discovery.representation.MavenHeldOutReceipt.*;
import static de.regelsuche.discovery.representation.TargetFreeHeldOutContainerReproductionVerifier.PLATFORM;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Product checkout only. Every attempt builds its own source archive and uses the ID from that build. */
final class MavenHeldOutReproductionIT {
    private static final String HEAP = "-Xmx768m";
    private static final String RUNNER = TargetFreeHeldOutMatrixRunner.class.getName();
    private static final String CONTAINER_CP = "/workspace/regelsuche-release/target/dependency/*";
    private static final String LABEL = "org.opencontainers.image.revision";

    @Test
    void reproduce(@TempDir Path temporary) throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot")).toRealPath();
        Path report = Path.of(System.getProperty("regelsuche.heldOutReports")).toAbsolutePath().normalize();
        if (!report.equals(root.resolve("regelsuche-discovery/target/reports/held-out-reproduction-v2"))) {
            throw new IllegalArgumentException("Unexpected evidence directory");
        }
        prepare(root, report);
        requireEnvironment(root);
        var commands = new Commands(root, temporary.resolve("command.txt"));
        String revision = commands.capture("git", "rev-parse", "HEAD");
        String configured = System.getenv("REGELSUCHE_AUTHORITY_GITHUB_SHA");
        requireRevision(revision, configured);
        commands.run("git", "diff", "--quiet", revision, "--");
        if (configured == null && !commands.capture("git", "status", "--porcelain", "--untracked-files=normal").isEmpty()) {
            throw new IllegalStateException("Start held-out reproduction in a clean checkout");
        }
        for (String name : List.of("host-a", "host-b")) {
            commands.run(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                HEAP, "-cp", System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
                RUNNER, revision, report.resolve(name).toString());
        }
        String id = commands.build(temporary.resolve("context"), report, revision);
        commands.runOffline(id, revision, report);
        MavenHeldOutReceipt.write(root, report, revision, id);
        System.out.println("heldOutReproductionV2=" + report.resolve(MANIFEST));
    }

    private static void prepare(Path root, Path report) throws IOException {
        Files.createDirectories(report);
        if (!report.toRealPath().equals(report) || !report.startsWith(root)) {
            throw new IllegalArgumentException("Unsafe evidence directory");
        }
        try (var paths = Files.walk(report)) {
            for (var entry : paths.sorted(Comparator.reverseOrder()).toList()) {
                if (!entry.equals(report)) Files.delete(entry);
            }
        }
    }

    static void requireRevision(String actual, String configured) {
        if (!actual.matches("[0-9a-f]{40}") || configured != null && !actual.equals(configured)) {
            throw new IllegalArgumentException("Checkout does not match the authoritative source revision");
        }
    }

    static void requireInspection(String id, String revision, String inspection) {
        if (!inspection.equals(id + " " + PLATFORM + " reproducer " + revision)) {
            throw new IllegalStateException("Image identity, platform, user or revision mismatch");
        }
    }

    static void requireOfflineContainer(String id, String inspection) {
        if (!inspection.equals(id + " none 10001 java")) {
            throw new IllegalStateException("Unexpected image, network, user or entry point");
        }
    }

    static String[] buildCommand(Path context, Path iid, String revision) {
        return new String[] {"docker", "build", "--platform", PLATFORM, "--iidfile", iid.toString(),
            "--build-arg", "REGELSUCHE_REPOSITORY_REVISION=" + revision,
            "--label", LABEL + "=" + revision, "--target", "independent-reproduction", context.toString()};
    }

    static String[] createCommand(String id, String revision) {
        return new String[] {"docker", "create", "--pull", "never", "--network", "none",
            "--platform", PLATFORM, "--user", "10001", "--entrypoint", "java", id,
            HEAP, "-cp", CONTAINER_CP, RUNNER, revision, "/out"};
    }

    private record Commands(Path root, Path output) {
        String build(Path context, Path report, String revision) throws Exception {
            Path archive = Files.createDirectories(context.resolve("source")).resolve("regelsuche-source.tar.gz");
            run("git", "archive", "--format=tar.gz", "--prefix=regelsuche/", "--output=" + archive, revision);
            Files.copy(root.resolve(DEFINITION), context.resolve("Dockerfile"));
            Path iid = report.resolve(IMAGE_FILE);
            Files.deleteIfExists(iid);
            run(buildCommand(context, iid, revision));
            String id = imageId(report);
            String format = "{{.Id}} {{.Os}}/{{.Architecture}} {{.Config.User}} {{index .Config.Labels \"" + LABEL + "\"}}";
            requireInspection(id, revision, capture("docker", "image", "inspect", "--format", format, id));
            return id;
        }

        void runOffline(String id, String revision, Path report) throws Exception {
            String container = capture(createCommand(id, revision));
            if (!container.matches("[0-9a-f]{64}")) throw new IllegalStateException("Invalid container ID");
            try {
                requireOfflineContainer(id, inspect(container, "{{.Image}} {{.HostConfig.NetworkMode}} {{.Config.User}} {{.Path}}"));
                run("docker", "start", "--attach", container);
                if (!"exited 0".equals(inspect(container, "{{.State.Status}} {{.State.ExitCode}}"))) {
                    throw new IllegalStateException("Held-out runner did not exit successfully");
                }
                Path result = Files.createDirectory(report.resolve("container"));
                run("docker", "cp", container + ":/out/.", result.toString());
            } finally {
                run("docker", "rm", "--force", "--volumes", container);
            }
        }

        private String inspect(String container, String format) throws Exception {
            return capture("docker", "container", "inspect", "--format", format, container);
        }

        private String capture(String... args) throws Exception {
            execute(new ProcessBuilder(args).redirectOutput(output.toFile()));
            if (!Files.isRegularFile(output, LinkOption.NOFOLLOW_LINKS) || Files.size(output) > 1024) {
                throw new IOException("Invalid process identity output");
            }
            return Files.readString(output).strip();
        }

        void run(String... args) throws Exception {
            execute(new ProcessBuilder(args).redirectErrorStream(true).redirectOutput(output.toFile()));
        }

        private void execute(ProcessBuilder builder) throws Exception {
            Path diagnostics = output.resolveSibling("stderr.txt");
            Process process = builder.directory(root.toFile()).redirectError(diagnostics.toFile()).start();
            try {
                if (!process.waitFor(25, TimeUnit.MINUTES) || process.exitValue() != 0) {
                    var log = builder.redirectErrorStream() ? output : diagnostics;
                    try (var input = Files.newInputStream(log)) {
                        input.skipNBytes(Math.max(0, Files.size(log) - 4096));
                        String details = new String(input.readNBytes(4096), java.nio.charset.StandardCharsets.UTF_8);
                        throw new IOException("Held-out reproduction failed " + builder.command().getFirst()
                            + " " + builder.command().get(1) + System.lineSeparator() + details);
                    }
                }
            } finally {
                if (process.isAlive()) process.destroyForcibly();
            }
        }
    }
}
