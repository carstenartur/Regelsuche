package de.regelsuche.quality.aggregate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.release.DomainGenericQualificationRunner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.utility.MountableFile;

/** Additional cross-file assertions formerly owned only by Gradle Exec tasks. */
class MavenScriptEvidenceIT {
    static final String OUTPUT = "regelsuche-quality-aggregate/target/reports/maven-script-verification";
    static final List<String> FRESH_INPUTS = List.of(
        "regelsuche-discovery/build/reports/domain-lifecycle-handoff",
        "regelsuche-autopilot/build/reports/domain-lifecycle-handoff",
        "app/build/reports/plugin-artifact-index",
        "app/build/reports/plugin-artifact-trust",
        "app/build/reports/plugin-trust-store-revision",
        "regelsuche-discovery/target/surefire-reports/TEST-de.regelsuche.discovery.domain.FiniteDifferenceSequenceDomainTest.xml",
        "regelsuche-proof-tests/target/reports/checked-proof/regelsuche-solver-portfolio-jupiter.xml",
        "app/target/surefire-reports/TEST-de.regelsuche.learning.MacroLearningPipelineReplayIntegrationTest.xml",
        MavenQualifiedReleaseReadinessIT.OUTPUT);

    @Test
    @Timeout(1500)
    void currentMavenEvidencePassesTheAdditionalScriptAndMutationContracts() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot")).toRealPath();
        Instant reactorStart = Instant.parse(System.getProperty("regelsuche.reactorStart"));
        Path reports = root.resolve(OUTPUT);
        freshDirectory(reports);
        Map<String, String> inputs = new TreeMap<>();
        for (String relative : FRESH_INPUTS) inputs.putAll(freshSnapshot(root, Path.of(relative), reactorStart));
        Path domain = reports.resolve("domain-generic-qualification");
        var runner = new DomainGenericQualificationRunner();
        assertTrue(runner.run(domain).domainGenericClaimAuthorized());
        assertTrue(runner.verifyRetained(domain).domainGenericClaimAuthorized());
        runner.verifyRetainedProduct(domain);

