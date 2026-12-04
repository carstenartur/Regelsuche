package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
  void correctnessCiDetachesOnlyTheSeparatelyRequiredJmhGraph()
      throws IOException {
    String script = Files.readString(repositoryRoot().resolve(
        "gradle/separated-jmh-authority.gradle"));

    assertTrue(script.contains(
        "providers.gradleProperty(\n    'separateJmhAuthority')"));
    assertTrue(script.contains("gradle.projectsEvaluated"),
        "dependency edges must be detached after every project declared them");
    assertTrue(script.contains("rootJmhTaskNames.contains(task.name)"));
    assertTrue(script.contains("appJmhTaskNames.contains(task.name)"));
    assertTrue(script.contains("sympyJmhTaskNames.contains(task.name)"));
    assertEquals(3, occurrences(script, "setDependsOn([])"),
        "root, app and SymPy benchmark terminals must drop duplicate prerequisites");
    assertEquals(3, occurrences(script, "enabled = false"));

    assertFalse(script.contains("tasks.register('jmhAuthority')"));
    String workflow = Files.readString(repositoryRoot().resolve(".github/workflows/gradle.yml"));
    String job = workflow.substring(workflow.indexOf("  jmh-verification:\n"), workflow.indexOf("  sympy-runtime-verification:\n"));
    assertTrue(job.contains("--fail-at-end -Pjmh-qualification"));
    assertTrue(job.contains("-pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify"));
    assertTrue(job.contains("JmhWarmupMigrationTest,JmhRegressionV3VerifierTest"));
    assertFalse(job.contains("./gradlew"));
    assertFalse(job.contains("apt-get"));
    assertFalse(job.contains("setup-gradle"));

    assertFalse(script.contains("warmup"));
    assertFalse(script.contains("iteration"));
    assertFalse(script.contains("maxParallelForks"));
    assertFalse(script.contains("filter {"));
  }

  @Test
  void localJmhInstructionsUseTheSameMavenCommandsAsTheIsolatedJob()
      throws IOException {
    Path root = repositoryRoot();
    String workflow = Files.readString(root.resolve(".github/workflows/gradle.yml"));
    String job = workflow.substring(workflow.indexOf("  jmh-verification:\n"),
        workflow.indexOf("  sympy-runtime-verification:\n")).replaceAll("\\s+", " ");
    String documentation = Files.readString(root.resolve("docs/testing.md"));
    String replay = "mvn --batch-mode --no-transfer-progress -pl regelsuche-quality "
        + "-Dtest=JmhWarmupMigrationTest,JmhRegressionV3VerifierTest,JmhPublicationTest,"
        + "JmhAllocationReportMainTest,SympyFactorizationReportTest verify";
    String measure = "mvn --batch-mode --no-transfer-progress --fail-at-end "
        + "-Pjmh-qualification -pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify";
    for (String command : List.of(replay, measure)) {
      assertTrue(job.contains(command), "CI must execute " + command);
      assertTrue(documentation.contains(command), "Document the direct Maven command: " + command);
    }
    assertTrue(documentation.replace("\r\n", "\n").contains(replay + " &&\n" + measure),
        "The second local command must not run when the first fails");
    assertFalse(documentation.contains("./gradlew verifyJmhBenchmark"));
    assertFalse(Files.exists(root.resolve("scripts/run-jmh-benchmark-verification.sh")));
  }

  private static int occurrences(String text, String value) {
    int count = 0;
    int offset = 0;
    while ((offset = text.indexOf(value, offset)) >= 0) {
      count++;
      offset += value.length();
    }
    return count;
  }

  private static Path repositoryRoot() {
    String configured = System.getProperty("regelsuche.repositoryRoot");
    assertNotNull(configured,
        "Maven must expose maven.multiModuleProjectDirectory to tests");
    return Path.of(configured).toAbsolutePath().normalize();
  }
}
