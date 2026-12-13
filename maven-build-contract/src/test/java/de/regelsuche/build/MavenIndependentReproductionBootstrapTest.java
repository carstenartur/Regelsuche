package de.regelsuche.build;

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
    @Test
    @EnabledIfSystemProperty(named = "regelsuche.reproduction.bootstrap", matches = "true")
    void pinnedMavenStartsWithoutHostSourcesOrRuntimeNetwork(@TempDir Path temporary) throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        Path context = Files.createDirectory(temporary.resolve("empty-context"));
        Path reports = root.resolve("maven-build-contract/target/surefire-reports/maven-bootstrap");
        Files.createDirectories(reports);
        Path evidence = Files.createTempDirectory(reports, "run-");
        String image = "regelsuche-maven-v5-bootstrap:" + UUID.randomUUID();
        MavenCavaContainerQualification.command(root, evidence, "container-definition", List.of(
            "python3", "-B", "scripts/test-independent-reproduction-container.py"), Duration.ofMinutes(1));
        System.out.print(Files.readString(evidence.resolve("container-definition.log")));
        MavenCavaContainerQualification.command(root, evidence, "build", List.of(
            "docker", "build", "--target", "maven-bootstrap", "--file",
            root.resolve("reproduction/environments/v5/Dockerfile.reproduction").toString(),
            "--tag", image, context.toString()), Duration.ofMinutes(5));
        MavenCavaContainerQualification.command(root, evidence, "version", List.of(
            "docker", "run", "--rm", "--network", "none", "--entrypoint", "mvn", image, "--version"),
            Duration.ofMinutes(1));
        String version = Files.readString(evidence.resolve("version.log"));
        requirePinnedMaven(version);
        System.out.print(version);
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
