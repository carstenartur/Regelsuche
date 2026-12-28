package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Legacy shell authority budget for #749. This is an inventory, not permission
 * to add Python, Gradle or another host language to the Maven reactor.
 * A legacy line can be removed without relaxing this contract. The remaining
 * shell authorities must be retired before Maven-only can be claimed.
 */
class MavenGradleHostRuntimeInventoryContractTest {
  private static final Pattern HOST_RUNTIME = Pattern.compile(
      "(?i)\\b(?:python\\d*(?:\\.\\d+)?|pypy\\d*(?:\\.\\d+)?|pip\\d*|pipx|uvx?|node(?:js)?|npm|npx|pnpm|yarn|corepack|deno|bunx?|perl|ruby|"
          + "powershell|pwsh|gradlew|schema_python|pilot_python|python_executable)\\b");

  // A standalone installed Gradle launcher is also a host authority. Match
  // shell-token boundaries, not Gradle directory names or log file suffixes.
  private static final Pattern INSTALLED_GRADLE = Pattern.compile(
      "(?i)(?:^|[\\s/\\\\\"'`=;|&()<>])gradle(?:\\.bat|\\.cmd)?(?=$|[\\s\"'`;|&()<>])");

  // Checkout-owned verification wrappers are transitional authority, not additional
  // Maven-approved producers. Freeze exact invocation lines from main@99de5c049fae.
  // Removing a legacy driver is allowed; adding, editing or duplicating one is not.
  private static final Map<String, List<String>> RETAINED_SCRIPT_WRAPPER_LINES = Map.ofEntries(
      Map.entry("scripts/freeze-flagship-rewrite-program.sh", List.of(
          "python3 - \"${repository_root}\" \"${validation_private}\" \"${final_test_private}\" <<'PY'",
          "validation_private=$(python3 -c \\",
          "final_test_private=$(python3 -c \\",
          "exec ./gradlew \\"
      )),
      Map.entry("scripts/verify-python-client.sh", List.of(
          "task_reports=\"$task_root/build/reports/python-client\"",
          "task_work_root=\"$task_root/build/tmp/python-client-validation\"",
          "python3 -m venv \"$task_work/build-venv\"",
          "\"$task_work/build-venv/bin/python\" -m pip wheel \"$task_root/python\" --no-deps --wheel-dir \"$task_work/wheels\" > \"$task_reports/build.log\" 2>&1",
          "python3 -m venv \"$task_work/venv\"",
          "\"$task_work/venv/bin/python\" -m pip install --no-index \"${task_wheels[0]}\" > \"$task_reports/install.log\" 2>&1",
          "\"$task_work/venv/bin/python\" -m unittest discover -s \"$task_root/python/tests\" -v > \"$task_reports/unit.log\" 2>&1",
          "\"$task_work/venv/bin/python\" -m regelsuche verify \"$task_root/docs/examples/linear-solution.json\" > \"$task_reports/offline.json\"",
          "task_distribution=\"$(python3 - \"$task_root\" \"$task_work\" <<'PY'",
          "REGELSUCHE_TEST_LAUNCHER=\"$task_distribution/bin/regelsuche\" \"$task_work/venv/bin/python\" \"$task_root/python/tests/live_client.py\" > \"$task_reports/live.json\"",
          "\"$task_work/venv/bin/python\" -m regelsuche verify \"$task_reports/java-example.json\" > \"$task_reports/java-example-verification.json\"",
          "printf '%s\\n' 'Python wheel, offline proof, live Java server and external Java example verified.'"
      ))
  );

  @Test
  void nativeScalarReferenceRequiresAnOfflineImmutableContainerRuntime() throws IOException {
    Path root = MavenPomTestSupport.repositoryRoot();
    String script = Files.readString(root.resolve("scripts/reproduce-native-scalar-saturation.sh"));
    String producer = Files.readString(root.resolve(
        "regelsuche-release/src/maven-test/java/de/regelsuche/release/NativeScalarReproductionIT.java"));
    assertTrue(script.contains("mvn -B -ntp -pl regelsuche-benchmarks -am"));
    assertTrue(!script.contains("./gradlew"));
    assertTrue(script.contains("mvn -B -ntp -Pnative-scalar-reproduction -pl regelsuche-release -am verify"));
    assertTrue(producer.contains(".withNetworkMode(\"none\")"));
    assertTrue(producer.contains(".withReadonlyRootfs(true)"));
    assertTrue(producer.contains("inspection.getImageId()"));
    assertTrue(producer.contains("imageId.matches(\"sha256:[0-9a-f]{64}\")"));
    assertTrue(producer.contains("sympy_rule_reference/reference.py"));
  }

