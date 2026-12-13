package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/** Retained test identity; all current dependency authority belongs to Maven. */
class MavenGradleDependencyParityContractTest {
  private static final List<String> JACKSON_DATABIND_MODULES = List.of(
      "regelsuche-core", "regelsuche-experiments", "regelsuche-discovery",
      "regelsuche-learning", "regelsuche-math-sympy",
      "regelsuche-quality", "regelsuche-release", "regelsuche-solver-ir");

  @Test
  void jacksonConsumersUseTheManagedMavenVersions()
      throws Exception {
    Path root = repositoryRoot();
    var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
    MavenVersionTestSupport.managedDependency(parent, "com.fasterxml.jackson.core:jackson-databind", "jackson.version");
    MavenVersionTestSupport.managedDependency(parent, "com.fasterxml.jackson.core:jackson-annotations", "jackson.annotations.version");
    MavenVersionTestSupport.managedDependency(parent, "com.fasterxml.jackson.dataformat:jackson-dataformat-yaml", "jackson.version");
    MavenVersionTestSupport.managedDependency(parent, "com.fasterxml.jackson.datatype:jackson-datatype-jsr310", "jackson.version");
    for (String module : JACKSON_DATABIND_MODULES)
      assertDependency(root, module, "com.fasterxml.jackson.core:jackson-databind");
    assertDependency(root, "regelsuche-experiments", "com.fasterxml.jackson.core:jackson-annotations");
    assertDependency(root, "regelsuche-core", "com.fasterxml.jackson.dataformat:jackson-dataformat-yaml");
    assertDependency(root, "app", "com.fasterxml.jackson.dataformat:jackson-dataformat-yaml");
    assertDependency(root, "regelsuche-learning", "com.fasterxml.jackson.datatype:jackson-datatype-jsr310");
    assertDependency(root, "regelsuche-discovery-sdk", "io.github.carstenartur:regelsuche-discovery");
  }

  @Test
  void neo4jTransportUsesOneManagedMavenBom()
      throws Exception {
    Path root = repositoryRoot();
    var pom = MavenPomTestSupport.parse(root.resolve("pom.xml")).getDocumentElement();
    MavenVersionTestSupport.managedDependency(pom, "io.netty:netty-bom", "netty.version");
    assertDependency(root, "app", "org.neo4j.driver:neo4j-java-driver");
    var management = MavenPomTestSupport.directChild(pom, "dependencyManagement");
    var dependencies = MavenPomTestSupport.directChild(management, "dependencies");
    assertNotNull(dependencies, "Maven dependency management must declare its BOMs");
    Element bom = null;
    for (var child = dependencies.getFirstChild(); child != null; child = child.getNextSibling()) {
      if (child instanceof Element dependency
          && "dependency".equals(dependency.getLocalName())
          && "io.netty".equals(MavenPomTestSupport.directChildText(dependency, "groupId"))
          && "netty-bom".equals(MavenPomTestSupport.directChildText(dependency, "artifactId"))) {
        assertTrue(bom == null, "Maven must import a single Netty BOM");
        bom = dependency;
      }
    }
    assertNotNull(bom, "Maven must import the Netty BOM");
    assertEquals(List.of("${netty.version}"),
        MavenPomTestSupport.directChildTexts(bom, "version"));
    assertEquals(List.of("pom"), MavenPomTestSupport.directChildTexts(bom, "type"));
    assertEquals(List.of("import"), MavenPomTestSupport.directChildTexts(bom, "scope"));
  }

  @Test
  void graalvmConsumersUseTheManagedMavenRuntime()
      throws Exception {
    Path root = repositoryRoot();
    MavenVersionTestSupport.managedDependency(MavenVersionTestSupport.model(root.resolve("pom.xml")),
        "org.graalvm.polyglot:polyglot", "graalvm.polyglot.version");
    assertDependency(root, "app", "org.graalvm.polyglot:polyglot");
    assertDependency(root, "regelsuche-math-sympy", "org.graalvm.polyglot:polyglot");
  }