        List<Map<String, Object>> commands = new ArrayList<>();
        Map<String, Object> receipt = new LinkedHashMap<>();
        receipt.put("schema", "regelsuche.maven.script-evidence/v1");
        receipt.put("reactorStartedAt", reactorStart.toString());
        receipt.put("inputSha256", inputs);
        receipt.put("commands", commands);
        receipt.put("status", "RUNNING");
        Path result = reports.resolve("verification.json");
        writeJson(result, receipt);
        var image = new ImageFromDockerfile().withFileFromPath("Dockerfile", root.resolve("Dockerfile.maven-verification"));
        try (var worker = new GenericContainer<>(image).withNetworkMode("none")
                .withStartupTimeout(Duration.ofMinutes(5)).withWorkingDirectory("/verification")) {
            // Only explicitly named source and fresh Maven products enter the worker.
            // Historic build trees and whole checkouts are never copied here.
            for (String relative : List.of("scripts", "config", "docs/schemas", "docs/generated",
                    "app/src/main", "app/src/buildProvenance", "reproduction/safe-runtime", "README.md",
                    "research/challenges/generated/challenge-portfolio.json")) {
                copy(worker, root.resolve(relative), "/verification/" + relative);
            }
            try (var docs = Files.list(root.resolve("docs"))) {
                for (Path doc : docs.filter(p -> p.toString().endsWith(".md")).toList()) {
                    copy(worker, doc, "/verification/docs/" + doc.getFileName());
                }
            }
            for (String relative : FRESH_INPUTS) copy(worker, root.resolve(relative), "/verification/" + relative);
            copy(worker, domain, "/verification/regelsuche-release/build/reports/domain-generic-qualification");
            List<String> linkedDirectories = copyDocumentationLinks(worker, root);
            worker.start();
            if (!linkedDirectories.isEmpty()) {
                List<String> mkdir = new ArrayList<>(List.of("mkdir", "-p"));
                mkdir.addAll(linkedDirectories);
                command(worker, reports, commands, "documentation-link-directories", mkdir.toArray(String[]::new));
            }
            receipt.put("containerImageId", worker.getContainerInfo().getImageId());
            command(worker, reports, commands, "python-identity", "python", "--version");
            command(worker, reports, commands, "openssl-identity", "openssl", "version");
            for (String script : List.of("verify-domain-lifecycle-handoff.py", "verify-domain-generic-qualification.py",
                    "verify-plugin-artifact-index-evidence.py", "verify-plugin-artifact-trust-evidence.py",
                    "verify-plugin-trust-store-revision-evidence.py", "test-workbench-certificate-api.py",
                    "test-jmh-precision-study-v1.py", "test-jmh-precision-study-v2.py", "test-jmh-jar-identity-v2.py",
                    "test-maven-reproduction-source.py")) {
                command(worker, reports, commands, script, "python", "-B", "scripts/" + script);
            }
            command(worker, reports, commands, "historical-evidence-restore-controls",
                "python", "-B", "scripts/maintenance/test_restore_historical_evidence.py");
            String release = MavenQualifiedReleaseReadinessIT.OUTPUT + "/release-readiness-";
            String qualifier = "regelsuche-release/build/reports/domain-generic-qualification/qualification-";
            command(worker, reports, commands, "capability-generation", "python", "-B", "scripts/generate-capability-status.py",
                "--repository-root", ".", "--release-report", release + "report.json", "--release-run", release + "run.json",
                "--domain-report", qualifier + "report.json", "--domain-run", qualifier + "run.json",
                "--repository-revision", "WORKTREE", "--json-output", "docs/generated/capability-status.json",
                "--markdown-output", "docs/generated/capability-status.md", "--check", "--check-docs");
            command(worker, reports, commands, "capability-status", "python", "-B", "scripts/verify-capability-status.py");
            command(worker, reports, commands, "safe-runtime-controls", "python", "-B", "-m", "unittest",
                "discover", "-s", "scripts/safe_runtime_qualification", "-p", "test_*.py", "-v");
            command(worker, reports, commands, "discovery-challenge-pilots", "python", "-B",
                "scripts/run-discovery-challenge-development-pilots.py", "--root", ".", "--authority", "maven",
                "--reuse-test-results", "--output", "/tmp/discovery-challenge-pilots.json");
            worker.copyFileFromContainer("/tmp/discovery-challenge-pilots.json", reports.resolve("discovery-challenge-pilots.json").toString());
            receipt.put("status", "PASSED");
        } catch (Exception | AssertionError failure) {
            receipt.put("status", "FAILED");
            receipt.put("error", failure.toString());
            throw failure;
        } finally {
            writeJson(result, receipt);
        }
    }

    static Map<String, String> freshSnapshot(Path root, Path relative, Instant start) throws Exception {
        Path directory = root.resolve(relative);
        requireNoSymlinks(directory);
        if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) throw new IOException("missing current Maven evidence: " + relative);
        Map<String, String> hashes = new TreeMap<>();
        try (var files = Files.walk(directory)) {
            for (Path file : files.sorted().toList()) {
                requireNoSymlinks(file);
                if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) continue;
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) == 0)
                    throw new IOException("invalid Maven evidence file: " + file);
                if (Files.getLastModifiedTime(file).toInstant().isBefore(start))
                    throw new IOException("stale Maven evidence predates this reactor: " + file);
                hashes.put(root.relativize(file).toString().replace('\\', '/'),
                    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            }
        }
        if (hashes.isEmpty()) throw new IOException("empty current Maven evidence: " + relative);
        return hashes;
    }

    static void freshDirectory(Path directory) throws IOException {
        requireNoSymlinks(directory);
        if (Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) {
            try (var files = Files.walk(directory)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                    requireNoSymlinks(file);
                    Files.delete(file);
                }
            }
        }
        Files.createDirectories(directory);
    }

    static void requireNoSymlinks(Path file) throws IOException {
        for (Path current = file.toAbsolutePath(); current != null; current = current.getParent()) {
            if (Files.isSymbolicLink(current)) throw new IOException("symbolic evidence path: " + current);
        }
    }

    private static void copy(GenericContainer<?> worker, Path source, String destination) throws IOException {
        requireNoSymlinks(source);
        if (!Files.exists(source, LinkOption.NOFOLLOW_LINKS)) throw new IOException("missing verifier input: " + source);
        worker.withCopyFileToContainer(MountableFile.forHostPath(source), destination);
    }

    private static List<String> copyDocumentationLinks(GenericContainer<?> worker, Path root) throws IOException {
        // The original documentation validator follows direct local links. Copy
        // those exact source files, without importing unrelated historic trees.
        Pattern links = Pattern.compile("(?<!!)\\[[^\\]]+\\]\\(([^)]+)\\)");
        var directories = new TreeSet<String>();
        var files = new TreeSet<Path>();
        for (String relative : List.of("README.md", "docs/discovery-status.md", "docs/README.md",
                "docs/capability-status.md", "docs/generated/capability-status.md")) {
            Path document = root.resolve(relative);
            var matches = links.matcher(Files.readString(document));
            while (matches.find()) {
                String target = matches.group(1).strip();
                if (target.isEmpty() || target.startsWith("http://") || target.startsWith("https://")
                        || target.startsWith("mailto:") || target.startsWith("#")) continue;
                Path source = document.getParent().resolve(target.split("#", 2)[0]).normalize();
                if (!source.startsWith(root)) throw new IOException("documentation link escapes source: " + relative);
                requireNoSymlinks(source);
                String destination = "/verification/" + root.relativize(source).toString().replace('\\', '/');
                if (Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) files.add(source);
                else if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) directories.add(destination);
                else throw new IOException("missing documentation link: " + source);
            }
        }
        for (Path source : files) copy(worker, source,
            "/verification/" + root.relativize(source).toString().replace('\\', '/'));
        return List.copyOf(directories);
    }

    static String command(GenericContainer<?> worker, Path reports, List<Map<String, Object>> commands,
            String name, String... arguments) throws Exception {
        var execution = worker.execInContainer(arguments);
        Files.writeString(reports.resolve(name + ".stdout.log"), execution.getStdout());
        Files.writeString(reports.resolve(name + ".stderr.log"), execution.getStderr());
        commands.add(Map.of("name", name, "arguments", List.of(arguments), "exitCode", execution.getExitCode()));
        assertEquals(0, execution.getExitCode(), () -> name + " failed; " + execution.getStderr() + execution.getStdout());
        return execution.getStdout();
    }

    private static void writeJson(Path output, Object value) throws IOException {
        Files.writeString(output, new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(value) + "\n");
    }
}