  @Test
  void repositoryVerificationWrappersCannotGainUndeclaredHostRuntimeCommands() throws IOException {
    Path root = MavenPomTestSupport.repositoryRoot().resolve("scripts");
    try (Stream<Path> files = Files.walk(root)) {
      for (Path file : files.filter(Files::isRegularFile)
          .filter(p -> p.getFileName().toString().endsWith(".sh")).toList()) {
        String relative = root.relativize(file).toString().replace('\\', '/');
        rejectNewRuntimeLines("scripts/" + relative,
            Files.readString(file, StandardCharsets.UTF_8), RETAINED_SCRIPT_WRAPPER_LINES);
      }
    }
  }

  @Test
  void rootScriptInventoryRejectsNewDuplicatedAndChangedHostDrivers() {
    String retired = "scripts/run-comparative-benchmarks-verification.sh";
    assertThrows(AssertionError.class,
        () -> rejectNewRuntimeLines(retired, "exec ./gradlew --no-daemon verifyComparativeBenchmarks \"$@\"",
            RETAINED_SCRIPT_WRAPPER_LINES));
    String script = "scripts/verify-python-client.sh";
    String retained = "python3 -m venv \"$task_work/venv\"";
    rejectNewRuntimeLines(script, retained, RETAINED_SCRIPT_WRAPPER_LINES);
    assertThrows(AssertionError.class,
        () -> rejectNewRuntimeLines(script, retained + "\n" + retained,
            RETAINED_SCRIPT_WRAPPER_LINES));
    assertThrows(AssertionError.class,
        () -> rejectNewRuntimeLines(script, "exec ./gradlew --no-daemon newGate",
            RETAINED_SCRIPT_WRAPPER_LINES));
    for (String newHost : List.of("python3 -m pip install package",
        "node verification.js", "npm run test", "exec ./gradlew check")) {
      assertThrows(AssertionError.class,
          () -> rejectNewRuntimeLines("scripts/new-verification.sh", newHost,
              RETAINED_SCRIPT_WRAPPER_LINES));
    }
  }

  @Test
  void comparativeBenchmarkWrapperDelegatesToTheFullMavenLifecycle() throws IOException {
    Path root = MavenPomTestSupport.repositoryRoot();
    String script = Files.readString(
        root.resolve("scripts/run-comparative-benchmarks-verification.sh"),
        StandardCharsets.UTF_8);
    assertTrue(script.contains("cd \"$ROOT_DIR\""));
    assertTrue(script.contains("if (( $# != 0 )); then"));
    assertTrue(script.contains("exit 2"));
    assertTrue(script.stripTrailing().endsWith("exec mvn -B -ntp -Pfull verify"));
    assertTrue(!script.contains("./gradlew"));
    assertTrue(!script.contains("\"$@\""));
  }

  @Test
  void solverPortfolioRequiresMavenAndPinnedLiveTests() throws IOException {
    Path root = MavenPomTestSupport.repositoryRoot();
    String script = "scripts/run-solver-portfolio-verification.sh";
    assertTrue(Files.mismatch(root.resolve(script),
        root.resolve("scripts/run-comparative-benchmarks-verification.sh")) == -1L);
    for (String line : List.of("python3 -m venv \"$VENV\"", "./gradlew test")) {
      assertThrows(AssertionError.class,
          () -> rejectNewRuntimeLines(script, line, RETAINED_SCRIPT_WRAPPER_LINES));
    }
    String worker = Files.readString(root.resolve(
        "regelsuche-quality-aggregate/src/test/java/de/regelsuche/release/MavenPublicReproductionIT.java"), StandardCharsets.UTF_8);
    assertTrue(worker.contains("de.regelsuche.solver.portfolio.PinnedSolverSuite"));
    assertTrue(worker.contains("scripts/verify-solver-portfolio-evidence.py"));
  }

