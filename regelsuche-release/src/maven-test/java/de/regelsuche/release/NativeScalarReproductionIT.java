package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.ImageFromDockerfile;

/** Two independent clean host builds and a third build in the registered JDK/SymPy image. */
final class NativeScalarReproductionIT {
    private static final String MAIN = "de.regelsuche.benchmarks.ComparativeBenchmarkMain";
    private static final String REFERENCE = "scripts/sympy_rule_reference/reference.py";
    private static final String WORKER_REFERENCE = "/scalar/reference/reference.py";
    private static final String WORKER_CP = "/scalar/classes:/scalar/lib/*";
    private static final String DEPENDENCIES = "org.apache.maven.plugins:maven-dependency-plugin:3.8.1:";
    private static final HexFormat HEX = HexFormat.of();

    @Test
    void reproduce(@TempDir Path temporary) throws Exception {
        Path root = Path.of("..").toRealPath();
        Path reports = Files.createDirectories(Path.of("target/reports/native-scalar-reproduction").toAbsolutePath());
        Files.createDirectory(reports.resolve("diagnostics"));
        var identity = QualityCollectionCheckout.identity(root);
        assertFalse(identity.required("trackedChangesPresent").asBoolean(), "source must be clean");
        String revision = identity.required("revision").textValue();
        Path receipt = temporary.resolve("source.json");
        if (Files.exists(root.resolve(".git"))) QualityArchiveRegistration.write(root, receipt);
        else Files.copy(root.resolve(QualityArchiveRegistration.RECEIPT), receipt);
        JsonNode registration = QualityAcceptanceCollection.JSON.readTree(receipt.toFile());
        assertEquals(revision, registration.required("revision").textValue());
        Path archive = temporary.resolve("source.tar");
        FrozenPolynomialStudyContainer.packSource(root, archive, registration);
        // Verify the bytes which will enter the image before its build instructions run.
        Path first = extractSource(archive, receipt, temporary.resolve("first"), identity);
        Path second = extractSource(archive, receipt, temporary.resolve("second"), identity);
        Path maven = Path.of(System.getProperty("regelsuche.mavenHome")).toRealPath();
        var image = new ImageFromDockerfile().withFileFromPath("Dockerfile", first.resolve("Dockerfile.native-scalar"))
            .withFileFromPath("source.tar", archive)
            .withFileFromPath("requirements.txt", first.resolve("regelsuche-sympy-jmh/requirements.txt"))
            .withBuildArg("SCALAR_REVISION", revision);
        for (String part : List.of("bin/mvn", "bin/m2.conf", "boot", "conf/logging", "lib"))
            image.withFileFromPath("maven/" + part, maven.resolve(part));
        try (var worker = offlineWorker(image)) {
            String imageId = startWorker(worker);
            Files.writeString(reports.resolve("container-image-id.txt"), imageId + "\n");
            Files.writeString(reports.resolve("source-revision.txt"), revision + "\n");
            for (Path checkout : List.of(first, second)) {
                try (var reference = offlineWorker(image)) {
                    assertEquals(imageId, startWorker(reference), "reference must run the same immutable image");
                    runHost(reference, maven, checkout, reports, revision);
                }
            }
            runContainer(worker, temporary, reports, revision, imageId);
            verifyOutputs(reports, revision, imageId);
        }
    }

    private static GenericContainer<?> offlineWorker(ImageFromDockerfile image) {
        return new GenericContainer<>(image).withNetworkMode("none")
            .withEnv("PYTHONDONTWRITEBYTECODE", "1").withTmpFs(Map.of("/tmp", "rw,nosuid,size=32m,mode=1777"))
            .withCreateContainerCmdModifier(command -> {
                command.withUser("65534:65534");
                command.getHostConfig().withReadonlyRootfs(true);
            });
    }

    private static String startWorker(GenericContainer<?> worker) {
        worker.start();
        var inspection = worker.getContainerInfo();
        assertEquals("none", inspection.getHostConfig().getNetworkMode());
        assertEquals(Boolean.TRUE, inspection.getHostConfig().getReadonlyRootfs());
        String imageId = inspection.getImageId();
        assertTrue(imageId.matches("sha256:[0-9a-f]{64}"), imageId);
        return imageId;
    }

