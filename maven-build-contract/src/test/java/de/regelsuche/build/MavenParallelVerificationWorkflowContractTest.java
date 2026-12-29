package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.directChild;
import static de.regelsuche.build.MavenPomTestSupport.directChildText;
import static de.regelsuche.build.MavenPomTestSupport.directChildTexts;
import static de.regelsuche.build.MavenPomTestSupport.parse;
import static de.regelsuche.build.MavenPomTestSupport.withoutResourceTelemetry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

class MavenParallelVerificationWorkflowContractTest {
  private static final ObjectMapper YAML = new ObjectMapper(YAMLFactory.builder()
      .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());
  private static final String PLAYWRIGHT_VERSION = "1.66.1";
  private static final String FULL_MAVEN_COMMAND =
      "mvn --batch-mode --no-transfer-progress -Pfull,web-workbench-image,autopilot-container verify";
  private static final String SDK_DISTRIBUTION_AUTHORITY = "optimization-sdk-distribution";
  private static final String SDK_DISTRIBUTION_COMMAND =
      "mvn --batch-mode --no-transfer-progress -Psdk-release -pl maven-build-contract"
          + " -Dtest=MavenOptimizationSdkDistributionTest,MavenOptimizationSdkBuildIsolationTest test";
  private static final String GIT_FREE_AUTHORITY = "maven-git-free-verification";
  private static final String FULL_CACHE_SETUP =
      "${{ steps.full-reactor-cache.outputs.cache-matched-key == '' && 'maven' || '' }}";
  private static final String COVERAGE_PROFILE = "verify-maven-coverage";
  private static final String COVERAGE_MAVEN_COMMAND =
      "mvn --batch-mode --no-transfer-progress -pl regelsuche-quality"
          + " -P" + COVERAGE_PROFILE + " -DskipTests verify";
  private static final String COVERAGE_STEP = "Verify complete Maven coverage and render standard JaCoCo pages";
  private static final String MAVEN_COVERAGE_ROOT = "regelsuche.coverage.mavenEvidenceRoot";

  private static final Set<String> SHOWCASE_AUTHORITIES = Set.of(
      "preflight-contracts", "maven-product-verification", "jmh-verification", "sympy-runtime-verification",
      SDK_DISTRIBUTION_AUTHORITY);
  private static final Set<String> REQUIRED_ROUTINE_AUTHORITIES = Set.of(
      GIT_FREE_AUTHORITY,
      "typed-external-polynomial-comparison", "checked-proofs", "native-scalar-reproduction",
      "maven-polynomial-qualification", "maven-native-polynomial-study", "maven-typed-polynomial-study",
      "maven-schema-polynomial-study", "maven-student-sdk-archive-qualification",
      "released-software-examples", "silverbox-scorer-qualification");
  private static final Pattern FAILURE_TERM =
      Pattern.compile("needs\\.([A-Za-z][A-Za-z0-9_-]*)\\.result != 'success'");
  private static final String PR_WORK = "github.event_name == 'pull_request' && !startsWith(github.head_ref, 'release/')";
  private static final String FAST_PR = PR_WORK + " && github.head_ref != 'codex/ci-parallel-evidence'";
  private static final String CONTROL = "!(" + FAST_PR + ")";
  private static final String PRODUCT_ROUTE = "((" + FAST_PR + ") && needs.pr-reactors.result != 'success') || ("
      + CONTROL + " && needs.maven-product-verification.result != 'success')";
  private static final String ARCHIVE_ROUTE = "(" + CONTROL + " && needs.maven-git-free-verification.result != 'success')";
  private static final String ROUTINE_FAILURE_GROUP = " || (github.event_name != 'create' && (";
  private static final String REJECTION_STEP = "Reject incomplete verification authority";

  @Test
  void checkoutAuthoritiesKeepPinnedPackagesAndBoundedMirrorFallback() throws IOException {
    JsonNode jobs = YAML.readTree(repositoryRoot().resolve(
        ".github/workflows/gradle.yml").toFile()).required("jobs");
    for (String authority : List.of("maven-product-verification", GIT_FREE_AUTHORITY)) {
      String script = jobs.required(authority).required("steps").valueStream()
          .map(step -> step.path("run").asText())
          .filter(run -> run.contains("install_checkout_packages()"))
          .findFirst().orElseThrow();
      assertTrue(script.contains("Acquire::http::Timeout=30 -o Acquire::https::Timeout=30"));
      assertTrue(script.contains("Acquire::Retries=1"));
      assertTrue(script.contains("patchelf=0.14.3-1"));
      assertTrue(script.contains("python3-venv"));
      assertTrue(script.contains("z3=4.8.12-1"));
      assertTrue(script.contains("if ! install_checkout_packages; then"));
      assertTrue(script.contains("exit 1\n  fi\n"));
      assertTrue(script.contains("sudo cp \"$original_mirrorlist\" \"$mirrorlist\"\n"
          + "  install_checkout_packages\nfi\n"));
      assertFalse(script.contains("--allow-unauthenticated"));
      assertFalse(script.contains("AllowInsecureRepositories"));
    }
  }

  @Test
  void onlyObsoletePullRequestsCancelRunningVerification() throws IOException {
    JsonNode workflow = YAML.readTree(repositoryRoot().resolve(
        ".github/workflows/gradle.yml").toFile());
    assertEquals("${{ github.event_name == 'pull_request' }}",
        workflow.path("concurrency").path("cancel-in-progress").asText(),
        "main and manually repeated ancestor runs must complete their acceptance evidence");
  }

  @Test
  void reportPublicationRequiresCurrentMainAndSuccessfulRemoteLookup() throws IOException {
    JsonNode workflow = YAML.readTree(repositoryRoot().resolve(
        ".github/workflows/gradle.yml").toFile());
    JsonNode publication = workflow.path("jobs").path("publish-pages");
    assertEquals("verification", publication.path("needs").asText());
    assertEquals("${{ !cancelled() && needs.verification.result == 'success'"
            + " && github.event_name == 'push' && github.ref == 'refs/heads/main' }}",
        publication.path("if").asText(),
        "skipped PR-only reactors must not suppress a verified main publication");
    List<JsonNode> steps = publication.path("steps").valueStream().toList();
    JsonNode publish = steps.getLast();
    assertTrue(publish.path("uses").asText().startsWith("peaceiris/actions-gh-pages@"));
    assertEquals("${{ steps.current-main.outputs.current == 'true' }}",
        publish.path("if").asText(), "a superseded main run must not publish stale reports");
    JsonNode guard = steps.get(steps.size() - 2);
    assertEquals("current-main", guard.path("id").asText());
    assertFalse(guard.has("continue-on-error"));
    String script = guard.path("run").asText();
    assertTrue(script.startsWith("set -euo pipefail\n"),
        "failed remote lookup must stop publication, not reuse a stale local ref");
    assertTrue(script.contains("git ls-remote --exit-code origin refs/heads/main"));
    assertTrue(script.contains("if [[ \"$remote_sha\" == \"$GITHUB_SHA\" ]]; then"));
    assertTrue(script.contains("echo \"current=true\" >> \"$GITHUB_OUTPUT\""));
    assertTrue(script.contains("echo \"current=false\" >> \"$GITHUB_OUTPUT\""));
  }

  @Test
  void scalarReproductionUsesMavenAndRetainsThePublicArtifactLayout() throws IOException {
    Path root = repositoryRoot();
    String scalar = Files.readString(root.resolve("Dockerfile.native-scalar"));
    assertTrue(scalar.contains("mvn -B -ntp -pl regelsuche-benchmarks -am"));
    assertFalse(scalar.contains("./gradlew"));
    String script = Files.readString(root.resolve("scripts/reproduce-native-scalar-saturation.sh"));
    assertTrue(script.contains("mvn -B -ntp -Pnative-scalar-reproduction -pl regelsuche-release -am verify"));
    assertFalse(script.contains("docker build --target scalar-compatibility"));
    var jobs = YAML.readTree(Files.readString(root.resolve(".github/workflows/gradle.yml"))).required("jobs");
    var steps = jobs.required("native-scalar-reproduction").required("steps").valueStream().toList();
    var commands = steps.stream().filter(step -> step.has("run")).map(step -> step.required("run").asText()).toList();
    assertEquals(1, commands.size());
    String command = commands.getFirst();
    assertTrue(command.startsWith("mvn ") && command.contains("-Pnative-scalar-reproduction")
        && command.contains("-Dtest=NativeScalarReferenceTransportTest,NativeScalarWorkerTransferTest") && command.stripTrailing().endsWith(" verify"));
    assertFalse(command.contains("-DskipTests"));
    assertFalse(steps.stream().anyMatch(step -> step.path("uses").asText().startsWith("gradle/actions/")));
    for (var entry : java.util.Map.of(
        "native-scalar-reproduction", "regelsuche-release/target/reports/native-scalar-reproduction/**",
        "native-scalar-failsafe", "regelsuche-release/target/failsafe-reports/TEST-de.regelsuche.release.NativeScalarReproductionIT.xml",
        "native-scalar-worker-transfer", "regelsuche-release/target/surefire-reports/TEST-de.regelsuche.release.NativeScalarWorkerTransferTest.xml",
        "native-scalar-transport", "regelsuche-benchmarks/target/surefire-reports/TEST-de.regelsuche.benchmarks.NativeScalarReferenceTransportTest.xml").entrySet()) {
      var upload = steps.stream().filter(step -> step.path("uses").asText().startsWith("actions/upload-artifact@")
          && entry.getKey().equals(step.path("with").path("name").asText())).findFirst().orElseThrow();
      assertEquals(entry.getValue(), upload.required("with").required("path").asText());
      assertEquals("error", upload.required("with").required("if-no-files-found").asText());
    }
  }

