package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TextProgressMonitor;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Explicit Maven executions; ordinary unit-test discovery does not select this class. */
class MavenCavaContainerQualification {
    static final ObjectMapper JSON = new ObjectMapper();
    static final String CAVA_REPOSITORY = "https://github.com/cavalab/srbench.git";
    static final String CAVA_ATTRIBUTES = "*.feather filter=lfs diff=lfs merge=lfs -text\n";
    static final List<String> ADAPTER_FILES = List.of(
        "algorithms/regelsuche/environment.yml", "algorithms/regelsuche/metadata.yml",
        "algorithms/regelsuche/install.sh", "experiment/methods/regelsuche/__init__.py",
        "experiment/methods/regelsuche/regressor.py");
    static final List<String> ADAPTER_TEST_FILES = List.of(
        "research/srbench/test_regressor.py", "research/srbench/test_provider_catalog.py",
        "research/srbench/test_installation.py", "research/srbench/algorithms/regelsuche/install.sh",
        "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java",
        "research/srbench/test_search_deadline.py",
        "research/srbench/test_native_export.py", "research/srbench/test_compare.py",
        "research/srbench/test_surface_audit.py", "research/srbench/compare.py",
        "research/srbench/benchmark_worker.py", "research/srbench/audit.py", "research/srbench/repeats.py",
        "research/srbf/test_worker.py", "research/srbf/test_export.py",
        "research/srbf/test_provider_transport.py", "research/srbf/worker.py");
    static final List<String> UPSTREAM_FILES = List.of(
        ".gitattributes", "baseDockerfile", "alg-Dockerfile", "base_environment.yml", "scripts/install_algorithm.sh",
        "scripts/check_method_layout.py", "experiment/test.sh", "experiment/test_algorithm.py",
        "experiment/test_evaluate_model.py", "experiment/evaluate_model.py", "experiment/conftest.py",
        "experiment/read_file.py", "experiment/symbolic_utils.py", "experiment/test/192_vineyard_small.tsv.gz");
    private static final String ARG_INSERTION = "ARG REGELSUCHE_REVISION\n"
        + "RUN test -n \"$REGELSUCHE_REVISION\"\n";

    @Test
    @Timeout(value = 9, unit = TimeUnit.MINUTES)
    void buildBase() throws Exception {
        String revision = requireRevision(System.getProperty("regelsuche.cava.revision", ""));
        Path root = repositoryRoot();
        Path output = runDirectory(root);
        Files.createDirectories(output.getParent());
        Files.createDirectory(output); // A new Maven invocation cannot silently reuse an old result.
        ObjectNode report = JSON.createObjectNode();
        report.put("schema", "regelsuche-cava-container-qualification/v1");
        report.put("run_id", output.getFileName().toString());
        report.put("qualified", false);
        report.put("regelsuche_commit", revision);
        report.put("scope", "both original CAVA test.sh commands, regelsuche only, Vineyard-small; "
            + "synthetic adapter/provider/CV/native/worker regressions; no catalogs");
        report.put("image_tag", "regelsuche-cava-" + UUID.randomUUID());
        report.putObject("phases");
        Run run = new Run(root, output, report);
        phase(run, "base", () -> {
            command(root, output, "docker-version", List.of("docker", "version"), Duration.ofSeconds(30));
            report.put("docker_available", true);
            command(root, output, "docker-builder", List.of("docker", "buildx", "inspect", "default"),
                Duration.ofSeconds(30));
            verifyDockerDriver(Files.readString(output.resolve("docker-builder.log")));
            prepareSource(run, revision);
            command(run.checkout(), output, "build-base", List.of("docker", "build", "--builder", "default", "--file", "baseDockerfile",
                "--tag", run.tag() + "-base", "."), Duration.ofMinutes(8));
            report.put("base_image_id", imageId(run, "base-image", run.tag() + "-base"));
        });
    }

