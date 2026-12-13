package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MavenEmbeddedGraalPyMemoryContractTest {
  @Test
  void nativeRuntimeQualificationUsesBoundedHeapAndExplicitForkPolicies()
      throws IOException {
    Path root = repositoryRoot();
    String maven = Files.readString(
        root.resolve("regelsuche-math-sympy/pom.xml"));

    assertTrue(
        maven.contains(
            "<argLine>@{argLine} --enable-native-access=ALL-UNNAMED -Xms512m -Xmx2g</argLine>"),
        "Maven tests must preserve JaCoCo, native access and the same heap bound");
    assertTrue(
        maven.contains("<forkCount>1</forkCount>"),
        "Maven must use one bounded test fork at a time");
    assertTrue(
        maven.contains("<reuseForks>true</reuseForks>"),
        "Maven must preserve one JaCoCo-complete worker with the enlarged heap");
    String worker = runtimeWorker(root);
    assertTrue(worker.contains("for (String name : classes) {")
        && worker.contains("worker.execInContainer(\"java\", \"--enable-native-access=ALL-UNNAMED\", \"-Xms512m\", \"-Xmx2g\", JVM_AGENT,"),
        "every native runtime class must execute in a fresh bounded JVM with coverage");
    assertTrue(worker.contains("\"--select-class=\" + PACKAGE + \".\" + name"),
        "the isolated worker must retire native state between lifecycle test classes");
    assertTrue(benchmarkWorker(root).contains(
        "\"-jvmArgs\", \"--enable-native-access=ALL-UNNAMED -Xms512m -Xmx2g -Dregelsuche.sympy.python=/usr/local/bin/python\""),
        "actual JMH forks must preserve the same bounded heap and native-access authority");
  }

  @Test
  void jmhReceivesThePinnedContainerInterpreter()
      throws IOException {
    Path root = repositoryRoot();
    String worker = benchmarkWorker(root);
    String processEngine = Files.readString(root.resolve(
        "regelsuche-math-sympy/src/main/java/de/regelsuche/math/sympy/"
            + "ProcessSymPyFactorizationEngine.java"));

    assertTrue(worker.contains("-Dregelsuche.sympy.python=/usr/local/bin/python"),
        "the JMH fork must receive the pinned worker interpreter as a JVM property");
    assertTrue(worker.contains("root.resolve(\"Dockerfile.external-python\")")
        && worker.contains("root.resolve(\"regelsuche-sympy-jmh/requirements.txt\")")
        && worker.indexOf("worker.start();") < worker.indexOf("worker.execInContainer(\"java\""),
        "the pinned interpreter and locked packages must be provisioned before measurement");
    String image = Files.readString(root.resolve("Dockerfile.external-python"));
    assertTrue(image.contains("--no-deps --require-hashes -r /tmp/requirements.txt"),
        "the control interpreter must use the hash-bound package closure");
    assertTrue(
        processEngine.contains(
            "public static final String PYTHON_EXECUTABLE_PROPERTY ="),
        "the process control backend must expose the shared property contract");
    assertTrue(
        processEngine.contains(
            "System.getProperty(PYTHON_EXECUTABLE_PROPERTY)"),
        "the benchmark fork property must take part in executable resolution");
  }

  @Test
  void jmhRetainsOriginalDependencyJarsAndTheirMultiReleaseSemantics()
      throws Exception {
    Path root = repositoryRoot();
    var model = MavenVersionTestSupport.model(root.resolve("regelsuche-sympy-jmh/pom.xml"));
    var staging = MavenVersionTestSupport.plugin(model, "org.apache.maven.plugins:maven-dependency-plugin");
    assertTrue(MavenVersionTestSupport.elements(staging, "goal").stream()
        .anyMatch(goal -> "copy-dependencies".equals(goal.getTextContent().trim())));
    String pom = Files.readString(root.resolve("regelsuche-sympy-jmh/pom.xml"));
    assertTrue(pom.contains("<includeScope>runtime</includeScope><includeTypes>jar</includeTypes>"));
    assertFalse(pom.contains("maven-shade-plugin") || pom.contains("maven-assembly-plugin"),
        "the worker must keep original Truffle manifests and META-INF/versions entries");
    String worker = benchmarkWorker(root);
    assertTrue(worker.contains("target.resolve(\"benchmark-lib\")), \"/benchmark/lib\"")
        && worker.contains("\"/benchmark/benchmarks.jar:/benchmark/lib/*\""),
        "measurement must use the copied original runtime JARs rather than a flattened archive");
  }

  @Test
  void benchmarkTracksOwnOnlyTheirDeclaredRuntimeState()
      throws IOException {
    Path root = repositoryRoot();
    String benchmark = Files.readString(root.resolve(
        "regelsuche-math-sympy/src/jmh/java/de/regelsuche/math/sympy/"
            + "SymPyFactorizationBenchmarks.java"));

    for (String state : new String[] {
        "public static class NativeState",
        "public static class EmbeddedWarmState",
        "public static class EmbeddedColdState",
        "public static class ProcessState"
    }) {
      assertTrue(
          benchmark.contains(state),
          () -> "the benchmark must retain independent runtime state: " + state);
    }
    assertTrue(
        benchmark.contains("nativeBackendWarm(NativeState state)"),
        "native backend timing must not initialize GraalPy or CPython");
    assertTrue(
        benchmark.contains("graalPyBackendWarm(EmbeddedWarmState state)"),
        "warm GraalPy timing must reuse only its embedded runtime");
    assertTrue(
        benchmark.contains("graalPyEndToEndCold(EmbeddedColdState state)"),
        "cold GraalPy timing must start without a retained warm context");
    assertTrue(
        benchmark.contains("cpythonOneShotEndToEnd(ProcessState state)"),
        "the process timing must not initialize GraalPy");
    assertFalse(
        benchmark.contains("@State(Scope.Benchmark)\npublic class"),
        "one outer state must not couple unrelated benchmark transports");
  }

  private static Path repositoryRoot() {
    String configured = System.getProperty("regelsuche.repositoryRoot");
    assertNotNull(
        configured,
        "Maven must expose maven.multiModuleProjectDirectory to tests");
    return Path.of(configured).toAbsolutePath().normalize();
  }

  private static String runtimeWorker(Path root) throws IOException {
    return Files.readString(root.resolve(
        "regelsuche-math-sympy/src/maven-test/java/de/regelsuche/math/sympy/SympyRuntimeContainerIT.java"));
  }

  private static String benchmarkWorker(Path root) throws IOException {
    return Files.readString(root.resolve(
        "regelsuche-sympy-jmh/src/test/java/de/regelsuche/benchmark/SympyFactorizationContainerIT.java"));
  }
}
