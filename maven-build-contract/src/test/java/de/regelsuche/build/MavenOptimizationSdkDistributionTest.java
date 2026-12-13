package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/** Real builds and consumers belong to Maven/JUnit, not workflow shell assertions. */
class MavenOptimizationSdkDistributionTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    @EnabledIfSystemProperty(named = "regelsuche.sdk.packageOptimization", matches = "true")
    void packageConfiguredDistribution(@TempDir Path scratch) throws Exception {
        Path output = Path.of(System.getProperty("regelsuche.sdk.optimizationOutput")).toAbsolutePath();
        Path dependencies = Path.of(System.getProperty("regelsuche.sdk.optimizationDependencies")).toAbsolutePath();
        Path repository = Path.of(System.getProperty("regelsuche.sdk.optimizationRepository")).toAbsolutePath();
        var result = OptimizationSdkArchive.create(repositoryRoot(), repository, dependencies, output, scratch);
        verifyDistribution(result, output, result.revision());
    }

    @Test
    @Tag("sdk-distribution-reproducibility")
    @Tag("sdk-distribution-first")
    @EnabledIfSystemProperty(named = "regelsuche.sdk.distribution", matches = "true")
    void firstCleanBuildAndFreshConsumer(@TempDir Path scratch) throws Exception {
        build(phase("first", true), "first", scratch);
    }

    @Test
    @Tag("sdk-distribution-reproducibility")
    @Tag("sdk-distribution-second")
    @EnabledIfSystemProperty(named = "regelsuche.sdk.distribution", matches = "true")
    void secondCleanBuildAndFreshConsumer(@TempDir Path scratch) throws Exception {
        build(phase("second", false), "second", scratch);
    }

    @Test
    @Tag("sdk-distribution-reproducibility")
    @Tag("sdk-distribution-complete")
    @EnabledIfSystemProperty(named = "regelsuche.sdk.distribution", matches = "true")
    void twoCleanBuildsAndFreshConsumersProduceIdenticalSourceBoundDistributions() throws Exception {
        Phase phase = phase("complete", false);
        Path evidence = phase.evidence();
        var first = phase.run().verify("first");
        var second = phase.run().verify("second");
        assertEquals(first.sdkTests(), second.sdkTests(), "Both clean builds must execute the same SDK test count");
        List<Path> distributions = List.of(evidence.resolve("first"), evidence.resolve("second"));
        List<Path> entries = relativeFiles(distributions.getFirst());
        assertFalse(entries.isEmpty(), "An empty distribution is not reproducibility evidence");
        assertEquals(entries, relativeFiles(distributions.getLast()));
        for (Path relative : entries) {
            assertEquals(-1L, Files.mismatch(distributions.getFirst().resolve(relative), distributions.getLast().resolve(relative)),
                "Distribution bytes differ: " + relative);
        }
        unchanged(phase, "complete-after");
        var receipt = JSON.createObjectNode();
        receipt.put("status", "PASS");
        receipt.put("sourceRevision", phase.run().binding().revision());
        receipt.put("sourceTree", phase.run().binding().tree());
        receipt.put("sourceFilesSha256", phase.run().binding().sourceFilesSha256());
        receipt.put("runNonce", phase.run().nonce());
        receipt.put("cleanBuilds", 2);
        receipt.put("sdkTestsPerBuild", first.sdkTests());
        receipt.put("freshConsumers", 2);
        receipt.put("identicalDistributionFiles", entries.size());
        receipt.set("phaseReceipts", JSON.valueToTree(Map.of(
            "first", SdkReproducibilityRun.hash(evidence.resolve("first-completed.json")),
            "second", SdkReproducibilityRun.hash(evidence.resolve("second-completed.json")))));
        phase.run().complete(receipt);
    }

    private record Phase(Path root, Path evidence, SdkReproducibilityRun run) {}

    private static Phase phase(String name, boolean first) throws Exception {
        Path root = repositoryRoot();
        Path reports = root.resolve("maven-build-contract/target/surefire-reports");
        Files.createDirectories(reports);
        var session = SdkReproducibilityRun.mavenSession();
        Path evidence = SdkReproducibilityRun.directory(reports, session);
        if (first) Files.createDirectory(evidence);
        var binding = binding(root, evidence, name + "-before", session);
        var fork = SdkReproducibilityRun.ProcessIdentity.of(ProcessHandle.current());
        var qualification = first ? SdkReproducibilityRun.create(evidence, binding, fork)
            : SdkReproducibilityRun.open(evidence, binding, fork);
        qualification.begin(name);
        return new Phase(root, evidence, qualification);
    }

    private static SdkReproducibilityRun.Binding binding(Path root, Path evidence, String prefix,
            SdkReproducibilityRun.ProcessIdentity session) throws Exception {
        String revision = run(root, evidence.resolve(prefix + "-source-revision.txt"), "git", "rev-parse", "HEAD").trim();
        String tree = run(root, evidence.resolve(prefix + "-source-tree.txt"), "git", "rev-parse", "HEAD^{tree}").trim();
        String epoch = run(root, evidence.resolve(prefix + "-source-epoch.txt"), "git", "show", "-s", "--format=%ct", "HEAD").trim();
        assertTrue(revision.matches("[0-9a-f]{40}"), revision);
        assertTrue(tree.matches("[0-9a-f]{40}"), tree);
        assertTrue(epoch.matches("[0-9]+"), epoch);
        assertTrue(run(root, evidence.resolve(prefix + "-source-status.txt"), "git", "status", "--porcelain",
            "--untracked-files=normal").isBlank(), "Qualification requires a clean committed source tree");
        var files = new TreeMap<String, String>();
        String tracked = run(root, evidence.resolve(prefix + "-tracked-files.txt"), "git", "ls-files", "-z");
        for (String name : tracked.split("\0")) files.put(name, SdkReproducibilityRun.hash(root.resolve(name)));
        assertFalse(files.isEmpty(), "No actual source inputs bound");
        Path inventory = evidence.resolve(prefix + "-source-files.json");
        SdkReproducibilityRun.writeNew(inventory, files);
        return new SdkReproducibilityRun.Binding(revision, tree, epoch, SdkReproducibilityRun.hash(inventory),
            root.toRealPath().toString(), Path.of(System.getProperty("regelsuche.mavenLocalRepository")).toRealPath().toString(),
            Path.of(System.getProperty("java.home")).toRealPath().toString(), session);
    }

    private static void unchanged(Phase phase, String prefix) throws Exception {
        assertEquals(phase.run().binding(), binding(phase.root(), phase.evidence(), prefix,
            SdkReproducibilityRun.mavenSession()), "Actual source inputs or toolchain changed during qualification");
    }

    private static void build(Phase phase, String attempt, Path scratch) throws Exception {
        Path evidence = phase.evidence();
        var binding = phase.run().binding();
        // A nested clean in the calling reactor deletes its already generated
        // AI knowledge, dependency graph, coverage and test evidence. Each SDK
        // attempt must own its checkout as well as its distribution outputs.
        Path root = cleanCheckout(phase.root(), binding.revision(), binding.tree(),
            scratch.resolve("source"), evidence, attempt);
        String maven = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("windows") ? "mvn.cmd" : "mvn";
        Path repository = Path.of(binding.repository());
        run(root, evidence.resolve(attempt + "-java-version.txt"), Path.of(binding.javaHome(), "bin", "java").toString(), "-version");
        run(root, evidence.resolve(attempt + "-maven-version.txt"), maven, "--version");
        Path output = evidence.resolve(attempt);
        Path dependencies = evidence.resolve(attempt + "-dependencies");
        // This reactor does not contain maven-build-contract: no recursive invocation of this test.
        run(root, evidence.resolve(attempt + "-maven.log"), maven, "--batch-mode", "--no-transfer-progress",
            "-Psdk-release", "-pl", "regelsuche-optimization-sdk", "-am", "clean", "install",
            "-Dproject.build.outputTimestamp=" + binding.epoch(), "-Dmaven.repo.local=" + repository);
        long tests = verifyTestReports(root, evidence.resolve(attempt + "-test-reports"));
        run(root, evidence.resolve(attempt + "-dependencies.log"), maven, "--batch-mode", "--no-transfer-progress",
            "-pl", "regelsuche-optimization-sdk", "dependency:copy-dependencies", "-DincludeScope=runtime",
            "-DexcludeGroupIds=io.github.carstenartur", "-DoutputDirectory=" + dependencies,
            "-Dmaven.repo.local=" + repository);
        var result = OptimizationSdkArchive.create(root, repository, dependencies, output, evidence);
        verifyDistribution(result, output, binding.revision());
        SdkReproducibilityRun.writeNew(evidence.resolve(attempt + "-consumer.json"), result);
        unchanged(phase, attempt + "-after");
        phase.run().finish(attempt, tests);
    }

    static Path cleanCheckout(Path source, String revision, String tree, Path checkout,
            Path evidence, String attempt) throws Exception {
        run(source, evidence.resolve(attempt + "-clone.log"), "git", "clone", "--shared", "--no-checkout",
            "--", source.toString(), checkout.toString());
        run(checkout, evidence.resolve(attempt + "-checkout.log"), "git", "checkout", "--detach", revision);
        assertEquals(revision, run(checkout, evidence.resolve(attempt + "-checkout-revision.txt"),
            "git", "rev-parse", "HEAD").trim());
        assertEquals(tree, run(checkout, evidence.resolve(attempt + "-checkout-tree.txt"),
            "git", "rev-parse", "HEAD^{tree}").trim());
        assertTrue(run(checkout, evidence.resolve(attempt + "-checkout-status.txt"),
            "git", "status", "--porcelain", "--untracked-files=normal").isBlank());
        return checkout;
    }

    private static void verifyDistribution(OptimizationSdkArchive.Result result, Path output, String revision)
            throws Exception {
        assertEquals(revision, result.revision());
        assertTrue(Files.isRegularFile(result.archive()), "Missing final optimizer ZIP");
        Path jar = result.jar().toAbsolutePath().normalize();
        assertTrue(jar.startsWith(output.toAbsolutePath().normalize()), "Packager must return its own output");
        assertTrue(Files.isRegularFile(jar), jar.toString());
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar)));
        assertEquals(hash, result.sha256());
        Path qualification = output.resolve("regelsuche-optimization-sdk-" + result.version() + "-qualification.json");
        JsonNode proof = JSON.readTree(Files.readString(qualification));
        assertEquals("regelsuche.optimization-distribution/v1", proof.path("schema").asText());
        assertEquals(revision, proof.path("sourceRevision").asText());
        assertEquals(hash, proof.path("standaloneJarSha256").asText());
        assertEquals(25, proof.path("javaRelease").asInt());
        assertTrue(proof.path("consumer").path("freshDirectory").asBoolean());
        assertTrue(proof.path("consumer").path("emptyDependencyCache").asBoolean());
        String log = proof.path("consumer").path("output").asText();
        assertTrue(log.contains("optimization=VERIFIED"), log);
        assertTrue(log.contains("checked=ORIGINAL_OVERFLOW_DETECTED"), log);
        assertTrue(log.contains("iteration=VERIFIED_TELESCOPING_5050"), log);
        assertTrue(log.contains("series=VERIFIED_RUNTIME_POLYNOMIAL_AND_AFFINE"), log);
        try (JarFile binary = new JarFile(jar.toFile())) {
            assertEquals(revision, binary.getManifest().getMainAttributes().getValue("Source-Revision"));
        }
        var members = OptimizationSdkArchive.readZip(result.archive());
        String jarName = output.relativize(jar).toString().replace(java.io.File.separatorChar, '/');
        assertEquals(hash, StudentSdkArchive.sha256(members.get(jarName)));
        assertEquals(hash + "\n", new String(members.get(jarName + ".sha256"), java.nio.charset.StandardCharsets.UTF_8));
    }

    private static long verifyTestReports(Path root, Path retained) throws Exception {
        Path reports = root.resolve("regelsuche-optimization-sdk/target/surefire-reports");
        Files.createDirectories(retained);
        var factory = DocumentBuilderFactory.newDefaultInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        long total = 0;
        try (var files = Files.list(reports)) {
            for (Path file : files.filter(p -> p.getFileName().toString().startsWith("TEST-")
                    && p.getFileName().toString().endsWith(".xml")).sorted().toList()) {
                Files.copy(file, retained.resolve(file.getFileName()));
                var suite = factory.newDocumentBuilder().parse(file.toFile()).getDocumentElement();
                assertEquals("testsuite", suite.getTagName(), file.toString());
                for (String outcome : List.of("failures", "errors", "skipped")) {
                    assertEquals(0, Integer.parseInt(suite.getAttribute(outcome)), file + ": " + outcome);
                }
                total += Long.parseLong(suite.getAttribute("tests"));
            }
        }
        assertTrue(total > 0, "No SDK tests executed");
        return total;
    }

    private static List<Path> relativeFiles(Path directory) throws IOException {
        try (var files = Files.walk(directory)) {
            return files.filter(Files::isRegularFile).map(directory::relativize).sorted().toList();
        }
    }

    static String run(Path root, Path log, String... command) throws Exception {
        Files.createFile(log);
        Process process = new ProcessBuilder(command).directory(root.toFile())
            .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(15, TimeUnit.MINUTES), "SDK command timed out; see " + log);
            String output = Files.readString(log);
            assertEquals(0, process.exitValue(), () -> "Command failed: " + String.join(" ", command) + "\n"
                + output.substring(Math.max(0, output.length() - 12000)));
            return output;
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
    }
}