    @Test
    @Timeout(value = 9, unit = TimeUnit.MINUTES)
    void buildMethod() throws Exception {
        Run run = continueRun("base", "method");
        phase(run, "method", () -> {
            verifySources(run);
            String base = run.report().required("base_image_id").asText();
            verifyImageIdentity(base, imageId(run, "base-before-method", run.tag() + "-base"));
            command(run.checkout(), run.output(), "build-method", methodBuildCommand(base, run.tag(), run.revision()),
                Duration.ofMinutes(8));
            verifyImageIdentity(base, imageId(run, "base-after-method", run.tag() + "-base"));
            run.report().put("method_image_id", imageId(run, "method-image", run.tag()));
        });
    }

    @Test
    @Timeout(value = 9, unit = TimeUnit.MINUTES)
    void testAlgorithm() throws Exception {
        Run run = continueRun("method", "algorithm");
        phase(run, "algorithm", () -> originalTest(run, "algorithm", 0));
    }

    @Test
    @Timeout(value = 9, unit = TimeUnit.MINUTES)
    void testEvaluation() throws Exception {
        Run run = continueRun("algorithm", "evaluation");
        phase(run, "evaluation", () -> originalTest(run, "evaluation", 1));
    }

    @Test
    @Timeout(value = 9, unit = TimeUnit.MINUTES)
    void testAdapters() throws Exception {
        Run run = continueRun("evaluation", "adapters");
        phase(run, "adapters", () -> {
            verifySources(run);
            String container = run.tag() + "-adapters";
            command(run.root(), run.output(), "adapters-create", adapterTestCommand(run.checkout(), container,
                run.report().required("method_image_id").asText()), Duration.ofSeconds(30));
            try {
                command(run.root(), run.output(), "adapters-tests", List.of("docker", "start", "--attach", container),
                    Duration.ofMinutes(8));
                command(run.root(), run.output(), "adapters-exit", List.of("docker", "inspect", "--format", "{{.State.ExitCode}}", container),
                    Duration.ofSeconds(30));
                if (!Files.readString(run.output().resolve("adapters-exit.log")).trim().equals("0")) {
                    throw new IOException("Synthetic adapter regression container exited unsuccessfully");
                }
                command(run.root(), run.output(), "adapters-xml-copy", List.of("docker", "cp", container + ":/tmp/adapter-tests.xml",
                    run.output().resolve("adapter-tests.xml").toString()), Duration.ofSeconds(30));
                run.report().put("adapter_tests_xml_sha256", sha256(Files.readAllBytes(run.output().resolve("adapter-tests.xml"))));
            } finally {
                if (!Files.isRegularFile(run.output().resolve("adapter-tests.xml"))) {
                    cleanup(run, "adapters-failed-xml-copy", List.of("docker", "cp", container + ":/tmp/adapter-tests.xml",
                        run.output().resolve("adapter-tests.xml").toString()));
                }
                cleanup(run, "adapters-remove-container", List.of("docker", "rm", "--force", container));
            }
        });
    }

