package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MavenSeparatedSymPyRuntimeAuthorityContractTest {

  @Test
  void mavenCiRunsUnchangedSymPyRuntimeTestsOnAnIndependentRunner()
      throws IOException {
    Path root = repositoryRoot();
    String workflow = Files.readString(root.resolve(
        ".github/workflows/gradle.yml"));
    String jmh = section(
        workflow,
        "  jmh-verification:\n",
        "  sympy-runtime-verification:\n");
    String sympy = section(
        workflow,
        "  sympy-runtime-verification:\n",
        "  maven-product-verification:\n");

    assertFalse(workflow.contains("gradle-verification"));
    assertFalse(workflow.contains("ORG_GRADLE_PROJECT_"));

    assertTrue(jmh.contains("-pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify"));
    assertFalse(jmh.contains("setup-gradle"));
    assertFalse(jmh.contains(
        "bash gradle/run-isolated-sympy-runtime-authority.sh"),
        "runtime tests must not remain serialized after benchmark measurement");
    assertFalse(jmh.contains("sympy-runtime-checkout"));
    assertTrue(jmh.contains("needs: preflight-contracts"),
        "the benchmark authority starts independently after the fast preflight");

    assertTrue(sympy.contains("actions/checkout@"),
        "the runtime authority must start from a separate fresh checkout");
    assertFalse(sympy.contains("gradle/actions/setup-gradle@"));
    assertFalse(sympy.contains("apt-get"));
    assertTrue(sympy.contains(
        "mvn --batch-mode --no-transfer-progress -Pfull -pl regelsuche-math-sympy -am verify"));
    assertFalse(sympy.contains("gradle/run-isolated-sympy-runtime-authority.sh"));
    assertFalse(sympy.contains(
        "bash gradle/run-isolated-jmh-authority.sh"));
    assertFalse(sympy.contains("working-directory: sympy-runtime-checkout"));
    assertTrue(sympy.contains("needs: preflight-contracts"),
        "the runtime authority starts concurrently with JMH after the fast preflight");
    assertTrue(sympy.contains(
        "regelsuche-math-sympy/target/failsafe-reports/**"));
    assertTrue(sympy.contains(
        "regelsuche-math-sympy/target/reports/sympy-runtime/**"));
    assertTrue(sympy.contains(
        "regelsuche-math-sympy/target/site/jacoco/**"));
    assertFalse(sympy.contains(
        "REGELSUCHE_SEPARATE_SYMPY_RUNTIME_AUTHORITY"),
        "the isolated authority must not inherit the delegation marker");
    assertTrue(sympy.contains("if-no-files-found: error"));
  }

  @Test
  void changedGraalpyLockIsRegeneratedBeforeRuntimeQualification() throws IOException {
    String workflow = Files.readString(repositoryRoot().resolve(".github/workflows/gradle.yml"));
    String sympy = section(workflow, "  sympy-runtime-verification:\n",
        "  maven-product-verification:\n");
    String lockCheck = section(sympy,
        "      - name: Regenerate changed GraalPy lock and require exact parity\n",
        "      - name: Run the complete SymPy runtime suite with coverage inside the pinned worker\n");
    assertTrue(lockCheck.contains("if: github.event_name == 'pull_request'"));
    assertTrue(lockCheck.contains("LOCK_BASE_SHA: ${{ github.event.pull_request.base.sha }}"));
    assertTrue(lockCheck.contains("run: mvn --batch-mode --no-transfer-progress"
        + " -pl maven-build-contract -Dtest=MavenGraalPyLockRegenerationTest"
        + " -Dregelsuche.graalpy.verifyLock=true"
        + " -Dregelsuche.graalpy.baseSha=\"$LOCK_BASE_SHA\" test"),
        "lock regeneration and comparison belong to checkout-owned Maven/JUnit");
    assertFalse(lockCheck.contains("git diff"));
    assertFalse(lockCheck.contains("rm --"));
    assertFalse(lockCheck.contains("continue-on-error"));
  }

  @Test
  void mavenModuleBoundaryKeepsTheCompleteBoundedRuntimeQualification()
      throws IOException {
    Path root = repositoryRoot();
    String build = Files.readString(root.resolve("regelsuche-math-sympy/pom.xml"));
    assertFalse(Files.exists(root.resolve("gradle/run-isolated-sympy-runtime-authority.sh")));
    String bootstrapTest = Files.readString(root.resolve(
        "regelsuche-math-sympy/src/test/java/de/regelsuche/math/sympy/"
            + "GraalPySymPyRuntimeBootstrapTest.java"));
    String recoveryTest = Files.readString(root.resolve(
        "regelsuche-math-sympy/src/test/java/de/regelsuche/math/sympy/"
            + "GraalPySymPyRuntimeTest.java"));

    assertTrue(build.contains("<test>de.regelsuche.math.sympy.SympyRuntimeContainerIT</test>"));
    assertTrue(build.contains("<skipTests>false</skipTests>"));
    assertTrue(build.contains("<failIfNoTests>true</failIfNoTests>"));
    assertTrue(build.contains("<failIfNoSpecifiedTests>true</failIfNoSpecifiedTests>"));
    assertTrue(build.contains("<goal>integration-test</goal><goal>verify</goal>"));
    assertFalse(build.contains("REGELSUCHE_SEPARATE_SYMPY_RUNTIME_AUTHORITY"));

    assertTrue(bootstrapTest.contains("Duration.ofSeconds(20)"),
        "the bootstrap cold-start assertion must remain bounded");
    assertTrue(recoveryTest.contains(
        "private static final Duration COMPLETION_TIMEOUT = Duration.ofMinutes(1);"),
        "recovery completion must remain explicitly bounded");
    assertTrue(recoveryTest.contains("Duration.ofNanos(1)"),
        "the deliberate timeout stimulus must not be relaxed");
    assertTrue(
        recoveryTest.split("COMPLETION_TIMEOUT", -1).length - 1 == 4,
        "all three successful recovery phases must use the bounded timeout");
    assertFalse(recoveryTest.contains("Duration.ofSeconds(20)"),
        "recovery correctness must not depend on a cold-start SLO");
    assertFalse(bootstrapTest.contains("@Disabled"));
    assertFalse(recoveryTest.contains("@Disabled"));
  }

  private static String section(String text, String start, String end) {
    int from = text.indexOf(start);
    assertTrue(from >= 0, () -> "missing workflow section " + start.strip());
    int to = text.indexOf(end, from + start.length());
    assertTrue(to > from, () -> "missing workflow section " + end.strip());
    return text.substring(from, to);
  }

  private static Path repositoryRoot() {
    String configured = System.getProperty("regelsuche.repositoryRoot");
    assertNotNull(configured,
        "Maven must expose maven.multiModuleProjectDirectory to tests");
    return Path.of(configured).toAbsolutePath().normalize();
  }
}
