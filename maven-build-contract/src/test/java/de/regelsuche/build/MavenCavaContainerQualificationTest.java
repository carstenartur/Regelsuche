package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.attributes.FilterCommandRegistry;
import org.eclipse.jgit.transport.RefSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MavenCavaContainerQualificationTest {
    private static final String REVISION = "4f216abb73eb0d7bd0ee3545f93c3a5dca30a87d";
    private static final String IMAGE = "sha256:" + "a".repeat(64);

    @TempDir
    Path temporary;

    @Test
    void buildRequiresAnExplicitFullRevisionAndAnExactBuiltBaseImage() {
        for (String invalid : List.of("", "main", "HEAD", "4f216abb", "A".repeat(40))) {
            assertThrows(IllegalArgumentException.class,
                () -> MavenCavaContainerQualification.methodBuildCommand(IMAGE, "test", invalid));
        }
        assertThrows(IllegalArgumentException.class,
            () -> MavenCavaContainerQualification.methodBuildCommand("srbench/base", "test", REVISION));
        List<String> command = MavenCavaContainerQualification.methodBuildCommand(IMAGE, "test", REVISION);
        assertEquals(1, command.stream().filter(("REGELSUCHE_REVISION=" + REVISION)::equals).count());
        assertEquals("--build-arg", command.get(command.indexOf("REGELSUCHE_REVISION=" + REVISION) - 1));
        assertTrue(command.contains("BASE_IMAGE=test-base"));
        assertEquals("default", command.get(command.indexOf("--builder") + 1));
    }

    @Test
    void locallyNamedBaseCannotChangeItsImageBetweenPhases() throws Exception {
        MavenCavaContainerQualification.verifyImageIdentity(IMAGE, IMAGE);
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyImageIdentity(IMAGE, "sha256:" + "b".repeat(64)));
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyImageIdentity("latest", "latest"));
    }

    @Test
    void buildxInspectionRequiresTheUnambiguousDockerDriver() throws Exception {
        MavenCavaContainerQualification.verifyDockerDriver("Name: default\nDriver:  docker\nNodes:\n");
        for (String invalid : List.of("", "Driver: docker-container\n", "Driver: docker\nDriver: docker\n")) {
            assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyDockerDriver(invalid));
        }
    }

    @Test
    void customRecipeExposesTheRequiredArgumentBeforeTheUnchangedInstaller() {
        String original = "ARG BASE_IMAGE=srbench/base\nFROM ${BASE_IMAGE} AS build\n"
            + "ARG ALGORITHM\nARG MAMBA_DOCKERFILE_ACTIVATE=1\n"
            + "RUN bash install_algorithm.sh $ALGORITHM \\\n    && micromamba clean --all --yes\n";
        String changed = MavenCavaContainerQualification.methodDockerfile(original);
        String declaration = "ARG REGELSUCHE_REVISION\nRUN test -n \"$REGELSUCHE_REVISION\"\n";
        assertEquals(original, changed.replace(declaration, ""));
        assertTrue(changed.indexOf(declaration) < changed.indexOf("RUN bash install_algorithm.sh"));
        assertFalse(changed.contains("ARG REGELSUCHE_REVISION="), "No implicit current-main fallback");
        assertThrows(IllegalArgumentException.class, () -> MavenCavaContainerQualification.methodDockerfile("FROM base\n"));
        assertThrows(IllegalArgumentException.class, () -> MavenCavaContainerQualification.methodDockerfile(original + original));
    }

    @Test
    void originalTestScriptStopsAtEitherFailureAndCannotDownloadCatalogs() {
        String script = "python -m pytest -v test_algorithm.py --ml ${ALGORITHM}\n"
            + "python -m pytest -s -v test_evaluate_model.py --ml ${ALGORITHM}";
        List<String> lines = MavenCavaContainerQualification.originalTestCommands(script);
        assertEquals(script, String.join("\n", lines));
        assertEquals(2, lines.size());
        for (String line : lines) {
            List<String> command = MavenCavaContainerQualification.containerCommand(temporary, "fixture", IMAGE, line);
            assertEquals("none", command.get(command.indexOf("--network") + 1));
            assertEquals(List.of("bash", "-e", "-c", "cd /qualification\npython scripts/check_method_layout.py\ncd /srbench\n" + line),
                command.subList(command.size() - 4, command.size()));
            assertFalse(command.stream().anyMatch(value -> value.contains("GITHUB_TOKEN") || value.contains("run_examples")));
        }
        assertThrows(IllegalArgumentException.class, () -> MavenCavaContainerQualification.originalTestCommands(script + "\ntrue\n"));
        assertThrows(IllegalArgumentException.class, () -> MavenCavaContainerQualification.containerCommand(temporary, "fixture", "latest", lines.getFirst()));
    }

    @Test
    void laterPhasesRejectOtherInvocationsMissingPredecessorsAndOldSuccesses() throws Exception {
        var report = MavenCavaContainerQualification.JSON.createObjectNode();
        report.put("schema", "regelsuche-cava-container-qualification/v1");
        report.put("run_id", "this-run");
        report.put("regelsuche_commit", REVISION);
        report.put("qualified", false);
        var phases = report.putObject("phases");
        phases.put("base", "passed");
        MavenCavaContainerQualification.verifyContinuation(report, "this-run", REVISION, "base", "method");
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyContinuation(report, "old-run", REVISION, "base", "method"));
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyContinuation(report, "this-run", "f".repeat(40), "base", "method"));
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyContinuation(report, "this-run", REVISION, "algorithm", "evaluation"));
        phases.put("method", "passed");
        phases.put("algorithm", "passed");
        MavenCavaContainerQualification.verifyContinuation(report, "this-run", REVISION, "algorithm", "evaluation");
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyContinuation(report, "this-run", REVISION, "evaluation", "adapters"));
        phases.put("evaluation", "passed");
        MavenCavaContainerQualification.verifyContinuation(report, "this-run", REVISION, "evaluation", "adapters");
        phases.remove("evaluation");
        phases.put("base", "failed");
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyContinuation(report, "this-run", REVISION, "algorithm", "evaluation"));
        phases.put("base", "passed");
        report.put("qualified", true);
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyContinuation(report, "this-run", REVISION, "algorithm", "evaluation"));
    }

    @Test
    void syntheticAdapterChecksUseTheInstalledImageWithoutNetworkOrBenchmarkExecution() {
        List<String> command = MavenCavaContainerQualification.adapterTestCommand(temporary, "fixture", IMAGE);
        assertEquals("none", command.get(command.indexOf("--network") + 1));
        assertTrue(command.contains("PYTEST_DISABLE_PLUGIN_AUTOLOAD=1"));
        assertTrue(command.contains("PYTEST_ADDOPTS="));
        assertTrue(command.contains("PYTEST_PLUGINS="));
        assertTrue(command.contains("srbench/test_provider_catalog.py"));
        assertTrue(command.contains("srbench/test_native_export.py"));
        assertTrue(command.contains("srbench/test_installation.py"));
        assertTrue(command.contains("srbf/test_worker.py"));
        assertTrue(command.contains("srbf/test_export.py"));
        assertTrue(command.contains("srbf/test_provider_transport.py"));
        assertFalse(command.stream().anyMatch(value -> value.contains("run_examples") || value.contains("srbf run")));
        assertTrue(MavenCavaContainerQualification.ADAPTER_TEST_FILES.contains("research/srbf/worker.py"));
        assertTrue(MavenCavaContainerQualification.ADAPTER_TEST_FILES.contains("research/srbench/algorithms/regelsuche/install.sh"));
        assertTrue(MavenCavaContainerQualification.ADAPTER_TEST_FILES.contains(
            "regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java"));
        assertThrows(IllegalArgumentException.class,
            () -> MavenCavaContainerQualification.adapterTestCommand(temporary, "fixture", "latest"));
    }

    @Test
    void everyExistingAdapterRegressionFileIsCopiedHashedAndExecuted() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        List<String> command = MavenCavaContainerQualification.adapterTestCommand(temporary, "fixture", IMAGE);
        for (String directory : List.of("srbench", "srbf")) {
            try (var files = Files.list(root.resolve("research").resolve(directory))) {
                for (Path test : files.filter(path -> path.getFileName().toString().matches("test_.*\\.py")).toList()) {
                    String relative = directory + "/" + test.getFileName();
                    assertTrue(MavenCavaContainerQualification.ADAPTER_TEST_FILES.contains("research/" + relative), relative);
                    assertTrue(command.contains(relative), relative);
                }
            }
        }
    }

    @Test
    void installedSdkMustBeTheCleanPinnedCommitAndTree() throws Exception {
        var good = MavenCavaContainerQualification.JSON.createObjectNode();
        good.put("schema", "regelsuche-benchmark-installation/v1");
        good.put("source_commit", REVISION);
        good.put("source_tree", "b".repeat(40));
        good.put("source_dirty", false);
        good.putObject("jars").put("sdk.jar", "c".repeat(64));
        MavenCavaContainerQualification.verifyInstallation(good, REVISION, "b".repeat(40));
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyInstallation(good, "d".repeat(40), "b".repeat(40)));
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyInstallation(good, REVISION, "e".repeat(40)));
        good.put("source_dirty", true);
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyInstallation(good, REVISION, "b".repeat(40)));
        good.remove("source_dirty");
        assertThrows(IOException.class, () -> MavenCavaContainerQualification.verifyInstallation(good, REVISION, "b".repeat(40)));
    }

    @Test
    void failedCommandsRetainTheirOutputAndDoNotBecomeSuccessfulQualifications() throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        IOException failure = assertThrows(IOException.class, () -> MavenCavaContainerQualification.command(
            temporary, temporary, "failure", List.of(java, "--intentionally-invalid-cava-control"), Duration.ofSeconds(10)));
        assertTrue(failure.getMessage().contains("exited"));
        assertTrue(Files.size(temporary.resolve("failure.log")) > 0);
        assertTrue(Files.readString(temporary.resolve("failure.command.json")).contains("intentionally-invalid-cava-control"));
    }

    @Test
    void sourceExtractionUsesCommittedBytesAndFetchUsesTheExactCommit() throws Exception {
        Path source = temporary.resolve("source");
        try (Git git = Git.init().setDirectory(source.toFile()).call()) {
            Files.writeString(source.resolve("adapter"), "committed\n");
            Files.writeString(source.resolve(".gitattributes"), MavenCavaContainerQualification.CAVA_ATTRIBUTES);
            git.add().addFilepattern(".").call();
            String revision = git.commit().setMessage("Constructed qualification source")
                .setAuthor("Control", "control@example.invalid").setCommitter("Control", "control@example.invalid").call().name();
            Files.writeString(source.resolve("adapter"), "uncommitted\n");
            assertArrayEquals("committed\n".getBytes(StandardCharsets.UTF_8),
                MavenCavaContainerQualification.blob(git.getRepository(), revision, "adapter"));
            assertThrows(IOException.class, () -> MavenCavaContainerQualification.blob(git.getRepository(), revision, "missing"));
            Path fetched = temporary.resolve("fetched");
            MavenCavaContainerQualification.fetch(fetched, source.toUri().toString(), revision, temporary.resolve("fetch.log"));
            assertEquals("committed\n", Files.readString(fetched.resolve("adapter")));
            try (Git copy = Git.open(fetched.toFile())) {
                assertEquals(revision, copy.getRepository().resolve("HEAD").name());
            }
        }
    }

    @Test
    void checkoutRetainsPointerBytesWithoutInvokingTheConfiguredDataFilter() throws Exception {
        Path source = temporary.resolve("filter-source");
        String pointer = "version https://git-lfs.github.com/spec/v1\noid sha256:" + "0".repeat(64) + "\nsize 1\n";
        AtomicInteger invoked = new AtomicInteger();
        String filter = "jgit://cava-control-" + UUID.randomUUID();
        FilterCommandRegistry.register(filter, (repository, input, output) -> {
            invoked.incrementAndGet();
            throw new IOException("Constructed data filter must not run during qualification checkout");
        });
        try (Git git = Git.init().setDirectory(source.toFile()).call()) {
            Files.createDirectories(source.resolve(".git/info"));
            Files.writeString(source.resolve(".git/info/attributes"), "*.feather -filter\n");
            Files.writeString(source.resolve(".gitattributes"), MavenCavaContainerQualification.CAVA_ATTRIBUTES);
            Files.writeString(source.resolve("unused.feather"), pointer);
            git.add().addFilepattern(".").call();
            String revision = git.commit().setMessage("Constructed LFS pointer")
                .setAuthor("Control", "control@example.invalid").setCommitter("Control", "control@example.invalid").call().name();
            for (boolean protectedCheckout : List.of(false, true)) {
                Path destination = temporary.resolve("filter-target-" + protectedCheckout);
                try (Git copy = Git.init().setDirectory(destination.toFile()).call()) {
                    copy.fetch().setRemote(source.toUri().toString()).setRefSpecs(new RefSpec(revision)).setDepth(1).call();
                    var config = copy.getRepository().getConfig();
                    config.setString("filter", "lfs", "smudge", filter);
                    config.setBoolean("filter", "lfs", "required", true);
                    config.setBoolean("filter", "lfs", "useJGitBuiltin", false);
                    config.save();
                    if (protectedCheckout) {
                        int before = invoked.get();
                        MavenCavaContainerQualification.checkoutSource(copy, revision);
                        assertEquals(before, invoked.get());
                        assertEquals(pointer, Files.readString(destination.resolve("unused.feather")));
                    } else {
                        assertThrows(Exception.class, () -> copy.checkout().setName(revision).call());
                        assertTrue(invoked.get() > 0, "The constructed filter must be live without the local override");
                    }
                }
            }
        } finally {
            FilterCommandRegistry.unregister(filter);
        }
    }
}