    private static void prepareSource(Run run, String revision) throws Exception {
        ObjectNode hashes = run.report().putObject("source_sha256");
        try (Repository source = new FileRepositoryBuilder().findGitDir(run.root().toFile()).build();
                RevWalk walk = new RevWalk(source)) {
            run.report().put("regelsuche_tree", walk.parseCommit(ObjectId.fromString(revision)).getTree().name());
            JsonNode pin = JSON.readTree(blob(source, revision, "research/srbench/upstream.json"));
            String upstreamRevision = requireRevision(pin.required("dev_commit").asText());
            if (!CAVA_REPOSITORY.equals(pin.required("repository").asText() + ".git")) {
                throw new IOException("Unexpected CAVA repository in the pinned source");
            }
            run.report().put("cava_commit", upstreamRevision);
            fetch(run.checkout(), CAVA_REPOSITORY, upstreamRevision, run.output().resolve("fetch.log"));
            run.report().put("checkout_lfs_policy", "local info/attributes: *.feather -filter; original pointer bytes retained");
            for (String relative : UPSTREAM_FILES) {
                hashes.put("cava/" + relative, sha256(Files.readAllBytes(run.checkout().resolve(relative))));
            }
            if (!hashes.required("cava/scripts/check_method_layout.py").asText()
                    .equals(pin.required("layout_sha256").asText())) {
                throw new IOException("Original CAVA layout checker differs from its pinned hash");
            }
            for (String relative : ADAPTER_FILES) {
                byte[] content = blob(source, revision, "research/srbench/" + relative);
                Path destination = run.checkout().resolve(relative);
                Files.createDirectories(destination.getParent());
                Files.write(destination, content);
                hashes.put("regelsuche/" + relative, sha256(content));
            }
            for (String relative : ADAPTER_TEST_FILES) {
                byte[] content = blob(source, revision, relative);
                Path destination = run.checkout().resolve(relative);
                Files.createDirectories(destination.getParent());
                Files.write(destination, content);
                hashes.put("regelsuche-tests/" + relative, sha256(content));
            }
        }
        String original = Files.readString(run.checkout().resolve("alg-Dockerfile"));
        Path recipe = run.checkout().resolve("algorithms/regelsuche/Dockerfile");
        Files.writeString(recipe, methodDockerfile(original));
        Files.copy(recipe, run.output().resolve("generated-Dockerfile.txt"));
        hashes.put("generated/algorithms/regelsuche/Dockerfile", sha256(Files.readAllBytes(recipe)));
        String script = Files.readString(run.checkout().resolve("experiment/test.sh"));
        originalTestCommands(script); // Refuse an unreviewed script with added or changed commands.
        Files.writeString(run.output().resolve("original-test.sh"), script);
        writeReport(run);
    }

    private static void originalTest(Run run, String phase, int index) throws Exception {
        verifySources(run);
        String line = originalTestCommands(Files.readString(run.checkout().resolve("experiment/test.sh"))).get(index);
        String container = run.tag() + "-" + phase;
        command(run.root(), run.output(), phase + "-create", containerCommand(run.checkout(), container,
            run.report().required("method_image_id").asText(), line), Duration.ofSeconds(30));
        try {
            for (String file : List.of("/opt/conda/share/regelsuche/installation.json", "/install/regelsuche/environment.lock")) {
                String name = phase + "-" + Path.of(file).getFileName();
                command(run.root(), run.output(), name + "-copy", List.of("docker", "cp", container + ":" + file,
                    run.output().resolve(name).toString()), Duration.ofSeconds(30));
                run.report().put(name + "_sha256", sha256(Files.readAllBytes(run.output().resolve(name))));
            }
            JsonNode installed = JSON.readTree(Files.readString(run.output().resolve(phase + "-installation.json")));
            verifyInstallation(installed, run.revision(), run.report().required("regelsuche_tree").asText());
            command(run.root(), run.output(), phase + "-original-test", List.of("docker", "start", "--attach", container),
                Duration.ofMinutes(8));
            command(run.root(), run.output(), phase + "-exit", List.of("docker", "inspect", "--format", "{{.State.ExitCode}}", container),
                Duration.ofSeconds(30));
            if (!Files.readString(run.output().resolve(phase + "-exit.log")).trim().equals("0")) {
                throw new IOException("Original CAVA " + phase + " test container exited unsuccessfully");
            }
        } finally {
            cleanup(run, phase + "-remove-container", List.of("docker", "rm", "--force", container));
        }
    }