  @Test
  void embeddedGraalpyPluginRuntimeAndPythonPackagesAreExplicitlyBound()
      throws Exception {
    Path root = repositoryRoot();
    var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
    MavenVersionTestSupport.managedPlugin(parent, "org.graalvm.python:graalpy-maven-plugin", "graalpy.version");
    var runtime = MavenVersionTestSupport.managedDependency(parent, "org.graalvm.polyglot:python", "graalpy.version");
    assertEquals("pom", MavenPomTestSupport.directChildText(runtime, "type"));
    MavenVersionTestSupport.managedDependency(parent, "org.graalvm.python:python-embedding", "graalpy.version");
    assertEquals(MavenVersionTestSupport.property(parent, "graalpy.version"),
        MavenVersionTestSupport.property(parent, "graalvm.polyglot.version"), "polyglot and embedded runtime APIs must agree");
    var module = MavenVersionTestSupport.model(root.resolve("regelsuche-math-sympy/pom.xml"));
    assertEquals("pom", MavenPomTestSupport.directChildText(
        MavenVersionTestSupport.dependency(module, "org.graalvm.polyglot:python"), "type"));
    MavenVersionTestSupport.dependency(module, "org.graalvm.python:python-embedding");
    var plugin = MavenVersionTestSupport.plugin(module, "org.graalvm.python:graalpy-maven-plugin");
    assertEquals(List.of("mpmath==1.3.0", "sympy==1.14.0"),
        MavenVersionTestSupport.elements(plugin, "package").stream().map(Element::getTextContent).map(String::trim).toList());
    assertTrue(MavenVersionTestSupport.elements(plugin, "goal").stream()
        .anyMatch(goal -> "process-graalpy-resources".equals(goal.getTextContent().trim())));
  }

  @Test
  void embeddedGraalpyNativeAccessIsExplicitInMavenAndIsolatedWorkers()
      throws IOException {
    Path root = repositoryRoot();
    String maven = Files.readString(
        root.resolve("regelsuche-math-sympy/pom.xml"));
    String argument = "--enable-native-access=ALL-UNNAMED";

    assertTrue(
        maven.contains("<argLine>@{argLine} " + argument),
        "Maven tests must preserve JaCoCo and authorize native access");
    for (String source : List.of(
        "regelsuche-math-sympy/src/maven-test/java/de/regelsuche/math/sympy/SympyRuntimeContainerIT.java",
        "regelsuche-sympy-jmh/src/test/java/de/regelsuche/benchmark/SympyFactorizationContainerIT.java"))
      assertTrue(Files.readString(root.resolve(source)).contains(argument),
          source + " must authorize the same native modules in the actual worker");
  }