  @Test
  void capabilityStatusWrapperDelegatesToTheFullMavenLifecycle() throws IOException {
    Path root = MavenPomTestSupport.repositoryRoot();
    String script = Files.readString(
        root.resolve("scripts/run-capability-status-verification.sh"), StandardCharsets.UTF_8);
    String authoritativeWrapper = Files.readString(
        root.resolve("scripts/run-comparative-benchmarks-verification.sh"), StandardCharsets.UTF_8);
    assertTrue(script.equals(authoritativeWrapper), "capability status must use the same full Maven delegation");
    assertThrows(AssertionError.class, () -> rejectNewRuntimeLines(
        "scripts/run-capability-status-verification.sh", "exec ./gradlew verifyCapabilityStatus",
        RETAINED_SCRIPT_WRAPPER_LINES));
  }

  @Test
  void domainQualificationWrapperDelegatesToTheFullMavenLifecycle() throws IOException {
    Path root = MavenPomTestSupport.repositoryRoot();
    String script = Files.readString(
        root.resolve("scripts/run-domain-generic-qualification-verification.sh"), StandardCharsets.UTF_8);
    String authoritativeWrapper = Files.readString(
        root.resolve("scripts/run-comparative-benchmarks-verification.sh"), StandardCharsets.UTF_8);
    assertTrue(script.equals(authoritativeWrapper), "domain qualification must use full Maven delegation");
    assertThrows(AssertionError.class, () -> rejectNewRuntimeLines(
        "scripts/run-domain-generic-qualification-verification.sh", "exec ./gradlew runDomainGenericQualification",
        RETAINED_SCRIPT_WRAPPER_LINES));
  }

  @Test
  void existingShellAdaptersCannotGainUndeclaredHostRuntimeCommands() throws IOException {
    Path root = MavenPomTestSupport.repositoryRoot().resolve("gradle");
    try (Stream<Path> files = Files.walk(root)) {
      for (Path file : files.filter(Files::isRegularFile)
          .filter(p -> p.getFileName().toString().endsWith(".sh")).toList()) {
        String relative = root.relativize(file).toString().replace('\\', '/');
        rejectNewRuntimeLines(relative, Files.readString(file, StandardCharsets.UTF_8));
      }
    }
  }

  @Test
  void newScriptCannotIntroducePythonNodeOrGradleAuthorities() {
    for (String command : List.of(
        "python3 -m unittest discover",
        "env -u GITHUB_SHA /usr/bin/python3 check.py",
        "NODE_ENV=test node ./verify.js",
        "npm run test",
        "exec ./gradlew test",
        "pilot_python=/tmp/venv/bin/python",
        "pilot_python=\\${HOST_RUNTIME:-python3}",
        "pwsh -File build.ps1",
        "pypy3 -m unittest tests",
        "uv run python -m unittest tests",
        "uvx my-test-runner",
        "pipx run check-package",
        "pnpm test",
        "yarn test",
        "corepack pnpm test",
        "bun run test",
        "deno test")) {
      assertThrows(AssertionError.class,
          () -> rejectNewRuntimeLines("new-authority.sh", "#!/bin/bash\n" + command + "\n"),
          "new runtime must not be silently authorized: " + command);
    }
  }

  @Test
  void executableShebangsCannotSmuggleUnapprovedHostRuntimes() {
    for (String shebang : List.of(
        "#!/usr/bin/env python3",
        "#!/usr/bin/python3",
        "#!/usr/bin/env node",
        "#!/usr/bin/env -S uv run python",
        "#!/usr/bin/env pypy3",
        "#!/usr/bin/env bun")) {
      String script = shebang + "\n" + "echo fixture\n";
      assertThrows(AssertionError.class,
          () -> rejectNewRuntimeLines("scripts/new-verification.sh", script,
              RETAINED_SCRIPT_WRAPPER_LINES), shebang);
      assertThrows(AssertionError.class,
          () -> rejectNewRuntimeLines("new-authority.sh", script), shebang);
    }
    // Ordinary shell shebangs and non-executable comments stay permitted.
    rejectNewRuntimeLines("scripts/new-verification.sh",
        "#!/usr/bin/env bash\n# python3 -m do_not_execute\necho fixture\n",
        RETAINED_SCRIPT_WRAPPER_LINES);
    rejectNewRuntimeLines("new-authority.sh",
        "#!/bin/sh\n# node do_not_execute.js\necho fixture\n");
  }