  @Test
  void independentAuthoritiesRunInParallelAndConvergeFailClosed()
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
    String maven = section(
        workflow,
        "  maven-product-verification:\n",
        "  " + GIT_FREE_AUTHORITY + ":\n");
    String convergence = section(
        workflow,
        "  verification:\n",
        "  publish-pages:\n");
    int publicationStart = workflow.indexOf("  publish-pages:\n");
    assertTrue(publicationStart >= 0,
        "missing workflow section publish-pages");
    String publication = workflow.substring(publicationStart);

    assertFalse(workflow.contains("  gradle-verification:"),
        "Maven owns complete product verification; no duplicate Gradle job may remain");
    assertFalse(workflow.contains("./gradlew"));
    assertFalse(workflow.contains("gradle/actions/setup-gradle@"));

    assertTrue(jmh.contains("name: Isolated JMH authority"));
    assertTrue(jmh.contains("actions/checkout@"),
        "the JMH authority must start from an independent checkout");
    assertFalse(jmh.contains("gradle/actions/setup-gradle@"));
    assertFalse(jmh.contains("apt-get"));
    assertTrue(jmh.contains("--fail-at-end -Pjmh-qualification"));
    assertTrue(jmh.contains("-pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify"));
    assertTrue(jmh.contains("JmhWarmupMigrationTest,JmhRegressionV3VerifierTest"));
    assertFalse(jmh.contains("run-isolated-sympy-runtime-authority.sh"),
        "SymPy runtime tests must not remain serialized behind JMH");
    assertFalse(jmh.contains("sympy-runtime-checkout"));
    assertFalse(jmh.contains("-PseparateJmhAuthority=true"),
        "the benchmark runner must not disable its own task graph");
    assertFalse(jmh.contains(FULL_MAVEN_COMMAND));
    assertTrue(jmh.contains("needs: preflight-contracts"),
        "JMH must start concurrently rather than wait for another authority");
    assertTrue(jmh.contains("name: jmh-verification"));
    assertTrue(jmh.contains("if-no-files-found: error"),
        "missing benchmark evidence must fail the isolated authority");

    assertTrue(sympy.contains("name: Isolated SymPy runtime authority"));
    assertTrue(sympy.contains("actions/checkout@"),
        "the SymPy authority must start from an independent checkout");
    assertFalse(sympy.contains("gradle/actions/setup-gradle@"));
    assertFalse(sympy.contains("apt-get"));
    assertTrue(sympy.contains(
        "mvn --batch-mode --no-transfer-progress -Pfull -pl regelsuche-math-sympy -am verify"));
    assertFalse(sympy.contains("gradle/run-isolated-sympy-runtime-authority.sh"));
    assertFalse(sympy.contains("run-isolated-jmh-authority.sh"));
    assertTrue(sympy.contains("needs: preflight-contracts"),
        "SymPy must start concurrently rather than wait for JMH");
    assertFalse(sympy.contains(FULL_MAVEN_COMMAND));
    assertTrue(sympy.contains("name: sympy-runtime-verification"));
    assertTrue(sympy.contains(
        "regelsuche-math-sympy/target/failsafe-reports/**"));
    assertTrue(sympy.contains(
        "regelsuche-math-sympy/target/reports/sympy-runtime/**"));
    assertTrue(sympy.contains(
        "regelsuche-math-sympy/target/site/jacoco/**"));
    assertTrue(sympy.contains("if-no-files-found: error"),
        "missing runtime evidence must fail the isolated authority");
    String sympyProducer = Files.readString(root.resolve(
        "regelsuche-math-sympy/src/maven-test/java/de/regelsuche/math/sympy/SympyRuntimeContainerIT.java"));
    assertTrue(sympyProducer.contains("retainCoverageInputs(root, target);"),
        "isolated worker must retain its own tested classes, sources and execution data");
    assertTrue(sympyProducer.contains("target.resolve(\"site/jacoco/inputs\")"),
        "the independent artifact must retain renderable JaCoCo inputs");
    assertTrue(sympyProducer.contains("target.resolve(\"jacoco.exec\")"));
    assertTrue(sympyProducer.contains("inputs.resolve(\"execution-data/jacoco.exec\")"));


    assertTrue(maven.contains("actions/checkout@"),
        "the Maven authority must start from a separate fresh checkout");
    assertTrue(maven.contains("cache: " + FULL_CACHE_SETUP),
        "legacy Maven dependencies only bootstrap a missing scoped external cache");
    assertTrue(maven.contains("-f playwright-bootstrap/pom.xml"));
    assertTrue(maven.contains(
        "org.codehaus.mojo:exec-maven-plugin:3.5.0:java"));
    assertTrue(maven.contains(FULL_MAVEN_COMMAND),
        "the complete checkout reactor must also run the Web Workbench image suite");
    assertFalse(maven.contains("sdk-release"),
        "SDK reproducibility must run in its required independent authority");
    assertTrue(maven.contains("needs: preflight-contracts"),
        "Maven must begin concurrently rather than wait for another authority");
    assertFalse(maven.contains("actions/download-artifact@"),
        "Maven must not consume another authority's output");
    assertFalse(maven.contains("./gradlew"),
        "the Maven authority must not execute or depend on the Gradle reactor");
    assertEquals(1, occurrences(workflow, FULL_MAVEN_COMMAND),
        "the full Maven contract must execute exactly once per workflow run");

    JsonNode jobs = YAML.readTree(workflow).required("jobs");
    assertRequiredAuthorities(jobs);
    String fullCacheInputs = "**/pom.xml\n.mvn/maven.config";
    assertEquals(fullCacheInputs, mavenCacheInputs(jobs.required("maven-product-verification"), FULL_CACHE_SETUP));
    assertEquals(fullCacheInputs, mavenCacheInputs(jobs.required(GIT_FREE_AUTHORITY), FULL_CACHE_SETUP));
    assertTrue(Files.isRegularFile(root.resolve(".mvn/polynomial-study-cache-scope.txt")),
        "the polynomial reactor cache scope must exist in every checkout");
    for (String job : List.of("maven-native-polynomial-study", "maven-typed-polynomial-study",
        "maven-schema-polynomial-study")) {
      assertExternalPolynomialCache(jobs.required(job));
    }
    for (String job : List.of("preflight-contracts", "maven-polynomial-qualification")) {
      var setup = jobs.required(job).required("steps").valueStream()
          .filter(step -> step.path("uses").asText().startsWith("actions/setup-java@"))
          .findFirst().orElseThrow().required("with");
      assertFalse(setup.path("cache-dependency-path").asText().contains(".mvn/polynomial-study-cache-scope.txt"),
          "short verification must not populate the full polynomial cache: " + job);
    }

    int rejection = convergence.indexOf(
        "- name: Reject incomplete verification authority");
    int checkout = convergence.indexOf("- uses: actions/checkout@");
    int coverage = convergence.indexOf("- name: " + COVERAGE_STEP);
    int mavenDownload = convergence.indexOf("- name: Download the complete measured Maven reactor");
    assertTrue(rejection >= 0 && checkout > rejection && mavenDownload > checkout
        && coverage > mavenDownload,
        "coverage must follow successful producers, checkout and the original Maven measurement download");
    JsonNode coverageStep = jobs.required("verification").required("steps")
        .valueStream().filter(step -> COVERAGE_STEP.equals(step.path("name").asText()))
        .findFirst().orElseThrow();
    assertEquals(COVERAGE_MAVEN_COMMAND, coverageStep.path("run").asText().strip());
    assertFalse(coverageStep.has("if"), "the coverage decision must run for every converged authority set");
    assertFalse(coverageStep.has("continue-on-error"), "a failed coverage decision must fail convergence");
    assertTrue(convergence.contains("name: maven-product-verification"));
    assertTrue(convergence.contains("name: maven-full-reactor-verification"));
    assertTrue(convergence.contains("path: build/authority-evidence/maven"));
    assertFalse(convergence.contains("repository-verification"));
    assertFalse(convergence.contains("build/authority-evidence/sympy"));
    assertFalse(convergence.contains("test -f"),
        "evidence assertions must remain checkout-owned");
    assertFalse(convergence.contains("test ! -e"),
        "staleness assertions must remain checkout-owned");
    assertFalse(convergence.contains("install -D"),
        "evidence joining must remain checkout-owned");
    assertTrue(convergence.contains("name: coverage-verification"));
    assertTrue(convergence.contains(
        "needs.sympy-runtime-verification.result == 'success'"),
        "coverage retention must require the independent runtime authority");
    JsonNode coverageRetention = jobs.required("verification").required("steps")
        .valueStream().filter(step -> "coverage-verification".equals(step.path("with").path("name").asText()))
        .findFirst().orElseThrow();
    assertTrue(compact(coverageRetention.required("if").asText()).contains(
        "needs.maven-product-verification.result == 'success' && (github.event_name == 'create' || "
            + "needs." + GIT_FREE_AUTHORITY + ".result == 'success')"),
        "routine coverage retention must require both Maven authorities");
    assertTrue(convergence.contains("if-no-files-found: error"),
        "the converged coverage report must be retained fail closed");
    assertFalse(convergence.contains("./gradlew"));
    assertFalse(convergence.contains("scripts/generate-ci-pages.py"));
    JsonNode collection = jobs.required("verification").required("steps")
        .valueStream().filter(step -> "Collect complete checkout-owned quality acceptance evidence".equals(step.path("name").asText()))
        .findFirst().orElseThrow();
    assertEquals("mvn --batch-mode --no-transfer-progress -pl regelsuche-release -am "
        + "-Dtest=QualityAcceptancePublicationTest "
        + "-Dsurefire.failIfNoSpecifiedTests=false "
        + "-Dregelsuche.qualityAcceptance.collect=true verify", collection.required("run").asText().strip());
    assertFalse(collection.has("if"));
    assertFalse(collection.has("continue-on-error"));
    assertEquals(2, occurrences(convergence, "mvn "), "coverage and collection must be the only converged Maven invocations");