    private static void phase(Run run, String name, CheckedAction action) throws Exception {
        boolean succeeded = false;
        try {
            action.run();
            ((ObjectNode) run.report().required("phases")).put(name, "passed");
            succeeded = true;
            if (name.equals("adapters")) {
                run.report().put("qualified", true);
            }
        } catch (Exception | AssertionError failure) {
            ((ObjectNode) run.report().required("phases")).put(name, "failed");
            run.report().put("failure", failure.toString());
            throw failure;
        } finally {
            writeReport(run);
            if ((!succeeded || name.equals("adapters")) && run.report().path("docker_available").asBoolean()) {
                cleanup(run, name + "-remove-images", List.of("docker", "image", "rm", run.tag(), run.tag() + "-base"));
            }
            System.out.println("CAVA qualification evidence: " + run.output());
        }
    }

    private static Run continueRun(String previous, String next) throws Exception {
        Path root = repositoryRoot();
        Path output = runDirectory(root);
        ObjectNode report = (ObjectNode) JSON.readTree(Files.readString(output.resolve("manifest.json")));
        verifyContinuation(report, output.getFileName().toString(),
            requireRevision(System.getProperty("regelsuche.cava.revision", "")), previous, next);
        return new Run(root, output, report);
    }

    static void verifyContinuation(JsonNode report, String runId, String revision, String previous, String next) throws IOException {
        List<String> order = List.of("base", "method", "algorithm", "evaluation", "adapters");
        int phaseIndex = order.indexOf(next);
        if (!report.path("schema").asText().equals("regelsuche-cava-container-qualification/v1")
                || !report.path("run_id").asText().equals(runId)
                || !report.path("regelsuche_commit").asText().equals(revision)
                || !report.path("qualified").isBoolean() || report.path("qualified").asBoolean() || report.has("failure")
                || phaseIndex < 1 || !order.get(phaseIndex - 1).equals(previous)
                || report.path("phases").size() != phaseIndex || report.path("phases").has(next)) {
            throw new IOException("CAVA phase lacks the successful predecessor from this exact Maven invocation");
        }
        for (String prior : order.subList(0, phaseIndex)) {
            if (!report.path("phases").path(prior).asText().equals("passed")) {
                throw new IOException("CAVA predecessor did not pass: " + prior);
            }
        }
    }

    private static Path runDirectory(Path root) {
        String runId = System.getProperty("regelsuche.cava.runId", "");
        if (!runId.matches("[0-9]{8}-[0-9]{6}-[0-9]{3}")) {
            throw new IllegalArgumentException("Use the cava-qualification Maven profile to supply one invocation ID to every phase");
        }
        return root.resolve("maven-build-contract/target/cava-qualification/run-" + runId);
    }

    private static void verifySources(Run run) throws Exception {
        for (var entry : run.report().required("source_sha256").properties()) {
            String relative = entry.getKey().substring(entry.getKey().indexOf('/') + 1);
            if (!sha256(Files.readAllBytes(run.checkout().resolve(relative))).equals(entry.getValue().asText())) {
                throw new IOException("CAVA qualification source changed between phases: " + relative);
            }
        }
    }

    static String requireRevision(String value) {
        if (value == null || !value.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("Set regelsuche.cava.revision to a full published 40-character commit SHA");
        }
        return value;
    }

    static String methodDockerfile(String original) {
        String anchor = "RUN bash install_algorithm.sh $ALGORITHM";
        if (original.indexOf(anchor) < 0 || original.indexOf(anchor) != original.lastIndexOf(anchor)) {
            throw new IllegalArgumentException("Pinned CAVA installation RUN is absent or ambiguous");
        }
        return original.replace(anchor, ARG_INSERTION + anchor);
    }

    static List<String> methodBuildCommand(String base, String tag, String revision) {
        requireRevision(revision);
        if (!base.matches("sha256:[0-9a-f]{64}")) {
            throw new IllegalArgumentException("The method requires the exact just-built base image ID");
        }
        return List.of("docker", "build", "--builder", "default", "--file", "algorithms/regelsuche/Dockerfile",
            "--build-arg", "BASE_IMAGE=" + tag + "-base", "--build-arg", "ALGORITHM=regelsuche",
            "--build-arg", "REGELSUCHE_REVISION=" + revision, "--tag", tag, ".");
    }

