package de.regelsuche.quality.aggregate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.eclipse.jgit.internal.storage.pack.PackWriter;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.utility.MountableFile;

/** Qualify the packaged App against the frozen corpus using independent offline validators. */
class MavenMacroEvidenceIT {
    private static final String WORK = "/verification/";
    private static final Set<String> STAGES = Set.of(
            "candidate-independent-execution-foundation", "candidate-independent-case-corpus",
            "candidate-independent-reusable-macro-batch", "downstream-task-stream",
            "paired-task-utility", "macro-candidate-panel");

    @Test
    @Timeout(1100)
    void packagedApplicationReplaysFrozenMacros(@TempDir Path temp) throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot")).toRealPath();
        String version = System.getProperty("regelsuche.productVersion");
        Instant start = Instant.parse(System.getProperty("regelsuche.reactorStart"));
        Path zip = root.resolve("app/target/regelsuche-" + version + ".zip");
        assertTrue(Files.isRegularFile(zip, LinkOption.NOFOLLOW_LINKS));
        assertTrue(!Files.getLastModifiedTime(zip).toInstant().isBefore(start), "stale distribution");
        Path pack = temp.resolve("commits.pack");
        String revision = commitHistory(root, pack);
        Path output = root.resolve("regelsuche-quality-aggregate/target/reports/macro-protocols");
        MavenScriptEvidenceIT.freshDirectory(output);
        var image = new ImageFromDockerfile().withFileFromPath("Dockerfile", root.resolve("Dockerfile.maven-verification"));
        try (var worker = new GenericContainer<>(image).withNetworkMode("none")
                .withStartupTimeout(Duration.ofMinutes(5)).withWorkingDirectory(WORK)) {
            for (String path : List.of("scripts", "docs/schemas", "research/benchmarks/candidate-independent",
                    "app/src/main/java/de/regelsuche/benchmark")) {
                worker.withCopyFileToContainer(MountableFile.forHostPath(root.resolve(path)), WORK + path);
            }
            worker.withCopyFileToContainer(MountableFile.forHostPath(pack), WORK + "commits.pack");
            worker.withCopyFileToContainer(MountableFile.forHostPath(zip), WORK + "distribution.zip");
            worker.start();
            var process = worker.execInContainer("python", "-B", "scripts/run-maven-macro-verification.py",
                    "--revision", revision, "--version", version);
            Files.writeString(output.resolve("worker.log"), process.getStdout() + process.getStderr());
            assertEquals(0, process.getExitCode(), process::getStderr);
            collectEvidence(worker, output);
            new ObjectMapper().writeValue(output.resolve("inputs.json").toFile(), java.util.Map.of(
                    "revision", revision, "version", version, "appZipSha256", sha256(zip),
                    "commitPackSha256", sha256(pack)));
        }
    }

    private static String sha256(Path path) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        try (var input = new java.security.DigestInputStream(Files.newInputStream(path), digest)) {
            input.transferTo(java.io.OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /** Preserve real Git ancestry without sending local configuration, remotes, trees or file contents. */
    static String commitHistory(Path root, Path pack) throws IOException {
        try (var repository = new FileRepositoryBuilder().setWorkTree(root.toFile())
                    .setMustExist(true).build();
             var walk = new RevWalk(repository);
             var writer = new PackWriter(repository);
             var stream = Files.newOutputStream(pack)) {
            var head = walk.parseCommit(repository.resolve("HEAD"));
            walk.markStart(head);
            for (var commit : walk) writer.addObject(commit);
            writer.writePack(NullProgressMonitor.INSTANCE, NullProgressMonitor.INSTANCE, stream);
            return head.name();
        }
    }

    private static void collectEvidence(GenericContainer<?> worker, Path output) throws Exception {
        Path index = output.resolve("verified.json");
        worker.copyFileFromContainer(WORK + "macro-reports/verified.json", index.toString());
        var hashes = new ObjectMapper().readTree(index.toFile());
        assertEquals(STAGES.size(), hashes.size());
        for (String name : STAGES) {
            Path report = output.resolve(name + ".json");
            worker.copyFileFromContainer(WORK + "macro-reports/" + name + "/verification/verification.json",
                    report.toString());
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(report));
            assertEquals(hashes.required(name).textValue(), HexFormat.of().formatHex(digest));
            if (Set.of("candidate-independent-reusable-macro-batch", "paired-task-utility",
                    "macro-candidate-panel").contains(name)) {
                for (String run : List.of("first", "second")) {
                    worker.copyFileFromContainer(WORK + "macro-reports/" + name + "/" + run + "/run.json",
                            output.resolve(name + "-" + run + ".json").toString());
                }
                assertEquals(-1L, Files.mismatch(output.resolve(name + "-first.json"),
                        output.resolve(name + "-second.json")));
            }
        }
    }
}
