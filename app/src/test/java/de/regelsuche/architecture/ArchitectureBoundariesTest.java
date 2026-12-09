package de.regelsuche.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ArchitectureBoundariesTest {

    private static final Path REPO_ROOT = locateRepoRoot();

    @Test
    void teil0PortInterfacesExist() throws ClassNotFoundException {
        List<String> ports = List.of(
            "de.regelsuche.inventory.RuleIndex",
            "de.regelsuche.search.SearchTraceStore",
            "de.regelsuche.search.index.TermRuleIndex",
            "de.regelsuche.validation.CounterexampleSearchService",
            "de.regelsuche.equivalence.PolynomialEquivalenceService",
            "de.regelsuche.validation.CompletionService",
            "de.regelsuche.validation.CriticalPairService",
            "de.regelsuche.validation.NumericRelationService",
            "de.regelsuche.validation.MathematicalAlgorithmRegistry",
            "de.regelsuche.mining.HypothesisRepository",
            "de.regelsuche.benchmark.DiscoveryExperimentRunner"
        );
        for (String fqcn : ports) {
            Class<?> type = Class.forName(fqcn);
            assertTrue(type.isInterface(),
                () -> fqcn + " must be declared as an interface (Teil-0 \"Interfaces zuerst\")");
        }
    }

    @Test
    void physicalArchitectureModulesAreIncluded() throws IOException {
        String settings = Files.readString(REPO_ROOT.resolve("settings.gradle"));
        for (String module : settingsGradleModules(settings)) {
            assertTrue(settings.contains("'" + module + "'"),
                () -> "settings.gradle must include :" + module);
            assertTrue(Files.exists(REPO_ROOT.resolve(module).resolve("build.gradle")),
                () -> "Expected Gradle build file for :" + module);
        }
    }

    @Test
    void walkthroughDockerfileCopiesEveryGradleModule() throws IOException {
        String settings = Files.readString(REPO_ROOT.resolve("settings.gradle"));
        String dockerfile = Files.readString(REPO_ROOT.resolve("Dockerfile.walkthrough"));
        for (String module : settingsGradleModules(settings)) {
            assertTrue(dockerfile.contains("COPY " + module + "/build.gradle ./" + module + "/build.gradle"),
                () -> "Dockerfile must copy build.gradle for :" + module);
            assertTrue(dockerfile.contains("COPY " + module + " ./" + module),
                () -> "Dockerfile must copy sources for :" + module);
        }
    }

    @Test
    void physicalModuleDependenciesFollowTeil0Direction() throws IOException {
        Map<String, List<String>> expectedProjectDependencies = new LinkedHashMap<>();
        expectedProjectDependencies.put("regelsuche-core", List.of());
        expectedProjectDependencies.put("regelsuche-egraph", List.of(":regelsuche-core"));
        expectedProjectDependencies.put("regelsuche-search", List.of(":regelsuche-core", ":regelsuche-egraph"));
        expectedProjectDependencies.put("regelsuche-validation", List.of(":regelsuche-core"));
        expectedProjectDependencies.put("regelsuche-solver-ir", List.of(
            ":regelsuche-core", ":regelsuche-search", ":regelsuche-validation",
            ":regelsuche-math-algorithms"));
        expectedProjectDependencies.put("regelsuche-solver-portfolio", List.of(
            ":regelsuche-solver-ir"));
        expectedProjectDependencies.put("regelsuche-measurement-core", List.of());
        expectedProjectDependencies.put("regelsuche-math-algorithms", List.of(":regelsuche-core",
            ":regelsuche-validation", ":regelsuche-search", ":regelsuche-measurement-core"));
        expectedProjectDependencies.put("regelsuche-optimization-sdk", List.of(":regelsuche-search",
            ":regelsuche-math-algorithms", ":regelsuche-measurement-core"));
        expectedProjectDependencies.put("regelsuche-math-jas", List.of(":regelsuche-validation"));
        expectedProjectDependencies.put("regelsuche-persistence", List.of(":regelsuche-core"));
        expectedProjectDependencies.put("regelsuche-learning", List.of(
            ":regelsuche-core", ":regelsuche-search", ":regelsuche-validation",
            ":regelsuche-solver-ir", ":regelsuche-math-algorithms"));
        expectedProjectDependencies.put("regelsuche-persistence-hibernate", List.of(":regelsuche-persistence",
            ":regelsuche-learning", ":regelsuche-validation", ":regelsuche-core"));
        expectedProjectDependencies.put("regelsuche-experiments", List.of(":regelsuche-search", ":regelsuche-validation",
            ":regelsuche-math-algorithms", ":regelsuche-optimization-sdk", ":regelsuche-discovery"));
        expectedProjectDependencies.put("regelsuche-cli", List.of());
        expectedProjectDependencies.put("regelsuche-discovery", List.of(":regelsuche-core", ":regelsuche-search",
            ":regelsuche-validation", ":regelsuche-solver-ir", ":regelsuche-math-algorithms"));
        expectedProjectDependencies.put("regelsuche-quality", List.of());
        expectedProjectDependencies.put("regelsuche-plugin-api", List.of(":regelsuche-search"));
        expectedProjectDependencies.put("regelsuche-extension-api", List.of(":regelsuche-core"));
        expectedProjectDependencies.put("regelsuche-extension-runtime", List.of(":regelsuche-extension-api"));
        expectedProjectDependencies.put("regelsuche-discovery-sdk", List.of(":regelsuche-discovery", ":regelsuche-extension-api"));
        expectedProjectDependencies.put("regelsuche-bom", List.of());
        expectedProjectDependencies.put("app", List.of(":regelsuche-core", ":regelsuche-egraph", ":regelsuche-search",
            ":regelsuche-validation", ":regelsuche-math-algorithms", ":regelsuche-optimization-sdk",
            ":regelsuche-persistence", ":regelsuche-persistence-hibernate",
            ":regelsuche-learning", ":regelsuche-experiments", ":regelsuche-cli", ":regelsuche-discovery",
            ":regelsuche-solver-portfolio", ":regelsuche-plugin-api", ":regelsuche-discovery-sdk",
            ":regelsuche-extension-api", ":regelsuche-extension-runtime"));
        for (Map.Entry<String, List<String>> entry : expectedProjectDependencies.entrySet()) {
            String build = Files.readString(REPO_ROOT.resolve(entry.getKey()).resolve("build.gradle"));
            List<String> declared = projectDependencyTokens(build);
            for (String expected : entry.getValue()) {
                assertTrue(declared.contains(expected),
                    () -> entry.getKey() + " must depend on " + expected);
            }
            for (String declaredDependency : declared) {
                assertTrue(entry.getValue().contains(declaredDependency),
                    () -> entry.getKey() + " declares unexpected project dependency " + declaredDependency);
            }
        }
    }

    @Test
    void physicalModuleDependencyScannerDoesNotConflateTestAdaptersWithRuntimeEdges() {
        String fixture = "api project(':regelsuche-core')\n"
            + "implementation project(':regelsuche-solver-ir')\n"
            + "testImplementation project(':regelsuche-solver-portfolio')\n"
            + "testRuntimeOnly project(':regelsuche-solver-portfolio')\n";
        assertEquals(List.of(":regelsuche-core", ":regelsuche-solver-ir"),
            projectDependencyTokens(fixture));
    }

    @Test
    void architectureDocumentsExist() {
        assertTrue(Files.exists(REPO_ROOT.resolve("docs/architecture.md")));
        assertTrue(Files.exists(REPO_ROOT.resolve("docs/module-structure.md")));
        assertTrue(Files.exists(REPO_ROOT.resolve("docs/dependency-rules.md")));
        assertTrue(Files.exists(REPO_ROOT.resolve("docs/testing-strategy.md")));
        assertTrue(Files.exists(REPO_ROOT.resolve("docs/adr/0001-logical-module-boundaries.md")));
    }

    @Test
    void mathematicalCoreHasNoInfrastructureImports() throws IOException {
        List<String> forbiddenTokens = List.of(
            "org.neo4j",
            "org.springframework",
            "org.hibernate",
            "jakarta.persistence",
            "javax.persistence",
            "testcontainers",
            "docker",
            "org.graalvm"
        );
        Path mainJavaRoot = REPO_ROOT.resolve("regelsuche-core/src/main/java");

        try (Stream<Path> files = Files.walk(mainJavaRoot)) {
            files.filter(path -> path.toString().endsWith(".java"))
                .forEach(path -> assertFileHasNoForbiddenToken(path, forbiddenTokens));
        }
        assertFileHasNoForbiddenToken(REPO_ROOT.resolve("regelsuche-core/build.gradle"), forbiddenTokens);
    }

    @Test
    void searchKernelHasNoPersistenceInfrastructureImports() throws IOException {
        List<String> forbiddenTokens = List.of(
            "org.neo4j",
            "org.hibernate",
            "jakarta.persistence",
            "javax.persistence",
            "testcontainers",
            "org.graalvm"
        );
        Path mainJavaRoot = REPO_ROOT.resolve("regelsuche-search/src/main/java");

        try (Stream<Path> files = Files.walk(mainJavaRoot)) {
            files.filter(path -> path.toString().endsWith(".java"))
                .forEach(path -> assertFileHasNoForbiddenToken(path, forbiddenTokens));
        }
        assertFileHasNoForbiddenToken(REPO_ROOT.resolve("regelsuche-search/build.gradle"), forbiddenTokens);
    }

    @Test
    void experimentsKernelHasNoPersistenceInfrastructureImports() throws IOException {
        List<String> forbiddenTokens = List.of(
            "org.neo4j",
            "org.hibernate",
            "jakarta.persistence",
            "javax.persistence",
            "testcontainers",
            "docker",
            "org.graalvm"
        );
        Path mainJavaRoot = REPO_ROOT.resolve("regelsuche-experiments/src/main/java");

        try (Stream<Path> files = Files.walk(mainJavaRoot)) {
            files.filter(path -> path.toString().endsWith(".java"))
                .forEach(path -> assertFileHasNoForbiddenToken(path, forbiddenTokens));
        }
        assertFileHasNoForbiddenToken(REPO_ROOT.resolve("regelsuche-experiments/build.gradle"), forbiddenTokens);
    }

    @Test
    void persistenceKernelHasNoDatabaseDriverImports() throws IOException {
        List<String> forbiddenTokens = List.of(
            "org.neo4j",
            "org.hibernate",
            "jakarta.persistence",
            "javax.persistence",
            "testcontainers",
            "org.graalvm"
        );
        Path mainJavaRoot = REPO_ROOT.resolve("regelsuche-persistence/src/main/java");

        try (Stream<Path> files = Files.walk(mainJavaRoot)) {
            files.filter(path -> path.toString().endsWith(".java"))
                .forEach(path -> assertFileHasNoForbiddenToken(path, forbiddenTokens));
        }
        assertFileHasNoForbiddenToken(REPO_ROOT.resolve("regelsuche-persistence/build.gradle"), forbiddenTokens);
    }

    @Test
    void hibernateInfrastructureLivesOnlyInHibernatePersistenceAdapter() throws IOException {
        String adapterBuild = Files.readString(REPO_ROOT.resolve("regelsuche-persistence-hibernate/build.gradle"));
        assertTrue(adapterBuild.contains("libs.hibernate.core"),
            "regelsuche-persistence-hibernate must own Hibernate dependencies");

        Path adapterRoot = REPO_ROOT.resolve("regelsuche-persistence-hibernate/src/main/java");
        try (Stream<Path> files = Files.walk(adapterRoot)) {
            assertTrue(files.filter(path -> path.toString().endsWith(".java"))
                    .map(path -> readFile(path).contains("org.hibernate") || readFile(path).contains("jakarta.persistence"))
                    .reduce(false, Boolean::logicalOr),
                "Hibernate adapter module should contain Hibernate/JPA integration code");
        }
    }

    @Test
    void learningKernelHasNoInfrastructureImports() throws IOException {
        List<String> forbiddenTokens = List.of(
            "org.neo4j",
            "org.hibernate",
            "jakarta.persistence",
            "javax.persistence",
            "testcontainers",
            "docker",
            "org.graalvm"
        );
        Path mainJavaRoot = REPO_ROOT.resolve("regelsuche-learning/src/main/java");

        try (Stream<Path> files = Files.walk(mainJavaRoot)) {
            files.filter(path -> path.toString().endsWith(".java"))
                .forEach(path -> assertFileHasNoForbiddenToken(path, forbiddenTokens));
        }
        assertFileHasNoForbiddenToken(REPO_ROOT.resolve("regelsuche-learning/build.gradle"), forbiddenTokens);
    }

    @Test
    void cliKernelHasNoInfrastructureImports() throws IOException {
        List<String> forbiddenTokens = List.of(
            "org.neo4j",
            "org.hibernate",
            "jakarta.persistence",
            "javax.persistence",
            "testcontainers",
            "docker",
            "org.graalvm"
        );
        Path mainJavaRoot = REPO_ROOT.resolve("regelsuche-cli/src/main/java");

        try (Stream<Path> files = Files.walk(mainJavaRoot)) {
            files.filter(path -> path.toString().endsWith(".java"))
                .forEach(path -> assertFileHasNoForbiddenToken(path, forbiddenTokens));
        }
        assertFileHasNoForbiddenToken(REPO_ROOT.resolve("regelsuche-cli/build.gradle"), forbiddenTokens);
    }

    @Test
    void discoveryKernelHasNoInfrastructureImports() throws IOException {
        List<String> forbiddenTokens = List.of(
            "org.neo4j",
            "org.hibernate",
            "jakarta.persistence",
            "javax.persistence",
            "testcontainers",
            "docker",
            "org.graalvm"
        );
        Path mainJavaRoot = REPO_ROOT.resolve("regelsuche-discovery/src/main/java");

        try (Stream<Path> files = Files.walk(mainJavaRoot)) {
            files.filter(path -> path.toString().endsWith(".java"))
                .forEach(path -> assertFileHasNoForbiddenToken(path, forbiddenTokens));
        }
        assertFileHasNoForbiddenToken(REPO_ROOT.resolve("regelsuche-discovery/build.gradle"), forbiddenTokens);
    }

    private static List<String> projectDependencyTokens(String buildFileContent) {
        return buildFileContent.lines()
            .map(String::trim)
            // Only production edges participate in the physical module topology.
            // Proof adapters used by test-only end-to-end checks are not runtime dependencies.
            .filter(line -> line.startsWith("api project(':")
                || line.startsWith("implementation project(':")
                || line.startsWith("compileOnly project(':")
                || line.startsWith("runtimeOnly project(':"))
            .map(line -> line.substring(line.indexOf("project(':") + "project('".length()))
            .map(token -> token.substring(0, token.indexOf("')")))
            .toList();
    }

    private static List<String> settingsGradleModules(String settingsFileContent) {
        int includeStart = settingsFileContent.indexOf("include(");
        int includeEnd = settingsFileContent.indexOf(')', includeStart);
        assertTrue(includeStart >= 0 && includeEnd > includeStart, "settings.gradle must contain include(...)");
        return settingsFileContent.substring(includeStart, includeEnd).lines()
            .map(String::trim)
            .filter(line -> line.startsWith("'"))
            .map(line -> line.substring(1, line.indexOf("'", 1)))
            .toList();
    }

    private static void assertFileHasNoForbiddenToken(Path file, List<String> forbiddenTokens) {
        String content = readFile(file);
        for (String forbidden : forbiddenTokens) {
            assertFalse(content.contains(forbidden),
                () -> "Core file must not reference infrastructure token '" + forbidden + "': " + file);
        }
    }

    private static String readFile(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException exception) {
            throw new RuntimeException("Could not read " + file, exception);
        }
    }

    private static Path locateRepoRoot() {
        Path current = Path.of("").toAbsolutePath().normalize();
        while (current != null) {
            if (Files.exists(current.resolve("README.md"))
                && Files.exists(current.resolve("settings.gradle"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("Could not locate repository root from working directory");
    }
}