    static void verifyImageIdentity(String expected, String actual) throws IOException {
        if (!expected.matches("sha256:[0-9a-f]{64}") || !expected.equals(actual)) {
            throw new IOException("The run's local base-image tag no longer identifies its recorded image");
        }
    }

    static void verifyDockerDriver(String inspection) throws IOException {
        List<String> drivers = inspection.lines().map(String::stripLeading).filter(line -> line.startsWith("Driver:")).toList();
        if (drivers.size() != 1 || !drivers.getFirst().matches("Driver:\\s+docker\\s*")) {
            throw new IOException("CAVA qualification requires the default Docker driver and its local image store");
        }
    }

    static List<String> originalTestCommands(String script) {
        List<String> lines = script.lines().toList();
        if (!lines.equals(List.of("python -m pytest -v test_algorithm.py --ml ${ALGORITHM}",
                "python -m pytest -s -v test_evaluate_model.py --ml ${ALGORITHM}"))) {
            throw new IllegalArgumentException("CAVA test.sh differs from the two reviewed original commands");
        }
        return lines;
    }

    static List<String> containerCommand(Path checkout, String name, String image, String originalCommand) {
        if (!image.matches("sha256:[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Original tests require the exact built method image ID");
        }
        return List.of("docker", "create", "--name", name, "--network", "none",
            "--mount", "type=bind,src=" + checkout.resolve("experiment") + ",dst=/srbench",
            "--mount", "type=bind,src=" + checkout + ",dst=/qualification,readonly",
            "--workdir", "/srbench", image, "bash", "-e", "-c",
            "cd /qualification\npython scripts/check_method_layout.py\ncd /srbench\n" + originalCommand);
    }

    static List<String> adapterTestCommand(Path checkout, String name, String image) {
        if (!image.matches("sha256:[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Adapter regressions require the exact built method image ID");
        }
        return List.of("docker", "create", "--name", name, "--network", "none",
            "--mount", "type=bind,src=" + checkout.resolve("experiment") + ",dst=/srbench,readonly",
            "--mount", "type=bind,src=" + checkout + ",dst=/qualification,readonly",
            "--env", "PYTHONPATH=/srbench:/qualification/research/srbench:/qualification/research/srbf",
            "--env", "PYTEST_ADDOPTS=", "--env", "PYTEST_PLUGINS=",
            "--env", "PYTEST_DISABLE_PLUGIN_AUTOLOAD=1", "--workdir", "/qualification/research", image,
            "python", "-m", "pytest", "-q", "-p", "no:cacheprovider", "--junitxml=/tmp/adapter-tests.xml",
            "srbench/test_regressor.py", "srbench/test_provider_catalog.py", "srbench/test_native_export.py",
            "srbench/test_installation.py",
            "srbench/test_search_deadline.py",
            "srbench/test_compare.py", "srbench/test_surface_audit.py", "srbf/test_worker.py",
            "srbf/test_export.py", "srbf/test_provider_transport.py");
    }

    static void verifyInstallation(JsonNode installation, String revision, String tree) throws IOException {
        if (!installation.path("schema").asText().equals("regelsuche-benchmark-installation/v1")
                || !installation.path("source_commit").asText().equals(revision)
                || !installation.path("source_tree").asText().equals(tree)
                || !installation.path("source_dirty").isBoolean() || installation.path("source_dirty").asBoolean()
                || !installation.path("jars").isObject() || installation.path("jars").isEmpty()) {
            throw new IOException("The installed SDK is not the clean pinned source revision");
        }
    }

    static byte[] blob(Repository repository, String revision, String path) throws IOException {
        try (RevWalk walk = new RevWalk(repository);
                TreeWalk tree = TreeWalk.forPath(repository, path, walk.parseCommit(ObjectId.fromString(revision)).getTree())) {
            if (tree == null) {
                throw new IOException("No committed source file " + path + " at " + revision);
            }
            return repository.open(tree.getObjectId(0)).getBytes();
        }
    }