    assertTrue(publication.contains("needs: verification"),
        "publication must wait for all converged authorities");
    assertTrue(publication.contains("name: maven-product-verification"));
    assertTrue(publication.contains("name: jmh-verification"),
        "published benchmark pages must come from the isolated authority");
    assertTrue(publication.contains("name: coverage-verification"),
        "published coverage must come from the converged authority set");
    assertTrue(workflow.contains(
        "github.event_name == 'create' && "
            + "'Showcase train-freeze authority v1' || "
            + "'Checkout-local ciCheck'"),
        "the existing merge-governance check context must remain stable");
    assertFalse(workflow.contains(" --exclude-task "));
    assertFalse(workflow.contains(" -x "),
        "moving work to required jobs must not use Gradle task exclusion");
  }

  @Test
  void fullAuthoritiesReuseExternalDependenciesAcrossPomChanges() throws IOException {
    Path root = repositoryRoot();
    JsonNode jobs = YAML.readTree(root.resolve(".github/workflows/gradle.yml").toFile()).required("jobs");
    assertEquals(List.of("full-reactor-external-cache-v1", "maven-product-verification", GIT_FREE_AUTHORITY),
        Files.readAllLines(root.resolve(".mvn/full-reactor-cache-scope.txt")));
    for (String authority : List.of("maven-product-verification", GIT_FREE_AUTHORITY)) {
      assertFullReactorCache(jobs.required(authority));
    }
  }

  @Test
  void fullCacheContractRejectsExactOnlyRestoreAndUnfilteredReuse() throws IOException {
    JsonNode jobs = YAML.readTree(repositoryRoot().resolve(
        ".github/workflows/gradle.yml").toFile()).required("jobs");
    for (String authority : List.of("maven-product-verification", GIT_FREE_AUTHORITY)) {
      ObjectNode exactOnly = jobs.required(authority).deepCopy();
      ObjectNode cache = (ObjectNode) fullCacheStep(exactOnly, "full-reactor-cache").required("with");
      cache.put("restore-keys", cache.required("key").asText());
      assertThrows(AssertionError.class, () -> assertFullReactorCache(exactOnly),
          "an exact POM key alone cannot reuse dependencies after a POM change");

      ObjectNode wrongPath = jobs.required(authority).deepCopy();
      ObjectNode path = (ObjectNode) fullCacheStep(wrongPath, "full-reactor-legacy-path");
      path.put("run", path.required("run").asText().replace("$HOME/.m2/repository", "~/.m2/repository"));
      assertThrows(AssertionError.class, () -> assertFullReactorCache(wrongPath),
          "a different literal cache path cannot restore setup-java's cache version");

      ObjectNode unfiltered = jobs.required(authority).deepCopy();
      ((ObjectNode) fullCacheStep(unfiltered, "Seed a fresh Maven repository with external dependencies only"))
          .put("run", "cp -a \"$cache_source\" \"$HOME/.m2/repository\"");
      assertThrows(AssertionError.class, () -> assertFullReactorCache(unfiltered),
          "a legacy cache must never carry stale project artifacts into verification");

      ObjectNode failedProducer = jobs.required(authority).deepCopy();
      ((ObjectNode) fullCacheStep(failedProducer, "Save qualified external full-reactor dependencies"))
          .put("if", "always()");
      assertThrows(AssertionError.class, () -> assertFullReactorCache(failedProducer),
          "failed authorities must not publish the scoped dependency snapshot");
    }
  }

  @Test
  void pilotAndCheckedProofAuthoritiesOwnSeparateMavenCaches() throws IOException {
    Path root = repositoryRoot();
    JsonNode jobs = YAML.readTree(root.resolve(".github/workflows/gradle.yml").toFile()).required("jobs");
    String pilotScope = ".mvn/polynomial-pilot-cache-scope.txt";
    String proofScope = ".mvn/checked-proof-cache-scope.txt";
    assertEquals("polynomial-pilot-cache-v1", Files.readString(root.resolve(pilotScope)).strip());
    assertEquals("checked-proof-cache-v1", Files.readString(root.resolve(proofScope)).strip());
    assertScopedExternalMavenCache(jobs.required("maven-polynomial-qualification"),
        "polynomial-pilot", pilotScope, 1);
    assertScopedExternalMavenCache(jobs.required("checked-proofs"),
        "checked-proof", proofScope, 2);
    for (var entry : jobs.properties()) {
      for (var step : entry.getValue().path("steps")) {
        if (!step.path("uses").asText().startsWith("actions/setup-java@")) {
          continue;
        }
        String inputs = step.path("with").path("cache-dependency-path").asText();
        if (!"maven-polynomial-qualification".equals(entry.getKey())) {
          assertFalse(inputs.contains(pilotScope), "foreign pilot cache producer: " + entry.getKey());
        }
        if (!"checked-proofs".equals(entry.getKey())) {
          assertFalse(inputs.contains(proofScope), "foreign proof cache producer: " + entry.getKey());
        }
      }
    }
  }

  @Test
  void archiveQualificationUsesCurrentProducerArtifactsAndFailsClosed() throws IOException {
    var workflow = YAML.readTree(repositoryRoot().resolve(".github/workflows/gradle.yml").toFile());
    var jobs = workflow.required("jobs");
    var job = jobs.required("typed-external-polynomial-comparison");
    assertEquals("Typed source-only learning comparison", job.required("name").asText());
    assertEquals("github.event_name != 'create'", job.required("if").asText());
    assertEquals("ubuntu-22.04", job.required("runs-on").asText());
    assertEquals(30, job.required("timeout-minutes").asInt());
    assertFalse(job.has("continue-on-error"));
    var steps = job.required("steps").valueStream().toList();
    String revision = "${{ github.event.pull_request.head.sha || github.sha }}";
    var checkout = steps.getFirst();
    assertTrue(checkout.required("uses").asText().startsWith("actions/checkout@"));
    assertEquals(revision, checkout.required("with").required("ref").asText());
    assertFalse(checkout.required("with").required("persist-credentials").asBoolean(true));
    var commands = steps.stream().filter(step -> step.has("run")).toList();
    assertFalse(steps.stream().anyMatch(step ->
        step.path("uses").asText().startsWith("gradle/actions/setup-gradle@")));
    assertEquals(List.of("mvn --batch-mode --no-transfer-progress -pl regelsuche-release -am "
        + "-Dtest=PolynomialArchiveQualificationTest -Dsurefire.failIfNoSpecifiedTests=false "
        + "-Dregelsuche.polynomialArchives.enabled=true test"),
        commands.stream().map(step -> step.required("run").asText().strip()).toList());
    var qualify = commands.getLast();
    assertEquals(revision, qualify.required("env").required("EVIDENCE_REVISION").asText());
    for (String kind : List.of("typed", "native")) {
      String name = "maven-" + kind + "-polynomial-" + revision;
      var download = steps.stream().filter(step -> name.equals(step.path("with").path("name").asText()))
          .findFirst().orElseThrow();
      assertTrue(download.required("uses").asText().startsWith("actions/download-artifact@"));
      assertEquals("build/polynomial-archives/" + kind, download.required("with").required("path").asText());
      assertTrue(steps.indexOf(download) < steps.indexOf(qualify));
    }
    var upload = steps.getLast();
    assertTrue(upload.required("uses").asText().startsWith("actions/upload-artifact@"));
    assertEquals("polynomial-archive-qualification-" + revision, upload.required("with").required("name").asText());
    assertEquals("build/polynomial-archives/qualification.json", upload.required("with").required("path").asText());
    assertEquals("error", upload.required("with").required("if-no-files-found").asText());
    for (var step : steps) {
      assertFalse(step.has("if"));
      assertFalse(step.has("continue-on-error"));
    }
    var aggregate = jobs.required("verification");
    assertFalse(aggregate.required("steps").toString().contains("polynomial-parity"));
    for (String driver : List.of("run-typed-external-polynomial-comparison.sh",
        "test-polynomial-controllers.sh", "run-native-polynomial-comparison.sh",
        "run-checked-schema-comparison.sh")) {
      assertFalse(workflow.toString().contains(driver), driver);
    }
    assertFalse(Files.exists(repositoryRoot().resolve("gradle/run-checked-schema-comparison.sh")));
    assertFalse(Files.exists(repositoryRoot().resolve("gradle/test-polynomial-controllers.sh")));
    assertFalse(Files.exists(repositoryRoot().resolve("gradle/run-typed-external-polynomial-comparison.sh")));
    assertFalse(Files.exists(repositoryRoot().resolve("gradle/run-native-polynomial-comparison.sh")));
    assertEquals(List.of("preflight-contracts", "maven-typed-polynomial-study",
        "maven-native-polynomial-study"), job.required("needs").valueStream().map(n -> n.asText()).toList());
  }

  @Test
  void fullMavenEvidenceIsRetainedBeforeAnotherCheckoutLifecycleCanReplaceIt() throws IOException {
    var workflow = YAML.readTree(Files.readString(repositoryRoot().resolve(".github/workflows/gradle.yml")));
    var steps = workflow.required("jobs").required("maven-product-verification")
        .required("steps").valueStream().toList();
    var product = steps.stream().filter(step -> FULL_MAVEN_COMMAND.equals(
        withoutResourceTelemetry(step.path("run").asText())))
        .findFirst().orElseThrow();
    assertFalse(steps.stream().anyMatch(step ->
        step.path("run").asText().contains("-Dregelsuche.qualityAcceptance.registerArchive=true")),
        "the checkout reactor must run independently of archive preparation");

    var retention = steps.stream()
        .filter(step -> "maven-full-reactor-verification".equals(step.path("with").path("name").asText()))
        .findFirst().orElseThrow(() -> new AssertionError("missing full-reactor report artifact"));
    int produced = steps.indexOf(product);
    int retained = steps.indexOf(retention);
    assertTrue(produced < retained, "the artifact must come from the full product lifecycle");
    assertFalse(steps.subList(produced + 1, retained).stream()
        .anyMatch(step -> step.path("run").asText().contains("mvn ")),
        "an intervening Maven lifecycle can clean the first run's reports");
    assertTrue(retention.path("uses").asText().startsWith("actions/upload-artifact@"));
    assertTrue(retention.path("if").asText().contains("always()"), "retain reports from failed runs as well");
    var paths = retention.required("with").required("path").asText().lines().map(String::strip).toList();
    assertTrue(paths.containsAll(List.of("**/target/surefire-reports/**", "**/target/failsafe-reports/**",
        "**/target/jacoco.exec", "**/target/site/jacoco/**")), "retain the original test and JaCoCo evidence");
  }

  @Test
  void gitFreeLifecycleStartsWithoutWaitingForTheCheckoutAndOwnsItsSource() throws IOException {
    var jobs = YAML.readTree(Files.readString(repositoryRoot().resolve(".github/workflows/gradle.yml"))).required("jobs");
    var archive = jobs.get(GIT_FREE_AUTHORITY);
    assertNotNull(archive, "the complete Git-free lifecycle must be an independent CI job");
    assertEquals("(github.event_name != 'create') && " + CONTROL, archive.required("if").asText());
    assertEquals("preflight-contracts", archive.path("needs").asText(), "archive and checkout verification share only the fast preflight");
    assertFalse(archive.has("continue-on-error"));
    assertEquals("${{ github.sha }}", archive.required("env").required("REGELSUCHE_AUTHORITY_GITHUB_SHA").asText());
    var steps = archive.required("steps").valueStream().toList();
    assertFalse(steps.stream().anyMatch(step -> step.path("uses").asText().startsWith("actions/download-artifact@")),
        "the archive must be prepared from its own checkout");
    assertFalse(steps.stream().anyMatch(step -> step.has("continue-on-error")));
    var checkout = steps.stream().filter(step -> step.path("uses").asText().startsWith("actions/checkout@"))
        .findFirst().orElseThrow();
    assertEquals("${{ github.sha }}", checkout.required("with").required("ref").asText());
    assertEquals("0", checkout.required("with").required("fetch-depth").asText());
    var registration = steps.stream().filter(step -> "source_archive".equals(step.path("id").asText()))
        .findFirst().orElseThrow();
    assertTrue(steps.indexOf(checkout) < steps.indexOf(registration));
    var registrationCommand = registration.required("run").asText();
    assertTrue(registrationCommand.contains("-DdisableXmlReport=true")
        && registrationCommand.contains("-Dsurefire.useFile=false")
        && registrationCommand.contains("-Djacoco.skip=true"),
        "registration-only output must not be retained as reactor evidence");
  }

  @Test
  void mavenPagesReplayTheFullReactorFilesInsteadOfLaterReports() throws IOException {
    var workflow = YAML.readTree(Files.readString(repositoryRoot().resolve(".github/workflows/gradle.yml")));
    var steps = workflow.required("jobs").required("maven-product-verification")
        .required("steps").valueStream().toList();
    var snapshot = steps.stream().filter(step -> "full_maven_reports".equals(step.path("id").asText()))
        .findFirst().orElseThrow(() -> new AssertionError("missing full-reactor report snapshot"));
    var product = steps.stream().filter(step -> FULL_MAVEN_COMMAND.equals(
        withoutResourceTelemetry(step.path("run").asText())))
        .findFirst().orElseThrow();
    int produced = steps.indexOf(product);
    int captured = steps.indexOf(snapshot);
    assertTrue(produced < captured, "capture the reports after the full product run");
    assertFalse(steps.subList(produced + 1, captured).stream()
        .anyMatch(step -> step.path("run").asText().contains("mvn ")),
        "capture the reports before any Maven reinitialization");
    assertTrue(snapshot.path("run").asText().contains("**/target/surefire-reports/TEST-*.xml"));
    assertTrue(snapshot.path("run").asText().contains("**/target/failsafe-reports/TEST-*.xml"));
    var replay = steps.stream()
        .filter(step -> step.path("run").asText().contains("-Dregelsuche.tests.mavenPages=true"))
        .findFirst().orElseThrow();
    assertEquals("${{ steps.full_maven_reports.outputs.root }}",
        replay.required("env").required("REGELSUCHE_MAVEN_REPORT_ROOT").asText());
    assertTrue(replay.path("run").asText().contains("-Dregelsuche.tests.mavenReportRoot=${REGELSUCHE_MAVEN_REPORT_ROOT:?}"));
  }

  @Test
  void resourceTelemetryPreservesTheSingleFullProductCommand() {
    String timed = MavenPomTestSupport.RESOURCE_TELEMETRY_PREAMBLE
        + MavenPomTestSupport.RESOURCE_TIMER_INVOCATION + FULL_MAVEN_COMMAND;
    for (String valid : List.of(FULL_MAVEN_COMMAND, timed)) {
      assertEquals(FULL_MAVEN_COMMAND, withoutResourceTelemetry(valid));
      assertFalse(FULL_MAVEN_COMMAND.equals(withoutResourceTelemetry(valid + "\nmvn test")),
          "a second Maven lifecycle in the same step must not replace the original reports");
      assertFalse(FULL_MAVEN_COMMAND.equals(withoutResourceTelemetry(
          valid.replace(" verify", " -DskipTests verify"))));
    }
    for (String invalid : List.of(
        timed.replace("verification_timer=(/usr/bin/time -v)", "verification_timer=(echo)"),
        timed.replace("exit \"$verification_status\"", "exit 0"),
        timed.replace(MavenPomTestSupport.RESOURCE_TIMER_INVOCATION,
            "verification_timer=(echo)\n" + MavenPomTestSupport.RESOURCE_TIMER_INVOCATION),
        timed.replace(MavenPomTestSupport.RESOURCE_TIMER_INVOCATION,
            MavenPomTestSupport.RESOURCE_TIMER_INVOCATION + "echo ignored\n"
                + MavenPomTestSupport.RESOURCE_TIMER_INVOCATION))) {
      assertThrows(AssertionError.class, () -> withoutResourceTelemetry(invalid));
    }
  }

  @Test
  void workbenchImageEvidenceMustComeFromTheUnmodifiedCheckoutSnapshot() throws Exception {
    var workflow = YAML.readTree(Files.readString(repositoryRoot().resolve(".github/workflows/gradle.yml")));
    var steps = workflow.required("jobs").required("maven-product-verification")
        .required("steps").valueStream().toList();
    var snapshot = steps.stream().filter(step -> "full_maven_reports".equals(step.path("id").asText()))
        .findFirst().orElseThrow();
    var proof = steps.stream().filter(step -> "verify_workbench_evidence".equals(step.path("id").asText()))
        .findFirst().orElseThrow(() -> new AssertionError("the checkout must verify the executed Workbench image suite"));
    assertTrue(steps.indexOf(snapshot) < steps.indexOf(proof));
    assertFalse(proof.has("if") || proof.has("continue-on-error"));
    assertEquals("${{ steps.full_maven_reports.outputs.root }}",
        proof.required("env").required("REGELSUCHE_MAVEN_REPORT_ROOT").asText());
    assertEquals("mvn --batch-mode --no-transfer-progress -pl maven-build-contract -Pverify-workbench-report "
        + "\"-Dregelsuche.tests.mavenReportRoot=${REGELSUCHE_MAVEN_REPORT_ROOT:?}\" "
        + "test", proof.required("run").asText().strip());

    var pom = parse(repositoryRoot().resolve("maven-build-contract/pom.xml")).getDocumentElement();
    var profile = requiredChild(directChild(pom, "profiles"), "profile", "id", "verify-workbench-report");
    var surefire = requiredChild(directChild(directChild(profile, "build"), "plugins"),
        "plugin", "artifactId", "maven-surefire-plugin");
    var selector = directChild(surefire, "configuration");
    assertStrictWorkbenchReportSelector(selector);
    for (String flag : List.of("failIfNoTests", "failIfNoSpecifiedTests")) {
      var permissive = (Element) selector.cloneNode(true);
      directChild(permissive, flag).setTextContent("false");
      assertThrows(AssertionError.class, () -> assertStrictWorkbenchReportSelector(permissive));
    }
    var missingTest = (Element) selector.cloneNode(true);
    missingTest.removeChild(directChild(missingTest, "test"));
    assertThrows(AssertionError.class, () -> assertStrictWorkbenchReportSelector(missingTest));
  }

  private static void assertStrictWorkbenchReportSelector(Element selector) {
    assertEquals("MavenBuildContractTest#checkoutReportRequiresExecutedWorkbenchImageTests",
        directChildText(selector, "test"));
    assertEquals("true", directChildText(selector, "failIfNoTests"));
    assertEquals("true", directChildText(selector, "failIfNoSpecifiedTests"));
    assertEquals("true", directChildText(directChild(selector, "systemPropertyVariables"),
        "regelsuche.tests.requireWorkbenchImageReport"));
  }

  @Test
  void optimizationSdkReproductionIsAnIndependentRequiredAuthority() throws IOException {
    var jobs = YAML.readTree(repositoryRoot().resolve(".github/workflows/gradle.yml").toFile())
        .required("jobs");
    var sdk = jobs.path(SDK_DISTRIBUTION_AUTHORITY);
    assertFalse(sdk.isMissingNode(), "SDK reproducibility must leave the serial product critical path");
    assertEquals("preflight-contracts", sdk.path("needs").asText());
    assertEquals("(" + sdk.required("if").asText() + ") && " + CONTROL,
        jobs.required("maven-product-verification").required("if").asText(),
        "the separate authority must preserve both routine and showcase coverage");
    assertFalse(sdk.has("continue-on-error"));
    var steps = sdk.required("steps");
    var checkout = steps.valueStream().filter(step -> step.path("uses").asText().startsWith("actions/checkout@"))
        .findFirst().orElseThrow();
    assertFalse(checkout.path("with").has("ref"),
        "qualification must use the same event/test-merge revision as the product authority");
    var commands = steps.valueStream().filter(step -> step.has("run")).toList();
    assertEquals(1, commands.size(), "one Maven invocation must retain all three bound qualification phases");
    assertEquals(SDK_DISTRIBUTION_COMMAND, commands.getFirst().required("run").asText().strip());
    assertFalse(commands.getFirst().has("if"));
    assertFalse(commands.getFirst().has("continue-on-error"));
    var upload = steps.valueStream()
        .filter(step -> step.path("uses").asText().startsWith("actions/upload-artifact@"))
        .findFirst().orElseThrow();
    assertEquals("${{ always() && !cancelled() }}", upload.required("if").asText());
    assertEquals(SDK_DISTRIBUTION_AUTHORITY, upload.required("with").required("name").asText());
    assertEquals("maven-build-contract/target/surefire-reports/**", upload.required("with").required("path").asText());
    assertEquals("error", upload.required("with").required("if-no-files-found").asText());
    assertRequiredAuthorities(jobs);

    var removed = (ObjectNode) jobs.deepCopy();
    removed.remove(SDK_DISTRIBUTION_AUTHORITY);
    assertThrows(AssertionError.class, () -> assertRequiredAuthorities(removed));
    var weakened = (ObjectNode) jobs.deepCopy();
    var rejection = (ObjectNode) rejectionStep(weakened.required("verification"));
    rejection.put("if", rejection.required("if").asText().replace(
        " || needs.optimization-sdk-distribution.result != 'success'", ""));
    assertThrows(AssertionError.class, () -> assertRequiredAuthorities(weakened));
  }

  @Test
  void additionalAuthoritiesMustBeBothDependenciesAndFailClosed() throws IOException {
    var jobs = (ObjectNode) YAML.readTree(Files.readString(repositoryRoot().resolve(
        ".github/workflows/gradle.yml"))).required("jobs");
    var convergence = jobs.required("verification");
    var needs = (ArrayNode) convergence.required("needs");
    var rejection = (ObjectNode) rejectionStep(convergence);
    String original = compact(rejection.required("if").asText());
    String expanded = original.replace(")) }}", " || needs.extra-authority.result != 'success')) }}");
    jobs.putObject("extra-authority");
    needs.add("extra-authority");
    assertThrows(AssertionError.class, () -> assertRequiredAuthorities(jobs));
    rejection.put("if", expanded);
    assertRequiredAuthorities(jobs);
    rejection.put("if", expanded.replace(" || needs.extra-authority", " && needs.extra-authority"));
    assertThrows(AssertionError.class, () -> assertRequiredAuthorities(jobs));

    rejection.put("if", expanded.replace(" || needs.checked-proofs.result != 'success'", ""));
    int proofIndex = 0;
    while (!"checked-proofs".equals(needs.get(proofIndex).asText())) proofIndex++;
    needs.remove(proofIndex);
    assertThrows(AssertionError.class, () -> assertRequiredAuthorities(jobs));
  }

  private static void assertExternalPolynomialCache(JsonNode job) {
    assertScopedExternalMavenCache(job, "polynomial", ".mvn/polynomial-study-cache-scope.txt", 1);
  }

  private static void assertScopedExternalMavenCache(JsonNode job, String cacheName, String scopeFile,
      int firstCacheStep) {
    var steps = job.required("steps");
    var restore = steps.required(firstCacheStep);
    var setup = steps.required(firstCacheStep + 1).required("with");
    var seed = steps.required(firstCacheStep + 2);
    var producer = steps.required(firstCacheStep + 3);
    var snapshot = steps.required(firstCacheStep + 4);
    var save = steps.required(firstCacheStep + 5);
    String scope = cacheName + "-external-v1-${{ runner.os }}-${{ runner.arch }}-jdk25-${{ "
        + "hashFiles('.mvn/maven.config', '" + scopeFile + "', "
        + "'maven-build-contract/src/test/java/de/regelsuche/build/StudentSdkStageCache.java') }}-";
    String path = "${{ runner.temp }}/" + cacheName + "-external-dependencies";
    assertEquals("actions/cache/restore@55cc8345863c7cc4c66a329aec7e433d2d1c52a9",
        restore.required("uses").asText());
    assertEquals(cacheName + "-cache", restore.required("id").asText());
    assertEquals(path, restore.required("with").required("path").asText());
    assertEquals(scope + "${{ hashFiles('**/pom.xml') }}", restore.required("with").required("key").asText());
    assertEquals(scope, restore.required("with").required("restore-keys").asText(),
        "only the same external-only scope may seed a changed POM key, including a reactor version change");
    assertEquals("${{ steps." + cacheName + "-cache.outputs.cache-matched-key == '' && 'maven' || '' }}",
        setup.required("cache").asText());
    assertEquals("**/pom.xml\n.mvn/maven.config\n" + scopeFile,
        setup.required("cache-dependency-path").asText().strip());
    assertTrue(seed.required("run").asText().contains(
        "java maven-build-contract/src/test/java/de/regelsuche/build/StudentSdkStageCache.java \"$cache_source\" \"$work/repository\""));
    assertTrue(seed.required("run").asText().contains(
        "mv \"$work/repository\" \"$HOME/.m2/repository\""));
    assertFalse(seed.has("if") || seed.has("continue-on-error"));
    assertTrue(producer.required("run").asText().startsWith("mvn --batch-mode --no-transfer-progress"));
    assertTrue(producer.required("run").asText().strip().endsWith("verify"));
    assertFalse(producer.has("if") || producer.has("continue-on-error"));
    assertTrue(snapshot.required("run").asText().contains(
        "java maven-build-contract/src/test/java/de/regelsuche/build/StudentSdkStageCache.java \"$HOME/.m2/repository\" \"$work/repository\""));
    assertTrue(snapshot.required("run").asText().contains(
        "mv \"$work/repository\" \"$dependency_cache\""));
    String onMiss = "steps." + cacheName + "-cache.outputs.cache-hit != 'true'";
    assertEquals(onMiss, snapshot.required("if").asText());
    assertEquals(onMiss, save.required("if").asText());
    assertFalse(snapshot.has("continue-on-error") || save.has("continue-on-error"));
    assertEquals("actions/cache/save@55cc8345863c7cc4c66a329aec7e433d2d1c52a9",
        save.required("uses").asText());
    assertEquals(path, save.required("with").required("path").asText());
    assertEquals("${{ steps." + cacheName + "-cache.outputs.cache-primary-key }}",
        save.required("with").required("key").asText());
  }

  private static void assertFullReactorCache(JsonNode job) {
    var steps = job.required("steps").valueStream().toList();
    var restore = fullCacheStep(job, "full-reactor-cache");
    var setup = fullCacheStep(job, "full-reactor-java");
    var path = fullCacheStep(job, "full-reactor-legacy-path");
    var legacy = fullCacheStep(job, "Bootstrap external dependencies from an accessible prior Maven cache");
    var seed = fullCacheStep(job, "Seed a fresh Maven repository with external dependencies only");
    var snapshot = fullCacheStep(job, "Snapshot external dependencies after successful verification");
    var save = fullCacheStep(job, "Save qualified external full-reactor dependencies");
    String scope = "full-reactor-external-v1-${{ runner.os }}-${{ runner.arch }}-jdk25-${{ "
        + "hashFiles('.mvn/maven.config', '.mvn/full-reactor-cache-scope.txt', "
        + "'maven-build-contract/src/test/java/de/regelsuche/build/StudentSdkStageCache.java') }}-";
    String scopedPath = "${{ runner.temp }}/full-reactor-external-dependencies";
    String restoreAction = "actions/cache/restore@55cc8345863c7cc4c66a329aec7e433d2d1c52a9";
    assertEquals(restoreAction, restore.required("uses").asText());
    assertEquals(scopedPath, restore.required("with").required("path").asText());
    assertEquals(scope + "${{ hashFiles('**/pom.xml') }}", restore.required("with").required("key").asText());
    assertEquals(scope, restore.required("with").required("restore-keys").asText());
    assertEquals(FULL_CACHE_SETUP, setup.required("with").required("cache").asText());
    assertEquals("steps.full-reactor-cache.outputs.cache-matched-key == '' && "
        + "steps.full-reactor-java.outputs.cache-hit != 'true' && "
        + "steps.full-reactor-java.outputs.cache-primary-key != ''", path.required("if").asText());
    assertEquals("${{ steps.full-reactor-java.outputs.cache-primary-key }}",
        path.required("env").required("MAVEN_PRIMARY_CACHE_KEY").asText());
    assertTrue(path.required("run").asText().contains("\"$HOME/.m2/repository\" \"${MAVEN_PRIMARY_CACHE_KEY%-*}\""));
    assertEquals("steps.full-reactor-legacy-path.outputs.path != ''", legacy.required("if").asText());
    assertEquals(restoreAction, legacy.required("uses").asText());
    assertEquals("${{ steps.full-reactor-legacy-path.outputs.path }}", legacy.required("with").required("path").asText());
    assertEquals("${{ steps.full-reactor-java.outputs.cache-primary-key }}", legacy.required("with").required("key").asText());
    assertEquals("${{ steps.full-reactor-legacy-path.outputs.prefix }}", legacy.required("with").required("restore-keys").asText());
    String filter = "java maven-build-contract/src/test/java/de/regelsuche/build/StudentSdkStageCache.java ";
    assertTrue(seed.required("run").asText().contains(filter + "\"$cache_source\" \"$work/repository\""));
    assertTrue(seed.required("run").asText().contains("mv \"$work/repository\" \"$HOME/.m2/repository\""));
    assertFalse(seed.has("if") || seed.has("continue-on-error"));
    assertTrue(snapshot.required("run").asText().contains(filter + "\"$HOME/.m2/repository\" \"$work/repository\""));
    assertTrue(snapshot.required("run").asText().contains("mv \"$work/repository\" \"$dependency_cache\""));
    assertEquals("steps.full-reactor-cache.outputs.cache-hit != 'true'", snapshot.required("if").asText());
    assertEquals(snapshot.required("if").asText(), save.required("if").asText());
    assertFalse(snapshot.has("continue-on-error") || save.has("continue-on-error"));
    assertEquals("actions/cache/save@55cc8345863c7cc4c66a329aec7e433d2d1c52a9", save.required("uses").asText());
    assertEquals(scopedPath, save.required("with").required("path").asText());
    assertEquals("${{ steps.full-reactor-cache.outputs.cache-primary-key }}", save.required("with").required("key").asText());
    int prerequisites = steps.indexOf(fullCacheStep(job, "Install independent Maven checkout prerequisites"));
    int lastVerification = steps.indexOf(steps.stream().filter(step ->
        step.path("name").asText().equals("Replay retained Maven Surefire and Failsafe pages without Gradle inputs")
            || step.path("name").asText().equals("Reproduce full Maven lifecycle from a Git-free source archive"))
        .findFirst().orElseThrow());
    assertTrue(steps.indexOf(restore) < steps.indexOf(setup) && steps.indexOf(setup) < steps.indexOf(path)
        && steps.indexOf(path) < steps.indexOf(legacy) && steps.indexOf(legacy) < steps.indexOf(seed)
        && steps.indexOf(seed) < prerequisites && prerequisites < lastVerification
        && lastVerification < steps.indexOf(snapshot) && steps.indexOf(snapshot) < steps.indexOf(save));
  }

  private static JsonNode fullCacheStep(JsonNode job, String idOrName) {
    return job.required("steps").valueStream().filter(step -> idOrName.equals(step.path("id").asText())
        || idOrName.equals(step.path("name").asText())).findFirst().orElseThrow();
  }

  @Test
  void failedBrowserReportsRemainSeparateFromSuccessfulWorkerEvidence() throws IOException {
    var jobs = YAML.readTree(repositoryRoot().resolve(".github/workflows/gradle.yml").toFile()).required("jobs");
    var workers = jobs.required("pr-workers");
    var upload = fullCacheStep(workers, "Retain failed browser diagnostics");
    assertEquals("failure() && matrix.lane == 'browser'", upload.required("if").asText());
    assertTrue(upload.required("uses").asText().startsWith("actions/upload-artifact@"));
    assertEquals("browser-diagnostics-${{ github.run_attempt }}", upload.at("/with/name").asText());
    String files = upload.at("/with/path").asText();
    assertTrue(files.contains("regelsuche-browser-tests/target/reports/browser/**"));
    assertTrue(files.contains("regelsuche-browser-tests/target/failsafe-reports/**"));
    assertFalse(files.contains(".binding"));
    var bind = fullCacheStep(workers, "Bind worker to this attempt");
    assertFalse(bind.has("if"));
    assertFalse(jobs.required("pr-reactors").toString().contains("browser-diagnostics-"));
  }

  @Test
  void regularPullRequestsRequireBothReactorsAndTheOriginalEvidence() throws IOException {
    var jobs = YAML.readTree(repositoryRoot().resolve(".github/workflows/gradle.yml").toFile()).required("jobs");
    var matrix = jobs.required("pr-reactors");
    var workers = jobs.required("pr-workers");
    assertEquals(PR_WORK, matrix.required("if").asText());
    assertEquals(PR_WORK, workers.required("if").asText());
    assertEquals("preflight-contracts", workers.required("needs").asText());
    assertEquals(List.of("browser", "reproduction"), workers.at("/strategy/matrix/lane")
        .valueStream().map(n -> n.asText()).toList());
    assertEquals(List.of("product", "archive"), matrix.at("/strategy/matrix/source")
        .valueStream().map(n -> n.asText()).toList());
    assertEquals(List.of("preflight-contracts", "pr-workers", "jmh-verification", "checked-proofs"),
        matrix.required("needs").valueStream().map(n -> n.asText()).toList());
    for (var job : List.of(workers, matrix)) {
      assertFalse(job.has("continue-on-error"));
      for (var step : job.required("steps")) assertFalse(step.has("continue-on-error"));
    }
    for (String id : List.of("maven-product-verification", GIT_FREE_AUTHORITY)) {
      String source = id.equals(GIT_FREE_AUTHORITY) ? "archive" : "product";
      for (var original : jobs.required(id).required("steps")) {
        if (!original.path("uses").asText().startsWith("actions/upload-artifact@")) continue;
        var settings = original.required("with");
        var matches = matrix.required("steps").valueStream()
            .filter(s -> settings.required("name").equals(s.at("/with/name"))).toList();
        assertEquals(1, matches.size(), settings.required("name").asText());
        var upload = matches.getFirst();
        assertEquals(original.required("uses"), upload.required("uses"));
        assertTrue(upload.required("if").asText().contains("matrix.source == '" + source + "'"));
        assertEquals(settings.required("path"), upload.at("/with/path"));
        assertEquals(settings.path("include-hidden-files"), upload.at("/with/include-hidden-files"));
        assertEquals("error", upload.at("/with/if-no-files-found").asText());
      }
    }
    var changed = (ObjectNode) jobs.deepCopy();
    var rejection = (ObjectNode) rejectionStep(changed.required("verification"));
    rejection.put("if", rejection.required("if").asText().replace("needs.pr-reactors.result != 'success'",
        "needs.pr-reactors.result == 'failure'"));
    assertThrows(AssertionError.class, () -> assertRequiredAuthorities(changed));
  }

  private static String mavenCacheInputs(JsonNode job, String cacheMode) {
    var setup = job.required("steps").valueStream()
        .filter(step -> step.path("uses").asText().startsWith("actions/setup-java@"))
        .findFirst().orElseThrow().required("with");
    assertEquals(cacheMode, setup.required("cache").asText());
    return setup.required("cache-dependency-path").asText().strip();
  }

  private static void assertRequiredAuthorities(JsonNode jobs) {
    var convergence = jobs.required("verification");
    assertEquals("${{ always() && needs.preflight-contracts.result != 'skipped' && (github.event_name != 'create' || "
        + "(github.event.ref_type == 'branch' && github.event.ref == 'showcase/train-freeze-authority-v1')) }}",
        compact(convergence.required("if").asText()));
    var dependencies = convergence.required("needs");
    assertTrue(dependencies.isArray());
    var needed = new HashSet<String>();
    for (var dependency : dependencies) {
      String name = dependency.textValue();
      assertNotNull(name, "authority dependency must name a job");
      assertTrue(jobs.has(name) && needed.add(name), "undefined or duplicate authority " + name);
    }
    assertTrue(needed.containsAll(SHOWCASE_AUTHORITIES));
    assertTrue(needed.containsAll(REQUIRED_ROUTINE_AUTHORITIES));

    var rejection = rejectionStep(convergence);
    assertEquals("exit 1", rejection.required("run").asText().strip());
    assertFalse(rejection.has("continue-on-error"), "a failed rejection must fail convergence");
    String guard = compact(rejection.required("if").asText());
    assertTrue(guard.startsWith("${{ ") && guard.endsWith(")) }}"), "unexpected convergence guard");
    assertTrue(needed.remove("pr-reactors"), "require both matrix entries at convergence");
    assertTrue(guard.contains(PRODUCT_ROUTE) && guard.contains(ARCHIVE_ROUTE));
    // Check the remaining authority list independently of the two exact routing expressions.
    guard = guard.replace(PRODUCT_ROUTE, "needs.maven-product-verification.result != 'success'")
        .replace(ARCHIVE_ROUTE, "needs.maven-git-free-verification.result != 'success'");
    String[] groups = guard.substring(4, guard.length() - 5).split(Pattern.quote(ROUTINE_FAILURE_GROUP), -1);
    assertEquals(2, groups.length, "routine authorities must remain conditional on the non-showcase event");
    assertEquals(SHOWCASE_AUTHORITIES, failureTerms(groups[0]));
    needed.removeAll(SHOWCASE_AUTHORITIES);
    assertEquals(needed, failureTerms(groups[1]), "every routine dependency must fail convergence when incomplete");
  }

  private static JsonNode rejectionStep(JsonNode convergence) {
    return convergence.required("steps").valueStream()
        .filter(step -> REJECTION_STEP.equals(step.path("name").asText())).findFirst().orElseThrow();
  }

  private static Set<String> failureTerms(String group) {
    var names = new HashSet<String>();
    for (String term : group.split(Pattern.quote(" || "), -1)) {
      var failure = FAILURE_TERM.matcher(term);
      assertTrue(failure.matches(), "authority must be an independent non-success rejection: " + term);
      assertTrue(names.add(failure.group(1)), "duplicate authority " + term);
    }
    return names;
  }

  @Test
  void studentArchiveUsesCleanMavenStagingAndRetainsOnlyQualificationEvidence() throws IOException {
    var jobs = YAML.readTree(repositoryRoot().resolve(".github/workflows/gradle.yml").toFile()).required("jobs");
    var job = jobs.required("maven-student-sdk-archive-qualification");
    assertEquals("github.event_name != 'create'", job.required("if").asText());
    var steps = job.required("steps");
    assertEquals("${{ github.event.pull_request.head.sha || github.sha }}", steps.get(0).required("with").required("ref").asText());
    assertEquals("false", steps.get(0).required("with").required("persist-credentials").asText());
    String commands = steps.get(3).required("run").asText();
    int stage = commands.indexOf("-Psdk-release");
    int packageArchive = commands.indexOf("#packageConfiguredRepository");
    int qualify = commands.indexOf("#qualifyConfiguredArchive");
    assertTrue(stage >= 0 && packageArchive > stage && qualify > packageArchive);
    assertTrue(commands.substring(stage, packageArchive).contains("-DskipTests clean install"));
    int seed = commands.indexOf("java \"$source_path/StudentSdkStageCache.java\" \"$cache_source\" \"$repository\"");
    assertTrue(seed >= 0 && seed < stage, "only external cached dependencies may seed the fresh stage before install");
    assertTrue(commands.substring(stage, packageArchive).contains("\"-Dmaven.repo.local=$repository\""));
    assertTrue(commands.contains("tee \"$evidence/stage-cache.log\""));
    assertTrue(commands.contains("work=$(mktemp -d \"$RUNNER_TEMP/student-sdk-archive/work.XXXXXXXX\")"));
    assertTrue(commands.contains("-Dregelsuche.studentSdk.qualify=true"));
    assertTrue(commands.contains("-Dregelsuche.studentSdk.externalDependencySource=FILTERED_MAVEN_STAGE"));
    assertTrue(commands.contains("StudentSdkExternalMavenRepository.java"));
    assertFalse(commands.contains("git tag") || commands.contains("gh release") || commands.contains("git push"));
    var artifact = steps.get(4).required("with");
    assertEquals("${{ runner.temp }}/student-sdk-archive/evidence", artifact.required("path").asText());
    assertEquals("error", artifact.required("if-no-files-found").asText());
  }

  @Test
  void studentArchiveRetainsOnlyQualifiedExternalStageDependencies() throws IOException {
    var jobs = YAML.readTree(repositoryRoot().resolve(".github/workflows/gradle.yml").toFile()).required("jobs");
    var steps = jobs.required("maven-student-sdk-archive-qualification").required("steps");
    var cache = steps.get(2);
    assertEquals("actions/cache@55cc8345863c7cc4c66a329aec7e433d2d1c52a9", cache.required("uses").asText());
    var inputs = cache.required("with");
    assertEquals("${{ runner.temp }}/student-sdk-dependencies", inputs.required("path").asText());
    assertEquals("student-sdk-cache", cache.required("id").asText());
    String scope = "student-sdk-external-v4-${{ runner.os }}-${{ runner.arch }}-jdk25-${{ "
        + "hashFiles('.mvn/maven.config', "
        + "'maven-build-contract/src/test/java/de/regelsuche/build/StudentSdkStageCache.java') }}-";
    assertEquals(scope + "${{ hashFiles('**/pom.xml') }}", inputs.required("key").asText());
    String priorScope = scope.replace("external-v4", "external-v3");
    String olderScope = scope.replace("external-v4", "external-v2");
    String pomHash = "${{ hashFiles('**/pom.xml') }}";
    assertEquals(scope + "\n" + priorScope + pomHash + "\n" + priorScope
        + "\n" + olderScope + pomHash + "\n" + olderScope,
        inputs.required("restore-keys").asText().strip(),
        "only the qualified external SDK scopes may seed a changed POM key");
    assertFalse(inputs.has("save-always"));
    var producer = steps.get(3);
    assertEquals("${{ steps.student-sdk-cache.outputs.cache-hit }}",
        producer.required("env").required("SDK_DEPENDENCY_CACHE_HIT").asText());
    assertEquals("student-sdk-java", steps.get(1).required("id").asText());
    assertEquals("${{ steps.student-sdk-java.outputs.cache-hit }}",
        producer.required("env").required("SDK_MAVEN_CACHE_HIT").asText());
    String commands = producer.required("run").asText();
    assertTrue(commands.contains("dependency_cache=\"$RUNNER_TEMP/student-sdk-dependencies\""));
    assertTrue(commands.contains("cache_source=\"$HOME/.m2/repository\"\n"
        + "if [[ -d \"$dependency_cache\" ]]; then\n"
        + "  cache_source=\"$dependency_cache\"\nfi"));
    int supplement = commands.indexOf("if [[ \"$SDK_DEPENDENCY_CACHE_HIT\" != true && "
        + "\"$SDK_MAVEN_CACHE_HIT\" == true && \"$cache_source\" == \"$dependency_cache\" ]]; then");
    int filter = commands.indexOf("java \"$source_path/StudentSdkStageCache.java\" "
        + "\"$HOME/.m2/repository\" \"$work/current-maven\"");
    int absent = commands.indexOf("if [[ ! -e \"$destination\" ]]; then");
    int copy = commands.indexOf("cp -a -- \"$directory\" \"$destination\"");
    int build = commands.indexOf("-Psdk-release");
    assertTrue(supplement >= 0 && filter > supplement && absent > filter && copy > absent && build > copy,
        "an exact Maven cache may fill missing directories in a prefix-restored SDK cache before install");
    assertTrue(commands.contains("destination=\"$repository/$relative\"\n"
        + "    if [[ ! -e \"$destination\" ]]; then\n"
        + "      cp -a -- \"$directory\" \"$destination\""),
        "copy only whole absent directories, without overwriting existing origin metadata");
    assertTrue(commands.contains("tee \"$evidence/stage-cache-supplement.log\""));
    int qualify = commands.indexOf("#qualifyConfiguredArchive");
    int miss = commands.indexOf("if [[ \"$SDK_DEPENDENCY_CACHE_HIT\" != true ]]; then");
    int snapshot = commands.indexOf("java \"$source_path/StudentSdkStageCache.java\" \"$repository\" \"$work/dependency-snapshot\"");
    int replace = commands.indexOf("mv \"$work/dependency-snapshot\" \"$dependency_cache\"");
    assertTrue(qualify >= 0 && miss > qualify && snapshot > miss && replace > snapshot,
        "cache only a successfully qualified fresh stage on a miss or fallback");
    assertTrue(commands.contains("tee \"$evidence/dependency-cache-save.log\""));
    assertFalse(steps.get(3).has("continue-on-error") || steps.get(3).has("if"));
  }

  @Test
  void studentArchiveStagesThePinnedConsumerOnlyPluginRealmsBeforeQualification() throws Exception {
    var job = YAML.readTree(repositoryRoot().resolve(".github/workflows/gradle.yml").toFile())
        .required("jobs").required("maven-student-sdk-archive-qualification");
    String commands = job.required("steps").get(3).required("run").asText();
    int stage = commands.indexOf("tee \"$evidence/stage.log\"");
    int prime = commands.indexOf("mvn --batch-mode --no-transfer-progress -N \"-Dmaven.repo.local=$repository\"");
    int evidence = commands.indexOf("tee \"$evidence/consumer-plugin-stage.log\"");
    int qualify = commands.indexOf("#qualifyConfiguredArchive");
    assertTrue(stage >= 0 && prime > stage && evidence > prime && qualify > evidence);
    int provider = commands.indexOf("org.apache.maven.surefire:surefire-junit-platform:3.5.4");
    int launcher = commands.indexOf("org.junit.platform:junit-platform-launcher:6.1.3");
    int fetch = commands.indexOf("org.apache.maven.plugins:maven-dependency-plugin:3.8.1:get", provider);
    assertTrue(provider > evidence && launcher > provider && fetch > launcher && fetch < qualify);
    assertTrue(commands.substring(launcher, fetch).contains("\"-Dmaven.repo.local=$repository\""));
    assertTrue(commands.substring(fetch, qualify).contains("\"-Dartifact=$coordinate\""));
    String goals = commands.substring(prime, evidence);
    for (String consumer : List.of("hello-rule-java25", "checked-math-java25")) {
      var project = parse(repositoryRoot().resolve("examples/external-consumers/" + consumer + "/pom.xml"))
          .getDocumentElement();
      var plugins = directChild(directChild(project, "build"), "plugins");
      var observed = new HashSet<String>();
      for (Node node = plugins.getFirstChild(); node != null; node = node.getNextSibling()) {
        if (node instanceof Element plugin && "plugin".equals(plugin.getLocalName())) {
          String artifact = directChildText(plugin, "artifactId");
          String goal = directChildText(plugin, "groupId") + ":" + artifact + ":"
              + directChildText(plugin, "version") + ":help";
          assertTrue(goals.contains(goal), "missing pinned consumer plugin realm: " + goal);
          assertTrue(observed.add(artifact), "duplicate consumer plugin: " + artifact);
        }
      }
      var expected = new HashSet<>(Set.of("maven-clean-plugin", "maven-resources-plugin",
          "maven-compiler-plugin", "maven-surefire-plugin", "maven-jar-plugin", "maven-dependency-plugin"));
      if ("checked-math-java25".equals(consumer)) {
        expected.add("maven-enforcer-plugin");
        expected.add("exec-maven-plugin");
      }
      assertEquals(expected, observed);
    }
  }

  @Test
  void nativePolynomialPilotUsesTheSameSourceAndRetainsIndependentReplay() throws IOException {
    var jobs = YAML.readTree(Files.readString(repositoryRoot().resolve(".github/workflows/gradle.yml"))).required("jobs");
    var pilot = jobs.required("maven-polynomial-qualification");
    var steps = pilot.required("steps");
    var checkout = steps.required(0).required("with");
    assertFalse(jobs.has("external-polynomial-comparison"),
        "the retired duplicate host pilot must not become a required job again");
    assertTrue(Files.notExists(repositoryRoot().resolve("gradle/run-external-polynomial-comparison.sh")),
        "the frozen pilot is now executed only by Maven/Testcontainers");
    assertEquals("${{ github.event.pull_request.head.sha || github.sha }}", checkout.required("ref").asText());
    assertEquals(0, checkout.required("fetch-depth").intValue(), "proof of freeze ancestry needs the actual Git history");
    var producers = steps.valueStream().filter(step -> step.path("run").asText().startsWith("mvn ")).toList();
    assertEquals(1, producers.size());
    var producer = producers.getFirst();
    assertEquals("mvn --batch-mode --no-transfer-progress -Ppolynomial-comparison -pl regelsuche-release -am "
        + "-Dtest=ExternalPolynomialComparisonWorkerTest,PolynomialSourceProofTest,PolynomialRuntimeClasspathTest,PolynomialComparisonArchiveTest "
        + "-Dsurefire.failIfNoSpecifiedTests=false verify", producer.required("run").asText().strip());
    assertFalse(producer.has("if"));
    assertFalse(producer.has("continue-on-error"));
    var retention = steps.required(steps.size() - 1);
    assertTrue(retention.required("if").asText().contains("always()"));
    assertEquals("error", retention.required("with").required("if-no-files-found").asText());
    assertTrue(retention.required("with").required("path").asText().contains("target/reports/polynomial-comparison/**"));
  }

  @Test
  void coverageReplayUsesOriginalMavenMeasurementsAndMandatoryFailsafe() throws Exception {
    Path root = repositoryRoot();
    Element pom = parse(root.resolve("regelsuche-quality/pom.xml")).getDocumentElement();
    Element profile = requiredChild(directChild(pom, "profiles"), "profile", "id", COVERAGE_PROFILE);
    assertEquals("build/authority-evidence/maven",
        directChildText(directChild(profile, "properties"), MAVEN_COVERAGE_ROOT));
    Element plugins = directChild(directChild(profile, "build"), "plugins");
    Element failsafe = requiredChild(plugins, "plugin", "artifactId", "maven-failsafe-plugin");
    Element execution = requiredChild(directChild(failsafe, "executions"),
        "execution", "id", "verify-retained-maven-coverage");
    assertEquals(List.of("integration-test", "verify"), directChildTexts(directChild(execution, "goals"), "goal"));

    Element configuration = directChild(execution, "configuration");
    assertEquals("de.regelsuche.quality.coverage.MavenCoverageEvidenceIT",
        directChildText(configuration, "test"));
    for (String skip : List.of("skip", "skipTests", "skipITs")) {
      assertEquals("false", directChildText(configuration, skip));
    }
    assertEquals("true", directChildText(configuration, "failIfNoTests"));
    assertEquals("true", directChildText(configuration, "failIfNoSpecifiedTests"));
    Element properties = directChild(configuration, "systemPropertyVariables");
    assertEquals("${maven.multiModuleProjectDirectory}", directChildText(properties, "regelsuche.repositoryRoot"));
    assertEquals("${" + MAVEN_COVERAGE_ROOT + "}", directChildText(properties, MAVEN_COVERAGE_ROOT));

    String replay = compact(Files.readString(root.resolve(
        "regelsuche-quality/src/test/java/de/regelsuche/quality/coverage/MavenCoverageEvidenceIT.java")));
    int decision = replay.indexOf("assertEquals(0, CoverageRegressionMain.run(new String[]{\"--layout\", \"maven\", \"--root\", evidence.toString()}");
    assertTrue(decision >= 0,
        "Maven must re-evaluate the measured complete reactor and reject a nonzero exit");
    assertTrue(replay.indexOf("CoveragePages.publishMaven(evidence, checkout.resolve(\"public/coverage\"))", decision) > decision);
    assertFalse(replay.contains("EnabledIfSystemProperty"), "missing input must fail rather than skip");
  }

  @Test
  void ciCoversStackedTypedAndLearnedPullRequests() throws IOException {
    JsonNode workflow = YAML.readTree(repositoryRoot().resolve(
        ".github/workflows/gradle.yml").toFile());
    List<String> branches = workflow.path("on").path("pull_request").path("branches")
        .valueStream().map(JsonNode::asText).toList();
    for (String base : List.of("main", "codex/learned-scheduling-v1",
        "codex/typed-external-source-only-comparison", "codex/typed-primitive-candidate-reuse",
        "codex/learned-schema-utility")) {
      assertTrue(branches.stream().anyMatch(pattern -> FileSystems.getDefault()
          .getPathMatcher("glob:" + pattern).matches(Path.of(base))),
          () -> "CI must run for pull requests into " + base);
    }
  }

  @Test
  void isolatedJmhAuthorityRunsTheCompleteNativeMavenMeasurements() throws Exception {
    Path root = repositoryRoot();
    JsonNode job = YAML.readTree(root.resolve(".github/workflows/gradle.yml").toFile())
        .required("jobs").required("jmh-verification");
    assertEquals("preflight-contracts", job.required("needs").asText());
    assertFalse(job.has("continue-on-error"));
    String commands = job.required("steps").valueStream().map(step -> step.path("run").asText())
        .collect(java.util.stream.Collectors.joining("\n"));
    assertTrue(commands.contains("--fail-at-end -Pjmh-qualification"));
    assertTrue(commands.contains("-pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify"));
    assertFalse(commands.contains("./gradlew"));
    assertFalse(commands.contains("--parallel"), "isolated measurements must retain their serial policy");
    for (var measurement : java.util.Map.of(
        "regelsuche-jmh", "de.regelsuche.benchmark.ApplicationBenchmarksIT",
        "regelsuche-sympy-jmh", "de.regelsuche.benchmark.SympyFactorizationContainerIT").entrySet()) {
      Element module = parse(root.resolve(measurement.getKey()).resolve("pom.xml")).getDocumentElement();
      Element failsafe = requiredChild(directChild(directChild(module, "build"), "plugins"),
          "plugin", "artifactId", "maven-failsafe-plugin");
      Element configuration = directChild(failsafe, "configuration");
      assertEquals(measurement.getValue(), directChildText(configuration, "test"));
      assertEquals("false", directChildText(configuration, "skipTests"));
      assertEquals("true", directChildText(configuration, "failIfNoTests"));
      assertEquals("true", directChildText(configuration, "failIfNoSpecifiedTests"));
      assertEquals(List.of("integration-test", "verify"), directChildTexts(
          directChild(directChild(directChild(failsafe, "executions"), "execution"), "goals"), "goal"));
    }
  }

  @Test
  void mavenBootstrapUsesTheSamePinnedPlaywrightCliAsTheProduct() throws Exception {
    Path root = repositoryRoot();
    Element parent = parse(root.resolve("pom.xml")).getDocumentElement();
    assertEquals(PLAYWRIGHT_VERSION, directChildText(directChild(parent, "properties"), "playwright.version"));
    Element managed = requiredChild(directChild(directChild(parent, "dependencyManagement"), "dependencies"),
        "dependency", "artifactId", "playwright");
    assertEquals("${playwright.version}", directChildText(managed, "version"));
    Element browser = parse(root.resolve("regelsuche-browser-tests/pom.xml")).getDocumentElement();
    assertNotNull(requiredChild(directChild(browser, "dependencies"), "dependency", "artifactId", "playwright"));
    String mavenBootstrap = Files.readString(root.resolve("playwright-bootstrap/pom.xml"));
    assertTrue(mavenBootstrap.contains("<playwright.version>" + PLAYWRIGHT_VERSION + "</playwright.version>"));
    assertTrue(mavenBootstrap.contains("<exec-maven-plugin.version>3.5.0</exec-maven-plugin.version>"));
    assertTrue(mavenBootstrap.contains("<mainClass>com.microsoft.playwright.CLI</mainClass>"));
    assertTrue(mavenBootstrap.contains("<argument>install-deps</argument>"));
    assertTrue(mavenBootstrap.contains("<argument>chromium</argument>"));
    assertFalse(mavenBootstrap.contains("<modules>"),
        "the host bootstrap must remain outside the production Maven reactor");
  }

  private static String section(String text, String start, String end) {
    int from = text.indexOf(start);
    assertTrue(from >= 0, () -> "missing workflow section " + start.strip());
    int to = text.indexOf(end, from + start.length());
    assertTrue(to > from, () -> "missing workflow section " + end.strip());
    return text.substring(from, to);
  }

  private static String compact(String text) {
    return text.replaceAll("\\s+", " ").trim();
  }

  private static Element requiredChild(Element parent, String tag, String key, String value) {
    assertNotNull(parent, "missing parent for " + tag + " " + value);
    for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
      if (child instanceof Element element && tag.equals(element.getLocalName())
          && value.equals(directChildText(element, key))) {
        return element;
      }
    }
    throw new AssertionError("missing " + tag + " " + value);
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