    private static void runHost(GenericContainer<?> worker, Path maven, Path checkout, Path reports, String revision) throws Exception {
        String name = checkout.getFileName().toString();
        String cp = hostBuild(maven, checkout, revision, reports.resolve(name + "-build.log"));
        Path script = checkout.resolve(REFERENCE);
        // The worker received this same tracked reference through the independent image build.
        assertEquals(HEX.formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(script))),
            run(worker, "sha256sum", WORKER_REFERENCE).split(" ", 2)[0]);
        var comparison = hostJava(checkout, cp, revision, "--native-scalar-comparison", script.toString(),
            revision, reports.resolve(name).toString(), "--reference-stdio")
            .redirectError(reports.resolve(name + "-comparison.log").toFile()).start();
        try {
            String request = comparison.inputReader(StandardCharsets.UTF_8).readLine();
            assertNotNull(request, "host exited before sending the source panel");
            // The request is a positional argument; the worker passes its bytes to the registered script.
            run(worker, "sh", "-eu", "-c", "printf '%s' \"$1\" | python /scalar/reference/reference.py --native-scalar-request > /tmp/response.json",
                "scalar-reference", request);
            byte[] response = readWorkerFile(worker, "/tmp/response.json", 65536);
            try (var toHost = comparison.getOutputStream()) { toHost.write(response); }
            complete(comparison, name + " host comparison");
        } finally { comparison.destroyForcibly(); }
        var diagnostic = hostJava(checkout, cp, revision, "--native-scalar-diagnostics", revision,
            reports.resolve("diagnostics/" + name + ".json").toString());
        complete(diagnostic.redirectErrorStream(true).redirectOutput(reports.resolve(name + "-diagnostics.log").toFile()).start(), name + " diagnostics");
    }

    private static void runContainer(GenericContainer<?> worker, Path temporary, Path reports, String revision, String imageId) throws Exception {
        run(worker, "mkdir", "-p", "/tmp/scalar-result/container");
        run(worker, "java", "-cp", WORKER_CP, MAIN, "--native-scalar-comparison", WORKER_REFERENCE, revision, "/tmp/scalar-result/container");
        run(worker, "env", "REGELSUCHE_SCALAR_DIAGNOSTICS_OCI_ID=" + imageId, "java", "-cp", WORKER_CP, MAIN,
            "--native-scalar-diagnostics", revision, "/tmp/scalar-result/diagnostics.json");
        Files.write(reports.resolve("diagnostics/container.json"),
            readWorkerFile(worker, "/tmp/scalar-result/diagnostics.json", 1024 * 1024));
        run(worker, "tar", "-czf", "/tmp/scalar-result.tar.gz", "-C", "/tmp/scalar-result", "container");
        Path bundle = temporary.resolve("result.tar.gz");
        Files.write(bundle, readWorkerFile(worker, "/tmp/scalar-result.tar.gz", 16 * 1024 * 1024));
        Path unpacked = reports.resolve("worker-output");
        Path tree = FrozenPolynomialStudyContainer.extract(bundle, unpacked, "container");
        Files.move(tree, reports.resolve("container"));
        Files.delete(unpacked);
    }

    // Docker's archive API does not expose this worker's private tmpfs. Read it inside the
    // running container, bounding bytes before encoding and comparing the source SHA-256.
    private static byte[] readWorkerFile(GenericContainer<?> worker, String path, int limit) throws Exception {
        String digest = run(worker, "sha256sum", path).split(" ", 2)[0];
        String encoded = run(worker, "sh", "-eu", "-c",
            "test -r \"$1\"; head -c \"$2\" -- \"$1\" | base64 -w0", "scalar-evidence", path, Integer.toString(limit + 1));
        return decodeWorkerFile(encoded, digest, limit);
    }

    static byte[] decodeWorkerFile(String encoded, String expectedDigest, int limit) throws Exception {
        if (encoded.length() > 4L * ((limit + 2L) / 3L))
            throw new IOException("encoded scalar evidence exceeds the transfer limit");
        byte[] bytes = Base64.getDecoder().decode(encoded);
        if (bytes.length == 0 || bytes.length > limit) throw new IOException("invalid scalar evidence size");
        if (!HEX.formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(expectedDigest))
            throw new IOException("scalar evidence differs from the worker bytes");
        return bytes;
    }

    static Path extractSource(Path archive, Path receipt, Path target, JsonNode identity) throws Exception {
        Files.createDirectory(target);
        try (var tar = new TarArchiveInputStream(Files.newInputStream(archive))) {
            for (var entry = tar.getNextEntry(); entry != null; entry = tar.getNextEntry()) {
                Path name = Path.of(entry.getName());
                if (!entry.isFile() || entry.isSymbolicLink() || entry.isLink() || name.isAbsolute()
                    || name.startsWith("..") || !name.equals(name.normalize())) throw new IOException("invalid source member " + name);
                Path file = target.resolve(name);
                Files.createDirectories(file.getParent());
                Files.copy(tar, file);
                if ((entry.getMode() & 0111) != 0 && !file.toFile().setExecutable(true, false))
                    throw new IOException("could not restore executable mode for " + name);
            }
        }
        Path copied = target.resolve(QualityArchiveRegistration.RECEIPT);
        Files.createDirectories(copied.getParent());
        Files.copy(receipt, copied);
        assertEquals(identity, QualityArchiveRegistration.identity(target), "extracted source differs from the Git commit");
        return target;
    }

    private static String hostBuild(Path maven, Path checkout, String revision, Path log) throws Exception {
        var build = new ProcessBuilder(maven.resolve("bin/mvn").toString(), "-B", "-ntp", "-pl", "regelsuche-benchmarks", "-am",
            "-Dmaven.repo.local=" + System.getProperty("regelsuche.localRepository"), "-DskipTests", "package",
            DEPENDENCIES + "build-classpath", "-DincludeScope=runtime", "-Dmdep.outputFile=target/native-scalar-classpath.txt")
            .directory(checkout.toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        build.environment().put("REGELSUCHE_PREPARATION_REVISION", revision);
        complete(build.start(), "archive reactor build, see " + log);
        Path output = checkout.resolve("regelsuche-benchmarks/target");
        return output.resolve("classes") + File.pathSeparator + Files.readString(output.resolve("native-scalar-classpath.txt")).strip();
    }

    private static ProcessBuilder hostJava(Path checkout, String cp, String revision, String... args) {
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin/java").toString(), "-cp", cp, MAIN));
        command.addAll(List.of(args));
        var process = new ProcessBuilder(command).directory(checkout.toFile());
        process.environment().put("REGELSUCHE_PREPARATION_REVISION", revision);
        return process;
    }

    private static void complete(Process process, String operation) throws Exception {
        try {
            assertTrue(process.waitFor(20, TimeUnit.MINUTES), operation + " timed out");
            assertEquals(0, process.exitValue(), operation);
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }

    private static String run(GenericContainer<?> worker, String... command) throws Exception {
        var result = worker.execInContainer(command);
        assertEquals(0, result.getExitCode(), () -> Arrays.toString(command) + "\n" + result.getStderr());
        return result.getStdout();
    }

    static void verifyOutputs(Path reports, String revision, String imageId) throws Exception {
        var reference = checksums(reports.resolve("first"));
        assertEquals(22, reference.size(), "scalar comparison, external result and ten detached proof/report pairs");
        assertEquals(reference, checksums(reports.resolve("second")), "second clean build differs");
        assertEquals(reference, checksums(reports.resolve("container")), "offline container differs");
        var comparison = QualityAcceptanceCollection.JSON.readTree(reports.resolve("first/comparison.json").toFile());
        assertEquals(revision, comparison.required("sourceRevision").textValue());
        var expectedRows = new HashSet<List<String>>();
        var expectedFiles = new HashSet<>(Set.of("sympy.json", "comparison.json"));
        for (var item : comparison.required("cases")) {
            String id = item.required("id").textValue();
            for (var run : item.required("native")) {
                String schedule = run.required("schedule").textValue();
                String directory = id + "/" + schedule + "/";
                String report = directory + "saturation.json";
                assertEquals("sha256:" + reference.get(report), run.required("report").textValue(), report);
                expectedFiles.add(report);
                var proofs = reference.keySet().stream()
                    .filter(path -> path.startsWith(directory) && path.endsWith(".rsproof")).toList();
                assertEquals(1, proofs.size(), directory);
                String proof = proofs.getFirst();
                assertEquals(directory + reference.get(proof) + ".rsproof", proof, "detached proof digest");
                expectedFiles.add(proof);
                for (String regime : List.of("FIXED_WORK", "FIXED_TIME"))
                    assertTrue(expectedRows.add(List.of(id, schedule, regime)), "duplicate canonical case and schedule");
            }
        }
        assertEquals(5, comparison.required("cases").size());
        assertEquals(reference.keySet(), expectedFiles, "incomplete detached scalar evidence");
        assertEquals(20, expectedRows.size());
        for (String name : List.of("first", "second", "container")) {
            var data = QualityAcceptanceCollection.JSON.readTree(reports.resolve("diagnostics/" + name + ".json").toFile());
            assertEquals("regelsuche.native-scalar-diagnostics/v1", data.required("schema").textValue());
            assertEquals(revision, data.required("sourceRevision").textValue());
            assertEquals(comparison.required("panelHash"), data.required("panelHash"));
            var observed = new HashSet<List<String>>();
            for (var row : data.required("rows"))
                assertTrue(observed.add(List.of(row.required("case").textValue(), row.required("schedule").textValue(),
                    row.required("regime").textValue())), "duplicate diagnostic row in " + name);
            assertEquals(expectedRows, observed, "incomplete diagnostics in " + name);
            if (name.equals("container")) assertEquals(imageId, data.required("environment").required("ociImageId").textValue());
        }
        var manifest = new StringBuilder();
        reference.forEach((path, digest) -> manifest.append(digest).append("  ./").append(path).append('\n'));
        Files.writeString(reports.resolve("checksums.txt"), manifest);
    }

    private static Map<String, String> checksums(Path root) throws Exception {
        var files = new TreeMap<String, String>();
        var digest = MessageDigest.getInstance("SHA-256");
        try (var paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) continue;
                assertTrue(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS), path.toString());
                files.put(root.relativize(path).toString().replace(File.separatorChar, '/'), HEX.formatHex(digest.digest(Files.readAllBytes(path))));
            }
        }
        return files;
    }
}
