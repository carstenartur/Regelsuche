package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class MavenSeparatedJmhDependencyGraphContractTest {

  @Test
  void localJmhInstructionsUseTheSameMavenCommandsAsTheIsolatedJob()
      throws IOException {
    Path root = repositoryRoot();
    String workflow = Files.readString(root.resolve(".github/workflows/gradle.yml"));
    String job = workflow.substring(workflow.indexOf("  jmh-verification:\n"),
        workflow.indexOf("  sympy-runtime-verification:\n")).replaceAll("\\s+", " ");
    String documentation = Files.readString(root.resolve("docs/testing.md"))
        .replace("\\\r\n", " ").replace("\\\n", " ")
        .replaceAll("\\s+", " ").replace("mvn -B -ntp", "mvn --batch-mode --no-transfer-progress");
    String replay = "mvn --batch-mode --no-transfer-progress -pl regelsuche-quality "
        + "-Dtest=JmhWarmupMigrationTest,JmhRegressionV3VerifierTest,JmhRegressionV3CliParityTest,JmhPublicationTest,"
        + "JmhAllocationReportMainTest,SympyFactorizationReportTest verify";
    String measure = "mvn --batch-mode --no-transfer-progress --fail-at-end "
        + "-Pjmh-qualification -pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify";
    for (String command : List.of(replay, measure)) {
      assertTrue(job.contains(command), "CI must execute " + command);
      assertTrue(documentation.contains(command), "Document the direct Maven command: " + command);
    }
    assertTrue(Files.isRegularFile(root.resolve(
        "regelsuche-quality/src/test/java/de/regelsuche/quality/jmh/JmhRegressionV3CliParityTest.java")),
        "The required frozen CLI test must not disappear from the selected suite");
    assertTrue(documentation.contains(replay + " && " + measure),
        "The second local command must not run when the first fails");
    assertFalse(documentation.contains("./gradlew verifyJmhBenchmark"));
    assertFalse(Files.exists(root.resolve("scripts/run-jmh-benchmark-verification.sh")));
  }

  private static Path repositoryRoot() {
    String configured = System.getProperty("regelsuche.repositoryRoot");
    assertNotNull(configured,
        "Maven must expose maven.multiModuleProjectDirectory to tests");
    return Path.of(configured).toAbsolutePath().normalize();
  }
}