  @Test
  void alternateNodeAndBunLaunchersCannotEnterShellAuthority() {
    for (String command : List.of(
        "nodejs ./verify.js",
        "/usr/bin/nodejs ./verify.js",
        "env NODE_ENV=test nodejs ./verify.js",
        "bunx eslint .",
        "/usr/bin/bunx eslint .",
        "env bunx eslint .",
        "#!/usr/bin/env nodejs",
        "#!/usr/bin/env -S bunx eslint")) {
      assertThrows(AssertionError.class,
          () -> rejectNewRuntimeLines("scripts/new-verification.sh", command,
              RETAINED_SCRIPT_WRAPPER_LINES), command);
      assertThrows(AssertionError.class,
          () -> rejectNewRuntimeLines("new-authority.sh", command), command);
    }
    for (String harmless : List.of(
        "#!/usr/bin/env bash\necho fixture\n",
        "# nodejs do_not_execute.js",
        "# bunx eslint .",
        "echo nodejsx",
        "echo bunxyz")) {
      rejectNewRuntimeLines("scripts/new-verification.sh", harmless,
          RETAINED_SCRIPT_WRAPPER_LINES);
      rejectNewRuntimeLines("new-authority.sh", harmless);
    }
  }

  @Test
  void installedGradleLaunchersCannotEnterShellAuthority() {
    for (String command : List.of(
        "gradle check",
        "exec gradle --no-daemon check",
        "/usr/bin/gradle check",
        "\"/opt/gradle/bin/gradle\" check",
        "env GRADLE_OPTS=-Xmx1g gradle check",
        "command gradle check",
        "result=$(gradle check)",
        "result=`gradle check`",
        "gradle.bat check",
        "gradle.cmd check",
        "gradle>build/result.log",
        "#!/usr/bin/env gradle")) {
      assertThrows(AssertionError.class,
          () -> rejectNewRuntimeLines("scripts/new-verification.sh", command,
              RETAINED_SCRIPT_WRAPPER_LINES), command);
      assertThrows(AssertionError.class,
          () -> rejectNewRuntimeLines("new-authority.sh", command), command);
    }
    for (String harmless : List.of(
        "# gradle check is not executed",
        "echo gradle/flagship-rewrite-program-freeze.init.gradle",
        "tee build/logs/solver-portfolio-gradle.log",
        "tee \"$REPORT_ROOT/gradle-first.log\"",
        "echo .gradle/cache",
        "echo gradleTooling")) {
      rejectNewRuntimeLines("scripts/new-verification.sh", harmless,
          RETAINED_SCRIPT_WRAPPER_LINES);
      rejectNewRuntimeLines("new-authority.sh", harmless);
    }
  }

  @Test
  void retiredPolynomialDriversCannotReturn() {
    assertThrows(AssertionError.class,
        () -> rejectNewRuntimeLines("run-historical-sympy-comparison.sh",
            "python3 -m venv build/historical-sympy-venv"));
    assertThrows(AssertionError.class,
        () -> rejectNewRuntimeLines("run-knowledge-lifecycle-improvement.sh",
            "python3 -m venv build/knowledge-lifecycle-venv"));
    assertThrows(AssertionError.class,
        () -> rejectNewRuntimeLines("run-native-polynomial-comparison.sh",
            "python3 -m venv build/native-polynomial-venv"));
    assertThrows(AssertionError.class,
        () -> rejectNewRuntimeLines("test-polynomial-controllers.sh",
            "python3 -m venv build/typed-external-polynomial-venv"));
    assertThrows(AssertionError.class,
        () -> rejectNewRuntimeLines("run-typed-external-polynomial-comparison.sh",
            "env -u GITHUB_SHA ./gradlew --no-daemon --no-configuration-cache --max-workers=2"));
  }

  private static void rejectNewRuntimeLines(String script, String contents) {
    rejectNewRuntimeLines(script, contents, Map.of());
  }

  private static void rejectNewRuntimeLines(String script, String contents,
      Map<String, List<String>> retainedLegacyLines) {
    List<String> remaining = new ArrayList<>(
        retainedLegacyLines.getOrDefault(script, List.of()));
    for (String original : contents.split("\\R")) {
      String line = original.strip();
      if (line.isEmpty() || (line.startsWith("#") && !line.startsWith("#!"))
          || (!HOST_RUNTIME.matcher(line).find() && !INSTALLED_GRADLE.matcher(line).find())) {
        continue;
      }
      assertTrue(remaining.remove(line),
          () -> script + " adds, alters or duplicates an undeclared host runtime command: " + line);
    }
  }
}