    static void fetch(Path destination, String remote, String revision, Path log) throws Exception {
        requireRevision(revision);
        try (Git git = Git.init().setDirectory(destination.toFile()).call();
                PrintWriter progress = new PrintWriter(Files.newBufferedWriter(log))) {
            git.fetch().setRemote(remote).setRefSpecs(new RefSpec(revision)).setDepth(1).setTimeout(120)
                .setProgressMonitor(new TextProgressMonitor(progress)).call();
            // JGit's raw-object fetch intentionally creates no FETCH_HEAD or tracking ref.
            try (RevWalk walk = new RevWalk(git.getRepository())) {
                walk.parseCommit(ObjectId.fromString(revision));
            }
            checkoutSource(git, revision);
        }
    }

    static void checkoutSource(Git git, String revision) throws Exception {
        if (!new String(blob(git.getRepository(), revision, ".gitattributes"), StandardCharsets.UTF_8).equals(CAVA_ATTRIBUTES)) {
            throw new IOException("CAVA attributes changed; review data filters before checking out source");
        }
        Path info = Files.createDirectories(git.getRepository().getDirectory().toPath().resolve("info"));
        // Local Git metadata only: no external git-lfs command or unneeded Feather download.
        Files.writeString(info.resolve("attributes"), "*.feather -filter\n");
        git.checkout().setName(revision).call();
        if (!revision.equals(git.getRepository().resolve("HEAD").name())) {
            throw new IOException("Checked-out CAVA revision differs from its pin");
        }
    }

    static void command(Path directory, Path output, String name, List<String> arguments, Duration timeout)
            throws IOException, InterruptedException {
        Files.writeString(output.resolve(name + ".command.json"), JSON.writeValueAsString(arguments) + "\n");
        ProcessBuilder builder = new ProcessBuilder(arguments).directory(directory.toFile()).redirectErrorStream(true)
            .redirectOutput(output.resolve(name + ".log").toFile());
        builder.environment().remove("GITHUB_TOKEN");
        builder.environment().remove("GH_TOKEN");
        builder.environment().remove("BUILDX_BUILDER");
        builder.environment().remove("DOCKER_BUILDKIT");
        Process process = builder.start();
        try {
            if (!process.waitFor(timeout.toSeconds(), TimeUnit.SECONDS)) {
                throw new IOException(name + " timed out; see " + output.resolve(name + ".log"));
            }
            if (process.exitValue() != 0) {
                throw new IOException(name + " exited " + process.exitValue() + "; see " + output.resolve(name + ".log"));
            }
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
    }

    private static String imageId(Run run, String name, String tag) throws Exception {
        command(run.root(), run.output(), name, List.of("docker", "image", "inspect", "--format", "{{.Id}}", tag), Duration.ofSeconds(30));
        return Files.readString(run.output().resolve(name + ".log")).trim();
    }

    private static void cleanup(Run run, String name, List<String> arguments) {
        try {
            command(run.root(), run.output(), name, arguments, Duration.ofSeconds(20));
        } catch (IOException | InterruptedException failure) {
            System.err.println("CAVA cleanup: " + failure);
        }
    }

    private static String sha256(byte[] content) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    }

    private static void writeReport(Run run) throws IOException {
        Files.writeString(run.output().resolve("manifest.json"), JSON.writerWithDefaultPrettyPrinter().writeValueAsString(run.report()) + "\n");
    }

    @FunctionalInterface
    private interface CheckedAction { void run() throws Exception; }

    private record Run(Path root, Path output, ObjectNode report) {
        Path checkout() { return output.resolve("cava"); }
        String tag() { return report.required("image_tag").asText(); }
        String revision() { return report.required("regelsuche_commit").asText(); }
    }
}
