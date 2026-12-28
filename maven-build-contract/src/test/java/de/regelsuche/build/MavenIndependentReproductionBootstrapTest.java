package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/** Prove the frozen bootstrap before the full source-only reproduction begins. */
class MavenIndependentReproductionBootstrapTest {
    // Same frozen Python base as Dockerfile.maven-verification. These four
    // structural tests use only the standard library, so no additional runtime
    // or package download is needed inside the test container.
    private static final String DEFINITION_PYTHON = "python:3.12.12-slim-bookworm@sha256:"
        + "593bd06efe90efa80dc4eee3948be7c0fde4134606dd40d8dd8dbcade98e669c";
    private static final List<String> DEFINITION_INPUTS = List.of(
        "scripts/test-independent-reproduction-container.py",
        "scripts/verify-independent-reproduction.py",
        "scripts/independent_reproduction_environment.py",
        "scripts/maven_reproduction_source.py",
        "reproduction/Dockerfile.reproduction",
        "reproduction/environments/v2/Dockerfile.reproduction",
        "reproduction/environments/v3/Dockerfile.reproduction",
        "reproduction/environments/v4/Dockerfile.reproduction",
        "reproduction/environments/v5/Dockerfile.reproduction",
        "reproduction/environments/v5/environment.json");

    @Test
    @EnabledIfSystemProperty(named = "regelsuche.reproduction.bootstrap", matches = "true")
    void pinnedMavenStartsWithoutHostSourcesOrRuntimeNetwork(@TempDir Path temporary) throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        Path context = Files.createDirectory(temporary.resolve("empty-context"));
        Path reports = root.resolve("maven-build-contract/target/surefire-reports/maven-bootstrap");
        Files.createDirectories(reports);
        Path evidence = Files.createTempDirectory(reports, "run-");
        String image = "regelsuche-maven-v5-bootstrap:" + UUID.randomUUID();
        verifyContainerDefinition(root, temporary, evidence, image + "-definition");
        MavenCavaContainerQualification.command(root, evidence, "build", List.of(
            // BuildKit received HTTP 403 from Central. The frozen Dockerfile still
            // verifies the same distribution SHA-512 before extracting anything.
            "docker", "build", "--target", "maven-bootstrap", "--build-arg",
            "MAVEN_URL=https://maven-central.storage-download.googleapis.com/maven2/org/apache/maven/"
                + "apache-maven/3.10.2/apache-maven-3.10.2-bin.tar.gz", "--file",
            root.resolve("reproduction/environments/v5/Dockerfile.reproduction").toString(),
            "--tag", image, context.toString()), Duration.ofMinutes(5));
        MavenCavaContainerQualification.command(root, evidence, "version", List.of(
            "docker", "run", "--rm", "--network", "none", "--entrypoint", "mvn", image, "--version"),
            Duration.ofMinutes(1));
        String version = Files.readString(evidence.resolve("version.log"));
        requirePinnedMaven(version);
        System.out.print(version);
    }

    private static void verifyContainerDefinition(Path root, Path temporary, Path evidence, String image)
            throws Exception {
        Path input = Files.createDirectory(temporary.resolve("definition-context"));
        stageDefinitionInputs(root, input);
        MavenCavaContainerQualification.command(root, evidence, "container-definition-build", List.of(
            "docker", "build", "--network", "none", "--tag", image, input.toString()), Duration.ofMinutes(2));
        try {
            MavenCavaContainerQualification.command(root, evidence, "container-definition",
                definitionRunCommand(image), Duration.ofMinutes(1));
            String output = Files.readString(evidence.resolve("container-definition.log"));
            requireDefinitionTests(output);
            System.out.print(output);
        } finally {
            // Keep the existing command/log evidence; remove only our unique temporary image.
            try {
                MavenCavaContainerQualification.command(root, evidence, "container-definition-cleanup",
                    List.of("docker", "image", "rm", image), Duration.ofSeconds(30));
            } catch (java.io.IOException failure) {
                System.err.println("Definition verifier image cleanup: " + failure);
            }
        }
    }

    private static void stageDefinitionInputs(Path root, Path input) throws java.io.IOException {
        for (String relative : DEFINITION_INPUTS) {
            Path destination = input.resolve(relative);
            Files.createDirectories(destination.getParent());
            Files.copy(root.resolve(relative), destination);
        }
        Files.writeString(input.resolve("Dockerfile"), "FROM " + DEFINITION_PYTHON
            + "\nWORKDIR /verification\nCOPY . .\n");
    }

    private static List<String> definitionRunCommand(String image) {
        return List.of("docker", "run", "--rm", "--network", "none", "--read-only",
            "--tmpfs", "/tmp", "--entrypoint", "python", image, "-B",
            "scripts/test-independent-reproduction-container.py");
    }

    private static void requireDefinitionTests(String output) {
        var count = Pattern.compile("(?m)^Ran (\\d+) tests? in ").matcher(output);
        assertTrue(count.find() && Integer.parseInt(count.group(1)) >= 4,
            () -> "Expected all four or more structural verifier tests; actual output:\n" + output);
        assertTrue(Pattern.compile("(?m)^OK\\s*$").matcher(output).find(),
            () -> "Expected no failures or skipped structural tests; actual output:\n" + output);
    }

    @Test
    void definitionVerifierUsesOnlyFrozenSourceInputsAndAnOfflineContainer(@TempDir Path input) throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        assertTrue(Files.readAllLines(root.resolve("Dockerfile.maven-verification"))
            .contains("FROM " + DEFINITION_PYTHON));
        stageDefinitionInputs(root, input);
        for (String relative : DEFINITION_INPUTS) {
            assertEquals(-1L, Files.mismatch(root.resolve(relative), input.resolve(relative)), relative);
        }
        try (var files = Files.walk(input)) {
            assertEquals(DEFINITION_INPUTS.size() + 1L, files.filter(Files::isRegularFile).count());
        }
        assertEquals(List.of("docker", "run", "--rm", "--network", "none", "--read-only",
            "--tmpfs", "/tmp", "--entrypoint", "python", "test-image", "-B",
            "scripts/test-independent-reproduction-container.py"), definitionRunCommand("test-image"));
    }

    @Test
    void definitionVerifierRejectsMissingPartialOrSkippedTestResults() {
        requireDefinitionTests("....\nRan 4 tests in 0.1s\n\nOK\n");
        for (String output : List.of("", "OK\n", "Ran 0 tests in 0.1s\n\nOK\n",
                "Ran 3 tests in 0.1s\n\nOK\n", "Ran 4 tests in 0.1s\n\nOK (skipped=1)\n",
                "Ran 4 tests in 0.1s\n\nFAILED (failures=1)\n")) {
            assertThrows(AssertionError.class, () -> requireDefinitionTests(output), output);
        }
    }

    @Test
    void acceptsTheActualPinnedMavenVersion() {
        requirePinnedMaven("Apache Maven 3.10.2 (61b8bc355f4c4325463c22aa9afe4e7811a290f8)\n"
            + "Maven home: /opt/apache-maven-3.10.2\n");
    }

    @Test
    void rejectsMissingOrDifferentMavenVersions() {
        for (String output : List.of("", "mvn: not found\n", "Apache Maven 3.9.15\n",
                "Apache Maven 3.10.20\n", "Apache Maven 3.10.2-rc1\n")) {
            assertThrows(AssertionError.class, () -> requirePinnedMaven(output), output);
        }
    }

    private static void requirePinnedMaven(String output) {
        assertTrue(Pattern.compile("(?m)^Apache Maven 3\\.10\\.2(?:\\s|$)").matcher(output).find(),
            () -> "Expected the pinned Apache Maven 3.10.2; actual output:\n" + output);
    }
}