  @Test
  void isolatedGraalpyNativeModulesBindTheirHostToolchain()
      throws IOException {
    Path root = repositoryRoot();
    String runtime = Files.readString(root.resolve(
        "regelsuche-math-sympy/src/main/java/de/regelsuche/math/sympy/"
            + "GraalPySymPyRuntime.java"));

    assertTrue(
        runtime.contains(
            ".option(\"python.IsolateNativeModules\", \"true\")"),
        "the embedded runtime must isolate native modules before replacement");
    assertTrue(
        runtime.contains(".allowCreateProcess(true)"),
        "GraalPy must be allowed to invoke patchelf for ELF relocation");
    assertTrue(
        runtime.contains(
            ".environment(\"PATH\", hostExecutablePath())"),
        "the context must expose only its explicit executable search path");
    assertTrue(
        !runtime.contains(".allowEnvironmentAccess("),
        "the embedded adapter must not inherit the complete host environment");

    // GraalPy's VFS rejects writes and deletes even when host IO is enabled.
    // IsolateNativeModules therefore needs the supported writable extraction path.
    assertTrue(
        runtime.contains(
            "GraalPyResources.extractVirtualFileSystemResources("),
        "the lock-bound VFS resources must be extracted before native isolation");
    assertTrue(
        runtime.contains("GraalPyResources.forExternalDirectory("),
        "replacement contexts must use GraalPy's writable external-directory configuration");
    assertTrue(
        runtime.contains("Files.createTempDirectory("),
        "each embedded runtime must own a private extracted resource tree");
    assertTrue(
        runtime.contains("deleteResources(externalResourcesDirectory)"),
        "closing the runtime must remove its private extracted resources");
    assertTrue(
        !runtime.contains(
            ".apply(GraalPyResources.forVirtualFileSystem(fileSystem))"),
        "native isolation must not run directly inside the read-only VFS");

    String image = Files.readString(root.resolve("Dockerfile.external-python"));
    assertTrue(image.contains("patchelf=0.14.3-1+b1"),
        "the actual Debian runtime worker must provision its pinned native-relocation tool");
    assertTrue(image.contains("--no-deps --require-hashes -r /tmp/requirements.txt"),
        "the executed worker must use the hash-bound Python package closure");
    for (String source : List.of(
        "regelsuche-math-sympy/src/maven-test/java/de/regelsuche/math/sympy/SympyRuntimeContainerIT.java",
        "regelsuche-sympy-jmh/src/test/java/de/regelsuche/benchmark/SympyFactorizationContainerIT.java")) {
      String content = Files.readString(root.resolve(source));
      assertTrue(content.contains("root.resolve(\"Dockerfile.external-python\")")
          && content.contains("root.resolve(\"regelsuche-sympy-jmh/requirements.txt\")"),
          source + " must execute inside the declared toolchain");
    }

    String adapterDocumentation = Files.readString(
        root.resolve("docs/sympy-factorization-adapter.md"));
    String testingDocumentation = Files.readString(
        root.resolve("docs/testing.md"));
    assertTrue(
        adapterDocumentation.contains("patchelf"),
        "the adapter documentation must expose the native-isolation prerequisite");
    assertTrue(
        adapterDocumentation.contains(
            "extractVirtualFileSystemResources"),
        "the adapter documentation must explain the writable extraction boundary");
    assertTrue(
        adapterDocumentation.contains("forExternalDirectory"),
        "the adapter documentation must name the supported runtime configuration");
    assertTrue(
        testingDocumentation.contains("patchelf"),
        "the checkout testing documentation must expose the same prerequisite");
  }

  @Test
  void embeddedGraalpyLockIsMavenOwnedAndComplete()
      throws Exception {
    Path root = repositoryRoot();
    Path module = root.resolve("regelsuche-math-sympy");
    String version = MavenVersionTestSupport.property(MavenVersionTestSupport.model(root.resolve("pom.xml")), "graalpy.version");
    String maven = Files.readString(module.resolve("pom.xml"));
    Path lockPath = module.resolve("graalpy.lock");

    assertTrue(
        maven.contains(
            "<graalPyLockFile>${project.basedir}/graalpy.lock</graalPyLockFile>"),
        "Maven must consume the committed module-local GraalPy lock");
    assertTrue(Files.isRegularFile(lockPath),
        "the GraalPy lock must be committed");

    String lock = Files.readString(lockPath);
    assertTrue(lock.contains("# graalpy-version: " + version),
        "the lock must bind the managed GraalPy version");
    assertTrue(lock.contains(
        "# input-packages: mpmath==1.3.0,sympy==1.14.0"),
        "the lock must bind the configured direct Python packages");
    assertEquals(
        List.of("mpmath==1.3.0", "sympy==1.14.0"),
        Files.readAllLines(lockPath).stream()
            .map(String::trim)
            .filter(line -> !line.isBlank() && !line.startsWith("#"))
            .toList(),
        "the lock must retain the exact resolved Python package closure");
  }

  private static void assertDependency(
      Path root,
      String module,
      String coordinate
  ) throws Exception {
    MavenVersionTestSupport.dependency(MavenVersionTestSupport.model(root.resolve(module).resolve("pom.xml")), coordinate);
  }

  private static Path repositoryRoot() {
    String configured = System.getProperty("regelsuche.repositoryRoot");
    assertNotNull(
        configured,
        "Maven must expose maven.multiModuleProjectDirectory to tests");
    return Path.of(configured).toAbsolutePath().normalize();
  }
}
