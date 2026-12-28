package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.*;

import com.github.dockerjava.api.model.Capability;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.startupcheck.OneShotStartupCheckStrategy;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.utility.MountableFile;

/** Current-source Maven reproduction. No Gradle task or daemon enters this lifecycle. */
class MavenPublicReproductionIT {
    static final String OUTPUT = "regelsuche-quality-aggregate/target/reports/maven-public-reproduction";
    private static final String DEPENDENCIES = "org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies";
    private static final String BENCHMARK = "de.regelsuche.benchmarks.ComparativeBenchmarkMain";
    private static final String WALKTHROUGH = "de.regelsuche.release.AutonomousDiscoveryWalkthroughMain";
    private static final String RELEASE = "de.regelsuche.release.ReleaseReadinessMain";
    private static final String ARCHITECTURE = "linux/amd64";
    @TempDir Path temporary;

    @Test
    @Timeout(7100)
    void independentlyBuiltMavenProductsRetainTheFullReproductionContracts() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot")).toRealPath();
        Path reports = root.resolve(OUTPUT);
        freshDirectory(reports);
        var identity = QualityCollectionCheckout.identity(root);
        assertFalse(identity.required("trackedChangesPresent").asBoolean(), "reproduction requires committed source bytes");
        String revision = identity.required("revision").textValue();
        Path registration = temporary.resolve("source.json");
        if (Files.exists(root.resolve(".git"))) QualityArchiveRegistration.write(root, registration);
        else Files.copy(root.resolve(QualityArchiveRegistration.RECEIPT), registration);
        var registered = QualityAcceptanceCollection.JSON.readTree(registration.toFile());
        assertEquals(revision, registered.required("revision").textValue());
        Path archive = temporary.resolve("source.tar");
        FrozenPolynomialStudyContainer.packSource(root, archive, registered);
        Path maven = Path.of(System.getProperty("regelsuche.mavenHome")).toRealPath();
        Map<String, Object> receipt = new LinkedHashMap<>();
        receipt.put("schema", "regelsuche.maven.public-reproduction/v1");
        receipt.put("sourceRevision", revision);
        receipt.put("sourceTree", identity.required("tree").textValue());
        receipt.put("buildSystem", "MAVEN");
        receipt.put("status", "RUNNING");
        writeReceipt(reports, receipt);
        try (var bootstrap = hostedMavenBootstrap(root, maven, revision, reports)) {
            var checkouts = new LinkedHashMap<String, Path>();
            for (String label : List.of("first", "second")) {
                Path checkout = NativeScalarReproductionIT.extractSource(archive, registration, temporary.resolve(label), identity);
                checkouts.put(label, checkout);
                build(maven, checkout, revision, reports.resolve(label + "-maven-package.log"),
                    "-pl", "app,regelsuche-benchmarks,regelsuche-release", "-am", "-DskipTests", "package", DEPENDENCIES, "-DincludeScope=test");
                for (String module : List.of("app", "regelsuche-experiments", "regelsuche-release"))
                    replayEvidence(checkout, revision, module, reports.resolve(label + "-" + module + "-evidence.log"));
                hostJava(checkout, revision, "regelsuche-release", WALKTHROUGH, reports.resolve(label + "-walkthrough.log"),
                    reports.resolve("walkthrough/" + label).toString(), "--repository-revision", revision);
                hostJava(checkout, revision, "regelsuche-release", RELEASE, reports.resolve(label + "-release-readiness.log"),
                    reports.resolve("release-readiness/" + label).toString(), "--hidden-rule-report",
                    checkout.resolve("app/target/reports/hidden-rule-pilot/report.json").toString(), "--qualify-candidate", "--require-ready");
                hostJava(checkout, revision, "regelsuche-learning", "de.regelsuche.evolution.LearnedRuntimeProductFixtureWriter",
                    reports.resolve(label + "-qualification-inputs.log"), temporary.resolve(label + "-inputs").toString());
                extractProduct(checkout, temporary.resolve(label + "-product"));
            }
            assertTreesEqual(reports.resolve("walkthrough/first"), reports.resolve("walkthrough/second"));
            assertTreesEqual(reports.resolve("release-readiness/first"), reports.resolve("release-readiness/second"));
            assertEquals(-1L, Files.mismatch(
                checkouts.get("first").resolve("app/target/reports/hidden-rule-pilot/comparison.json"),
                checkouts.get("second").resolve("app/target/reports/hidden-rule-pilot/comparison.json")),
                "the two independent host builds differ in their hidden-rule comparison");
            var verifierImage = new ImageFromDockerfile().withFileFromPath("Dockerfile", root.resolve("Dockerfile.maven-verification"))
                .withBuildImageCmdModifier(command -> command.withPlatform(ARCHITECTURE));
            Path artifact;
            String verifierId;
            try (var verifier = offline(verifierImage).withWorkingDirectory("/source")
                    .withEnv("REGELSUCHE_PREPARATION_REVISION", revision)) {
                copy(verifier, archive, "/input/source.tar");
                copy(verifier, registration, "/input/source.json");
                copy(verifier, reports.resolve("walkthrough/first"), "/walkthrough");
                for (String label : checkouts.keySet()) {
                    copy(verifier, temporary.resolve(label + "-product"), "/products/" + label);
                    copy(verifier, temporary.resolve(label + "-inputs"), "/inputs/" + label);
                    // These are the independently host-built classes and
                    // dependencies. Only their external SymPy/Z3 runtime comes
                    // from the pinned verifier; the host needs no Python install.
                    for (String input : List.of("classes", "dependency"))
                        copy(verifier, checkouts.get(label).resolve("regelsuche-benchmarks/target/" + input),
                            "/host/" + label + "/regelsuche-benchmarks/target/" + input);
                }
                verifier.start();
                verifierId = inspectedImageId(verifier);
                receipt.put("verifierImageId", verifierId);
                run(verifier, reports, "extract-verifier-source", "sh", "-ec", "mkdir -p /source; tar -xf /input/source.tar -C /source");
                for (String label : List.of("first", "second")) {
                    String classpath = "/host/" + label + "/regelsuche-benchmarks/target/classes:"
                        + "/host/" + label + "/regelsuche-benchmarks/target/dependency/*";
                    run(verifier, reports, label + "-comparative", "java", "-Xmx384m", "--enable-native-access=ALL-UNNAMED",
                        "-cp", classpath, BENCHMARK, "--public", "/source", "/comparative/" + label);
                    run(verifier, reports, label + "-shared", "java", "-Xmx384m", "--enable-native-access=ALL-UNNAMED",
                        "-cp", classpath, BENCHMARK, "--shared-rewrite-fragment", "/shared/" + label + ".json");
                    collect(verifier, "/comparative/" + label, reports, "comparative", label);
                    Files.createDirectories(reports.resolve("shared"));
                    verifier.copyFileFromContainer("/shared/" + label + ".json", reports.resolve("shared/" + label + ".json").toString());
                    runSafe(verifier, reports, revision, label, "/products/" + label, "/inputs/" + label, "/safe/" + label);
                }
                for (String label : List.of("a", "b")) {
                    run(verifier, reports, "independent-artifact-" + label, "python", "-B", "scripts/build-independent-reproduction-artifact.py",
                        "--repository-root", "/source", "--walkthrough-root", "/walkthrough", "--source-revision", revision,
                        "--source-registration", "/input/source.json", "--artifact-schema", "regelsuche.independent-reproduction-artifact/v5",
                        "--release-tag", "development-" + revision, "--release-tag-status", "DEVELOPMENT_REVISION", "--architecture", ARCHITECTURE,
                        "--output-directory", "/bundles/artifact-" + label, "--archive-output", "/bundles/artifact-" + label + ".tar.gz");
                }
                run(verifier, reports, "independent-lifecycle", "python", "-B", "scripts/verify-maven-independent-reproduction-lifecycle.py",
                    "--repository-root", "/source", "--artifact-a", "/bundles/artifact-a", "--artifact-b", "/bundles/artifact-b",
                    "--archive-a", "/bundles/artifact-a.tar.gz", "--archive-b", "/bundles/artifact-b.tar.gz",
                    "--source-registration", "/input/source.json", "--source-revision", revision, "--report-directory", "/independent-controls");
                verifier.copyFileFromContainer("/bundles/artifact-a.tar.gz", reports.resolve("independent-artifact-v5.tar.gz").toString());
                artifact = FrozenPolynomialStudyContainer.extract(reports.resolve("independent-artifact-v5.tar.gz"),
                    temporary.resolve("artifact"), "regelsuche-independent-reproduction");
                collect(verifier, "/safe", reports, "safe-runtime", "host");
                collect(verifier, "/independent-controls", reports, "independent-controls", "controls");
            }
            // This image builds from the distributed v5 source artifact, with its
            // own dependency resolution. It receives no compiled host classes.
            var independentImage = new ImageFromDockerfile().withFileFromPath(".", artifact)
                .withDockerfilePath("environment/Dockerfile.reproduction").withTarget("independent-reproduction")
                .withBuildArg("REGELSUCHE_REPOSITORY_REVISION", revision)
                .withBuildImageCmdModifier(command -> command.withPlatform(ARCHITECTURE));
            if (bootstrap != null) independentImage.withBuildArg("MAVEN_URL", bootstrap.url());
            String independentId;
            try (var independent = offline(independentImage).withWorkingDirectory("/workspace")
                    .withStartupCheckStrategy(new OneShotStartupCheckStrategy().withTimeout(Duration.ofMinutes(30)))) {
                independent.start();
                independentId = inspectedImageId(independent);
                assertEquals("reproducer", independent.getContainerInfo().getConfig().getUser(), "independent reproduction must use its unprivileged user");
                receipt.put("independentMavenImageId", independentId);
                Files.writeString(reports.resolve("independent-container-walkthrough.log"), independent.getLogs());
                // A stopped one-shot container cannot exec tar. Docker's archive
                // API retains the actual published entrypoint output without a
                // host bind mount or a substitute Java invocation.
                collectCompleted(independent, "/out", "out", reports, "walkthrough", "container");
            }
            assertTreesEqual(reports.resolve("walkthrough/first"), reports.resolve("walkthrough/container"));
            var publicImage = new ImageFromDockerfile().withFileFromPath("Dockerfile", root.resolve("Dockerfile.maven-public-reproduction"))
                .withBuildArg("SOURCE_IMAGE", independentId).withBuildArg("VERIFIER_IMAGE", verifierId)
                .withBuildArg("REGELSUCHE_PREPARATION_REVISION", revision)
                .withBuildImageCmdModifier(command -> command.withPlatform(ARCHITECTURE));
            try (var worker = offline(publicImage).withWorkingDirectory("/workspace")) {
                for (String label : checkouts.keySet()) {
                    copy(worker, reports.resolve("comparative/" + label), "/reference/comparative/" + label);
                    copy(worker, checkouts.get(label).resolve("app/target/reports/hidden-rule-pilot/comparison.json"), "/reference/hidden-rule/" + label + ".json");
                }
                copy(worker, reports.resolve("safe-runtime/host"), "/reference/safe");
                worker.start();
                receipt.put("publicMavenImageId", inspectedImageId(worker));
                assertEquals("reproducer", worker.getContainerInfo().getConfig().getUser(), "public reproduction must use its unprivileged user");
                run(worker, reports, "container-comparative", "java", "-Xmx384m", "-cp", containerClasspath("regelsuche-benchmarks"),
                    BENCHMARK, "--public", "/workspace", "/out/comparative");
                run(worker, reports, "container-shared", "java", "-Xmx384m", "-cp", containerClasspath("regelsuche-benchmarks"),
                    BENCHMARK, "--shared-rewrite-fragment", "/out/shared.json");
                run(worker, reports, "container-release-readiness", "java", "-Xmx384m", "--enable-native-access=ALL-UNNAMED",
                    "-cp", containerClasspath("regelsuche-release"), RELEASE, "/out/release-readiness", "--hidden-rule-report",
                    "/workspace/app/target/reports/hidden-rule-pilot/report.json", "--qualify-candidate", "--require-ready");
                run(worker, reports, "comparative-byte-verification", "python", "-B", "scripts/verify-comparative-benchmark-reproducibility.py",
                    "--root", "/workspace", "--authority", "maven", "--run-a", "/reference/comparative/first", "--run-b", "/reference/comparative/second",
                    "--container-run", "/out/comparative", "--hidden-rule-checkout", "/reference/hidden-rule/first.json",
                    "--hidden-rule-container", "/workspace/app/target/reports/hidden-rule-pilot/comparison.json");
                runSafe(worker, reports, revision, "container", "/product", "/inputs", "/out/safe-runtime");
                run(worker, reports, "safe-runtime-byte-verification", "python", "-B", "-c",
                    "import sys; from pathlib import Path; sys.path.insert(0,'scripts/safe_runtime_qualification'); "
                    + "from reproduce import compare_canonical_outputs; print(compare_canonical_outputs(Path('/reference/safe/first'),Path('/reference/safe/second'),Path('/out/safe-runtime')))");
                run(worker, reports, "pinned-z3", "python", "-c",
                    "import subprocess; assert subprocess.check_output(['z3','--version'],text=True).strip().startswith('Z3 version 4.8.12 ')");
                run(worker, reports, "pinned-solver-tests", "java", "-Xmx384m", "-cp",
                    "regelsuche-solver-portfolio/target/test-classes:" + containerClasspath("regelsuche-solver-portfolio"),
                    "de.regelsuche.solver.portfolio.PinnedSolverSuite");
                run(worker, reports, "live-solver-portfolio", "java", "-Xmx384m", "-cp", containerClasspath("regelsuche-solver-portfolio"),
                    "de.regelsuche.solver.portfolio.SolverPortfolioExampleMain", "/out/solver-portfolio");
                run(worker, reports, "solver-portfolio-schema-controls", "python", "-B", "scripts/verify-solver-portfolio-evidence.py",
                    "--report-root", "/out/solver-portfolio");
                collect(worker, "/out/safe-runtime", reports, "safe-runtime", "container");
                collect(worker, "/out/comparative", reports, "comparative", "container");
                collect(worker, "/out/release-readiness", reports, "release-readiness", "container");
                collect(worker, "/out/solver-portfolio", reports, "solver-portfolio", "container");
                worker.copyFileFromContainer("/out/shared.json", reports.resolve("shared/container.json").toString());
                for (String file : List.of("comparison.json", "guards-v1.json", "stage-attribution.json")) {
                    Path output = reports.resolve("preparation/container/" + file);
                    Files.createDirectories(output.getParent());
                    worker.copyFileFromContainer("/workspace/regelsuche-experiments/target/reports/preparation-ablation/" + file, output.toString());
                    for (String label : checkouts.keySet()) {
                        Path host = checkouts.get(label).resolve("regelsuche-experiments/target/reports/preparation-ablation/" + file);
                        assertEquals(-1L, Files.mismatch(host, output), "preparation reproduction differs: " + label + "/" + file);
                    }
                }
            }
            assertTreesEqual(reports.resolve("release-readiness/first"), reports.resolve("release-readiness/container"));
            ReleaseReadinessEvidenceVerifier.verify(reports.resolve("release-readiness/container"), root.resolve("docs/schemas"));
            for (String label : List.of("first", "second"))
                assertEquals(-1L, Files.mismatch(reports.resolve("shared/" + label + ".json"), reports.resolve("shared/container.json")));
            receipt.put("comparisons", List.of("walkthrough-v5", "comparative-public", "hidden-rule", "shared-rewrite",
                "preparation-ablation", "preparation-guards", "preparation-stage-attribution", "release-readiness", "safe-runtime-canonical-tree"));
            receipt.put("safeRuntimeExecution", "OFFLINE_WORKERS_FOR_TWO_INDEPENDENT_HOST_MAVEN_BUILDS_AND_ONE_CONTAINER_MAVEN_BUILD");
            receipt.put("status", "PASSED");
        } catch (Exception | AssertionError failure) {
            receipt.put("status", "FAILED");
            receipt.put("error", failure.toString());
            throw failure;
        } finally { writeReceipt(reports, receipt); }
    }

    // GitHub-hosted Linux runs Maven and the local Docker daemon on the same host.
    // Preserve the published Dockerfile and its own SHA-512 check; never substitute
    // a remote daemon's localhost or silently fall back after a failed admission.
    private static PinnedMavenBootstrap hostedMavenBootstrap(Path root, Path maven, String revision, Path reports)
            throws Exception {
        String dockerHost = System.getenv("DOCKER_HOST");
        if (!"true".equals(System.getenv("GITHUB_ACTIONS")) || !"Linux".equals(System.getenv("RUNNER_OS"))
                || (dockerHost != null && !dockerHost.isBlank() && !"unix:///var/run/docker.sock".equals(dockerHost))) {
            return null;
        }
        Path archive = Path.of(System.getProperty("regelsuche.localRepository")).resolve(PinnedMavenBootstrap.REPOSITORY_PATH);
        if (Files.notExists(archive, LinkOption.NOFOLLOW_LINKS)) {
            build(maven, root, revision, reports.resolve("maven-bootstrap-resolution.log"),
                "-N", "org.apache.maven.plugins:maven-dependency-plugin:3.8.1:get",
                "-Dartifact=" + PinnedMavenBootstrap.ARTIFACT, "-Dtransitive=false");
        }
        return PinnedMavenBootstrap.open(archive, PinnedMavenBootstrap.SHA512);
    }

    private static GenericContainer<?> offline(ImageFromDockerfile image) {
        return new GenericContainer<>(image).withNetworkMode("none").withStartupTimeout(Duration.ofMinutes(5))
            .withEnv("PYTHONDONTWRITEBYTECODE", "1").withCreateContainerCmdModifier(command -> {
                command.withPlatform(ARCHITECTURE);
                command.getHostConfig().withCapDrop(Capability.values())
                    .withSecurityOpts(List.of("no-new-privileges")).withPidsLimit(2048L);
            });
    }

    private static String inspectedImageId(GenericContainer<?> worker) {
        var host = worker.getContainerInfo().getHostConfig();
        assertNotNull(host, "reproduction host configuration must be inspectable");
        assertEquals("none", host.getNetworkMode());
        assertEquals(2048L, host.getPidsLimit());
        assertTrue(host.getSecurityOpts() != null && host.getSecurityOpts().contains("no-new-privileges"));
        assertTrue(host.getCapDrop() != null && Arrays.asList(host.getCapDrop()).containsAll(Arrays.asList(Capability.values())));
        return requireImageId(worker.getContainerInfo().getImageId());
    }

    static String requireImageId(String image) {
        if (image == null || !image.matches("sha256:[0-9a-f]{64}"))
            throw new IllegalArgumentException("reproduction image must be an inspected immutable SHA-256 ID");
        return image;
    }

    private static void runSafe(GenericContainer<?> worker, Path reports, String revision, String label,
            String product, String inputs, String output) throws Exception {
        run(worker, reports, label + "-safe-runtime", "python", "-B", "scripts/safe_runtime_qualification/run.py",
            "--app-home", product, "--inputs", inputs, "--manifest", "config/qualification/safe-runtime-public-v1.json",
            "--revision", revision, "--output", output);
        for (String script : List.of("verify.py", "check_forged_report.py")) {
            run(worker, reports, label + "-safe-" + script, "python", "-B", "scripts/safe_runtime_qualification/" + script,
                "--root", output, "--app-home", product, "--inputs", inputs,
                "--manifest", "config/qualification/safe-runtime-public-v1.json", "--schema",
                "docs/schemas/regelsuche-safe-runtime-product-qualification-v1.schema.json", "--revision", revision);
        }
    }

    private static void build(Path maven, Path checkout, String revision, Path log, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of(maven.resolve("bin/mvn").toString(), "--batch-mode", "--no-transfer-progress",
            "-Dmaven.repo.local=" + System.getProperty("regelsuche.localRepository")));
        command.addAll(List.of(arguments));
        process(checkout, revision, log, command);
    }

    private static void hostJava(Path checkout, String revision, String module, String main, Path log, String... arguments) throws Exception {
        Path target = checkout.resolve(module + "/target");
        String classpath = target.resolve("test-classes") + File.pathSeparator + target.resolve("classes") + File.pathSeparator + target.resolve("dependency/*");
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin/java").toString(), "-Xmx384m",
            "--enable-native-access=ALL-UNNAMED", "-cp", classpath, main));
        command.addAll(List.of(arguments));
        process(checkout, revision, log, command);
    }

    private static void replayEvidence(Path checkout, String revision, String module, Path log) throws Exception {
        Path target = checkout.resolve(module + "/target");
        String classpath = target.resolve("test-classes") + File.pathSeparator + target.resolve("classes") + File.pathSeparator + target.resolve("dependency/*");
        process(checkout.resolve(module), revision, log, List.of(
            Path.of(System.getProperty("java.home"), "bin/java").toString(), "-Xmx384m", "--enable-native-access=ALL-UNNAMED",
            "-cp", classpath, checkout.resolve("reproduction/maven/EvidenceReplay.java").toString(), checkout.toString(), module));
    }

    private static void process(Path checkout, String revision, Path log, List<String> command) throws Exception {
        Files.createDirectories(log.getParent());
        var builder = new ProcessBuilder(command).directory(checkout.toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().put("REGELSUCHE_PREPARATION_REVISION", revision);
        builder.environment().remove("MAVEN_ARGS");
        var process = builder.start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.MINUTES), "Maven reproduction process timed out: " + log);
            assertEquals(0, process.exitValue(), "Maven reproduction failed: " + log);
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
    }

    private static String containerClasspath(String module) {
        return module + "/target/classes:" + module + "/target/dependency/*";
    }

    private static void extractProduct(Path checkout, Path output) throws Exception {
        List<Path> distributions;
        try (var files = Files.list(checkout.resolve("app/target"))) {
            distributions = files.filter(p -> p.getFileName().toString().matches("regelsuche-.*\\.zip")).toList();
        }
        assertEquals(1, distributions.size(), "expected the one current Maven application ZIP");
        try (var zip = new ZipFile(distributions.getFirst().toFile())) {
            String prefix = null;
            for (var entry : zip.stream().toList()) {
                Path member = Path.of(entry.getName());
                assertFalse(member.isAbsolute() || member.startsWith("..") || !member.equals(member.normalize()));
                if (prefix == null) prefix = member.getName(0).toString();
                assertEquals(prefix, member.getName(0).toString());
                if (member.getNameCount() == 1) continue;
                Path target = output.resolve(member.subpath(1, member.getNameCount()));
                if (entry.isDirectory()) Files.createDirectories(target);
                else {
                    Files.createDirectories(target.getParent());
                    try (var bytes = zip.getInputStream(entry)) { Files.copy(bytes, target); }
                }
            }
        }
        assertTrue(output.resolve("bin/regelsuche").toFile().setExecutable(true, false));
    }

    private static void collect(GenericContainer<?> worker, String source, Path reports, String category, String label) throws Exception {
        String transfer = "/tmp/maven-" + category + "-" + label + ".tar.gz";
        run(worker, reports, category + "-" + label + "-pack", "tar", "-czf", transfer, "-C", source, "--transform=s,^\\.,evidence,", ".");
        Path archive = temporaryFile(reports, category + "-" + label + ".tar.gz");
        worker.copyFileFromContainer(transfer, archive.toString());
        Path destination = reports.resolve(category + "/" + label);
        Files.createDirectories(destination.getParent());
        Path extracted = FrozenPolynomialStudyContainer.extract(archive, reports.resolve("transfer-" + category + "-" + label), "evidence");
        Files.move(extracted, destination);
        Files.delete(extracted.getParent());
        Files.delete(archive);
    }

    private static void collectCompleted(GenericContainer<?> worker, String source, String prefix,
            Path reports, String category, String label) throws Exception {
        Path archive = temporaryFile(reports, category + "-" + label + ".tar.gz");
        try (var input = worker.getDockerClient().copyArchiveFromContainerCmd(worker.getContainerId(), source).exec();
                var output = new GZIPOutputStream(Files.newOutputStream(archive))) {
            input.transferTo(output);
        }
        Path extracted = FrozenPolynomialStudyContainer.extract(archive, reports.resolve("transfer-" + category + "-" + label), prefix);
        Path destination = reports.resolve(category + "/" + label);
        Files.createDirectories(destination.getParent());
        Files.move(extracted, destination);
        Files.delete(extracted.getParent());
        Files.delete(archive);
    }

    private static Path temporaryFile(Path reports, String name) throws IOException {
        return Files.createDirectories(reports.resolve("transfers")).resolve(name);
    }

    private static void run(GenericContainer<?> worker, Path reports, String name, String... arguments) throws Exception {
        var result = worker.execInContainer(arguments);
        Files.writeString(reports.resolve(name + ".stdout.log"), result.getStdout());
        Files.writeString(reports.resolve(name + ".stderr.log"), result.getStderr());
        assertEquals(0, result.getExitCode(), () -> name + " failed: " + result.getStdout() + result.getStderr());
    }

    private static void copy(GenericContainer<?> worker, Path source, String destination) {
        assertTrue(Files.exists(source, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(source), source.toString());
        worker.withCopyFileToContainer(MountableFile.forHostPath(source), destination);
    }

    static void assertTreesEqual(Path expected, Path actual) throws IOException {
        Map<String, Path> left = tree(expected), right = tree(actual);
        assertEquals(left.keySet(), right.keySet(), "reproduction file set differs");
        for (String name : left.keySet()) if (name.startsWith("F:"))
            assertEquals(-1L, Files.mismatch(left.get(name), right.get(name)), "reproduction bytes differ: " + name);
    }

    private static Map<String, Path> tree(Path root) throws IOException {
        assertTrue(Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS), "missing reproduction root: " + root);
        var result = new TreeMap<String, Path>();
        try (var files = Files.walk(root)) {
            for (Path file : files.toList()) {
                assertFalse(Files.isSymbolicLink(file), "symbolic reproduction output");
                if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) result.put("F:" + root.relativize(file), file);
                else if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) {
                    if (!file.equals(root)) result.put("D:" + root.relativize(file), file);
                } else {
                    throw new AssertionError("special reproduction output: " + file);
                }
            }
        }
        assertFalse(result.isEmpty(), "empty reproduction output");
        return result;
    }

    private static void freshDirectory(Path directory) throws IOException {
        for (Path part = directory; part != null; part = part.getParent())
            if (Files.isSymbolicLink(part)) throw new IOException("symbolic reproduction path: " + part);
        if (Files.exists(directory)) try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
        Files.createDirectories(directory);
    }

    private static void writeReceipt(Path reports, Map<String, Object> receipt) throws IOException {
        Files.writeString(reports.resolve("verification.json"), QualityAcceptanceCollection.JSON.writerWithDefaultPrettyPrinter().writeValueAsString(receipt) + "\n");
    }
}
