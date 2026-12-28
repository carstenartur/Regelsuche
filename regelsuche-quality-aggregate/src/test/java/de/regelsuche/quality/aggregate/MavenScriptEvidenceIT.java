package de.regelsuche.quality.aggregate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.release.DomainGenericQualificationMain;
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
import java.util.Set;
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
    static final String FINITE_SEQUENCE_REPLAY =
        "regelsuche-release/target/reports/frozen-finite-sequence-replay";
    static final String LINEAR_RECURRENCE_REPLAY =
        "regelsuche-release/target/reports/frozen-linear-recurrence-replay";
    static final String RATIONAL_ASSUMPTION_REPLAY =
        "regelsuche-release/target/reports/frozen-rational-assumption-replay";
    private static final String FINITE_SEQUENCE_CORPUS =
        "research/benchmarks/candidate-independent";
    private static final List<String> FROZEN_ADAPTER_INPUTS = List.of(
        FINITE_SEQUENCE_CORPUS + "/benchmark-source.json",
        FINITE_SEQUENCE_CORPUS + "/case-corpus.json",
        FINITE_SEQUENCE_CORPUS + "/finite-sequence-candidate-forms.json",
        FINITE_SEQUENCE_CORPUS + "/corpus-freeze-receipt.json",
        "docs/schemas/regelsuche-candidate-independent-finite-sequence-adapter-run-v1.schema.json",
        "scripts/verify-candidate-independent-finite-sequence-adapter.py",
        "scripts/verify-candidate-independent-finite-sequence-budget.py",
        "docs/schemas/regelsuche-candidate-independent-linear-recurrence-adapter-run-v1.schema.json",
        "scripts/verify-candidate-independent-linear-recurrence-adapter.py",
        FINITE_SEQUENCE_CORPUS + "/rational-assumption-primitives.json",
        "docs/schemas/regelsuche-candidate-independent-rational-assumption-adapter-run-v1.schema.json",
        "scripts/verify-candidate-independent-rational-assumption-adapter.py",
        "scripts/run-candidate-independent-rational-assumption-verifier.py");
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
        Map<String, String> finiteSequence = finiteSequenceSnapshot(root, reactorStart);
        inputs.putAll(finiteSequence);
        Map<String, String> linearRecurrence = linearRecurrenceSnapshot(root, reactorStart);
        inputs.putAll(linearRecurrence);
        Map<String, String> rationalAssumption = rationalAssumptionSnapshot(root, reactorStart);
        inputs.putAll(rationalAssumption);
        // Frozen source inputs are not newly generated products. Bind their
        // exact bytes without requiring a current-reactor modification time.
        for (String relative : FROZEN_ADAPTER_INPUTS) {
            if (!Files.isRegularFile(root.resolve(relative), LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Missing frozen adapter input: " + relative);
            }
            inputs.putAll(freshSnapshot(root, Path.of(relative), Instant.EPOCH));
        }
        Path domain = reports.resolve("domain-generic-qualification");
        Path domainRepeat = reports.resolve("domain-generic-qualification-repeat");
        prepareDomainReplay(root, domain, domainRepeat, reactorStart, inputs);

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
            for (String relative : FROZEN_ADAPTER_INPUTS) {
                if (relative.startsWith(FINITE_SEQUENCE_CORPUS + "/")) {
                    copy(worker, root.resolve(relative), "/verification/" + relative);
                }
            }
            for (String relative : finiteSequence.keySet()) {
                copy(worker, root.resolve(relative), "/verification/" + relative);
            }
            for (String relative : linearRecurrence.keySet()) {
                copy(worker, root.resolve(relative), "/verification/" + relative);
            }
            for (String relative : rationalAssumption.keySet()) {
                copy(worker, root.resolve(relative), "/verification/" + relative);
            }
            copy(worker, domain, "/verification/regelsuche-release/build/reports/domain-generic-qualification");
            copy(worker, domainRepeat, "/verification/domain-generic-qualification-repeat");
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
            verifyFiniteSequenceReplay(worker, reports, commands, finiteSequence);
            verifyLinearRecurrenceReplay(worker, reports, commands, linearRecurrence);
            verifyRationalAssumptionReplay(worker, reports, commands, rationalAssumption);
            for (String script : List.of("verify-domain-lifecycle-handoff.py", "verify-domain-generic-qualification.py",
                    "verify-plugin-artifact-index-evidence.py", "verify-plugin-artifact-trust-evidence.py",
                    "verify-plugin-trust-store-revision-evidence.py", "test-workbench-certificate-api.py",
                    "test-jmh-precision-study-v1.py", "test-jmh-precision-study-v2.py", "test-jmh-jar-identity-v2.py",
                    "test-maven-reproduction-source.py")) {
                command(worker, reports, commands, script, "python", "-B", "scripts/" + script);
            }
            command(worker, reports, commands, "domain-generic-qualification-repeat",
                "python", "-B", "scripts/verify-domain-generic-qualification.py",
                "--evidence-root", "domain-generic-qualification-repeat");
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

    private static void prepareDomainReplay(Path root, Path first, Path second, Instant start,
            Map<String, String> inputs) throws Exception {
        for (Path output : List.of(first, second)) {
            MavenDomainQualificationReplay.generate(DomainGenericQualificationMain.class, output,
                output.resolveSibling(output.getFileName() + ".generation.log"), Duration.ofMinutes(10));
            var runner = new DomainGenericQualificationRunner();
            assertTrue(runner.verifyRetained(output).domainGenericClaimAuthorized());
            runner.verifyRetainedProduct(output);
            inputs.putAll(freshSnapshot(root, root.relativize(output), start));
        }
        MavenDomainQualificationReplay.requireIdentical(first, second);
    }

    static Map<String, String> finiteSequenceSnapshot(Path root, Instant start) throws Exception {
        return pairedReplaySnapshot(root, FINITE_SEQUENCE_REPLAY, start);
    }

    static Map<String, String> linearRecurrenceSnapshot(Path root, Instant start) throws Exception {
        return pairedReplaySnapshot(root, LINEAR_RECURRENCE_REPLAY, start);
    }

    static Map<String, String> rationalAssumptionSnapshot(Path root, Instant start) throws Exception {
        return pairedReplaySnapshot(root, RATIONAL_ASSUMPTION_REPLAY, start);
    }

    private static Map<String, String> pairedReplaySnapshot(Path root, String replay, Instant start) throws Exception {
        Map<String, String> snapshot = freshSnapshot(root, Path.of(replay), start);
        String first = replay + "/first/run.json";
        String second = replay + "/second/run.json";
        if (!snapshot.keySet().equals(Set.of(first, second))) {
            throw new IOException("Expected exactly the two current replay files: " + replay);
        }
        if (Files.isSameFile(root.resolve(first), root.resolve(second))) {
            throw new IOException("Current replay files share a physical file: " + replay);
        }
        if (!snapshot.get(first).equals(snapshot.get(second))) {
            throw new IOException("Current replay files differ: " + replay);
        }
        return snapshot;
    }

    private static void verifyFiniteSequenceReplay(GenericContainer<?> worker, Path reports,
            List<Map<String, Object>> commands, Map<String, String> snapshot) throws Exception {
        String first = FINITE_SEQUENCE_REPLAY + "/first/run.json";
        String second = FINITE_SEQUENCE_REPLAY + "/second/run.json";
        String adapterOutput = "/tmp/finite-sequence-adapter-verification";
        String budgetOutput = "/tmp/finite-sequence-budget-verification";
        command(worker, reports, commands, "finite-sequence-adapter-verification", "python", "-B",
            "scripts/verify-candidate-independent-finite-sequence-adapter.py",
            "--repository-root", ".", "--first", first, "--second", second,
            "--report-directory", adapterOutput);
        command(worker, reports, commands, "finite-sequence-budget-verification", "python", "-B",
            "scripts/verify-candidate-independent-finite-sequence-budget.py",
            "--source", FINITE_SEQUENCE_CORPUS + "/benchmark-source.json",
            "--corpus", FINITE_SEQUENCE_CORPUS + "/case-corpus.json",
            "--freeze-receipt", FINITE_SEQUENCE_CORPUS + "/corpus-freeze-receipt.json",
            "--first", first, "--second", second, "--report-directory", budgetOutput);
        Path adapterReport = reports.resolve("finite-sequence-adapter-verification.json");
        Path budgetReport = reports.resolve("finite-sequence-budget-verification.json");
        worker.copyFileFromContainer(adapterOutput + "/verification.json", adapterReport.toString());
        worker.copyFileFromContainer(budgetOutput + "/verification.json", budgetReport.toString());
        var json = new ObjectMapper();
        var adapter = json.readTree(adapterReport.toFile());
        var budget = json.readTree(budgetReport.toFile());
        assertEquals("regelsuche.candidate-independent-finite-sequence-adapter-verification/v1",
            adapter.required("schema").asText());
        assertEquals("VERIFIED_PARTIAL_FINITE_SEQUENCE_ADAPTER", adapter.required("status").asText());
        assertEquals("sha256:" + snapshot.get(first), adapter.required("runFileSha256").asText());
        assertEquals("ADAPTER_REQUIRED", adapter.required("recurrenceAdapterStatus").asText());
        assertEquals(4, adapter.required("campaignsVerified").asInt());
        assertEquals(24, adapter.required("evaluationsVerified").asInt());
        var controls = adapter.required("negativeCases");
        var expected = List.of("heldout-formation-leakage", "missing-evaluation-row",
            "premature-completion", "removed-recurrence-blocker", "hidden-refutation");
        assertTrue(controls.isArray());
        assertEquals(expected.size(), controls.size());
        for (int i = 0; i < expected.size(); i++) {
            assertTrue(controls.get(i).asText().startsWith(expected.get(i) + ": "));
        }
        assertEquals("regelsuche.candidate-independent-finite-sequence-budget-verification/v1",
            budget.required("schema").asText());
        assertEquals("VERIFIED_FROZEN_RESOURCE_BOUNDARY", budget.required("status").asText());
        assertEquals(adapter.required("runContentHash").asText(), budget.required("adapterRunContentHash").asText());
        assertEquals("FORMATION_LOCAL_CEILINGS_PLUS_OBSERVED_EVALUATION_USAGE",
            budget.required("resourceAccountingPolicy").asText());
        assertEquals(4, budget.required("campaignsVerified").asInt());
        assertEquals(24, budget.required("evaluationsVerified").asInt());
        assertTrue(budget.required("budgetExceeded").isBoolean() && !budget.required("budgetExceeded").asBoolean());
        assertTrue(adapter.required("publicationAuthorized").isBoolean() && !adapter.required("publicationAuthorized").asBoolean());
        assertTrue(budget.required("publicationAuthorized").isBoolean() && !budget.required("publicationAuthorized").asBoolean());
    }

    private static void verifyLinearRecurrenceReplay(GenericContainer<?> worker, Path reports,
            List<Map<String, Object>> commands, Map<String, String> snapshot) throws Exception {
        String first = LINEAR_RECURRENCE_REPLAY + "/first/run.json";
        String second = LINEAR_RECURRENCE_REPLAY + "/second/run.json";
        String output = "/tmp/linear-recurrence-adapter-verification";
        command(worker, reports, commands, "linear-recurrence-adapter-verification", "python", "-B",
            "scripts/verify-candidate-independent-linear-recurrence-adapter.py",
            "--repository-root", ".", "--first", first, "--second", second,
            "--report-directory", output);
        Path report = reports.resolve("linear-recurrence-adapter-verification.json");
        worker.copyFileFromContainer(output + "/verification.json", report.toString());
        var evidence = new ObjectMapper().readTree(report.toFile());
        assertEquals("regelsuche.candidate-independent-linear-recurrence-adapter-verification/v1",
            evidence.required("schema").asText());
        assertEquals("VERIFIED_LINEAR_RECURRENCE_ADAPTER", evidence.required("status").asText());
        assertEquals("sha256:" + snapshot.get(first), evidence.required("runFileSha256").asText());
        assertEquals(4, evidence.required("campaignsVerified").asInt());
        assertEquals(24, evidence.required("evaluationsVerified").asInt());
        assertEquals(16, evidence.required("confirmedLinearRecurrenceEvaluations").asInt());
        assertEquals(4, evidence.required("refutedLinearRecurrenceEvaluations").asInt());
        assertEquals(4, evidence.required("inconclusiveLinearRecurrenceEvaluations").asInt());
        assertEquals("ADAPTER_REQUIRED", evidence.required("frozenImplementationStatus").asText());
        assertEquals("AVAILABLE_AFTER_FREEZE", evidence.required("runtimeImplementationStatus").asText());
        assertEquals("PYTHON_FRACTIONS_GAUSSIAN_ELIMINATION", evidence.required("independentArithmetic").asText());
        assertEquals("NOT_EVALUATED", evidence.required("formalProofStatus").asText());
        assertEquals("NOT_EVALUATED", evidence.required("externalNoveltyStatus").asText());
        for (String field : List.of("uniqueInfiniteContinuationClaimAuthorized", "publicationAuthorized")) {
            assertTrue(evidence.required(field).isBoolean() && !evidence.required(field).asBoolean());
        }
        var controls = evidence.required("negativeCases");
        var expected = List.of("heldout-formation-leakage", "missing-evaluation-row",
            "rewritten-frozen-status", "hidden-refutation", "premature-publication");
        assertTrue(controls.isArray());
        assertEquals(expected.size(), controls.size());
        for (int i = 0; i < expected.size(); i++) {
            assertTrue(controls.get(i).asText().startsWith(expected.get(i) + ": "));
        }
    }

    private static void verifyRationalAssumptionReplay(GenericContainer<?> worker, Path reports,
            List<Map<String, Object>> commands, Map<String, String> snapshot) throws Exception {
        String first = RATIONAL_ASSUMPTION_REPLAY + "/first/run.json";
        String second = RATIONAL_ASSUMPTION_REPLAY + "/second/run.json";
        String output = "/tmp/rational-assumption-adapter-verification";
        command(worker, reports, commands, "rational-assumption-adapter-verification", "python", "-B",
            "scripts/run-candidate-independent-rational-assumption-verifier.py",
            "--repository-root", ".", "--first", first, "--second", second,
            "--report-directory", output);
        Path report = reports.resolve("rational-assumption-adapter-verification.json");
        worker.copyFileFromContainer(output + "/verification.json", report.toString());
        var evidence = new ObjectMapper().readTree(report.toFile());
        assertEquals("regelsuche.candidate-independent-rational-assumption-adapter-verification/v1",
            evidence.required("schema").asText());
        assertEquals("VERIFIED_RATIONAL_ASSUMPTION_ADAPTER_FRONTIER", evidence.required("status").asText());
        assertEquals("sha256:" + snapshot.get(first), evidence.required("runFileSha256").asText());
        assertEquals(4, evidence.required("campaignsVerified").asInt());
        assertEquals(48, evidence.required("taskEvaluationsVerified").asInt());
        assertEquals(24, evidence.required("reachedAndConfirmedTaskEvaluations").asInt());
        assertEquals(24, evidence.required("noResultTaskEvaluations").asInt());
        assertEquals(0, evidence.required("budgetExhaustedTaskEvaluations").asInt());
        assertEquals(0, evidence.required("correctnessRegressions").asInt());
        assertEquals("TRAIN_ONLY", evidence.required("formationVisibility").asText());
        assertEquals("EVALUATION_ONLY", evidence.required("heldOutTargetAccess").asText());
        assertEquals("NOT_EVALUATED", evidence.required("formalProofStatus").asText());
        assertEquals("NOT_EVALUATED", evidence.required("externalNoveltyStatus").asText());
        assertTrue(evidence.required("publicationAuthorized").isBoolean()
            && !evidence.required("publicationAuthorized").asBoolean());
        var controls = evidence.required("negativeCases");
        var expected = List.of("heldout-formation-leakage", "hidden-no-result-as-success",
            "undeclared-path-rule", "missing-task-row", "resource-imbalance", "publication-overclaim");
        assertTrue(controls.isArray());
        assertEquals(expected.size(), controls.size());
        for (int i = 0; i < expected.size(); i++) {
            assertTrue(controls.get(i).asText().startsWith(expected.get(i) + ": "));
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
