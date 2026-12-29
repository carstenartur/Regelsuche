package de.regelsuche.build;

import static de.regelsuche.build.ReleaseCiQualification.JSON;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Proves that reuse cannot turn an old, partial, unrelated or failed CI run into release authority. */
class MavenReleaseCiQualificationTest {
    private static final String OPTIMIZATION_SDK = "Independent optimization SDK reproducibility";
    @TempDir Path temp;

    @Test
    @EnabledIfSystemProperty(named = "regelsuche.releaseCi.qualify", matches = "true")
    void qualifyConfiguredMain() throws Exception {
        ReleaseCiGitHub.qualify(MavenPomTestSupport.repositoryRoot(), System.getProperty("regelsuche.releaseCi.sourceRevision"));
    }

    @Test
    void currentWorkflowRequiresTheCompleteAuthorityInventory() throws Exception {
        ReleaseCiQualification.workflow(Files.readAllBytes(
            MavenPomTestSupport.repositoryRoot().resolve(ReleaseCiQualification.WORKFLOW)));
    }

    @Test
    void researchCheckAloneCannotQualifyAProductRelease() throws Exception {
        var fixture = new Fixture(temp);
        byte[] current = Files.readAllBytes(MavenPomTestSupport.repositoryRoot().resolve(ReleaseCiQualification.WORKFLOW));
        fixture.tracked.put(ReleaseCiQualification.WORKFLOW, current);
        fixture.files.put(ReleaseCiQualification.WORKFLOW, current);
        fixture.archive();
        assertThrows(IllegalArgumentException.class, fixture::verify);
        fixture.existingJob(ReleaseCiQualification.FINAL_JOB).put("name", "Full product verification");
        fixture.job(ReleaseCiQualification.FINAL_JOB);
        assertEquals(18, fixture.verify().required("requiredJobs").size());
        fixture.existingJob("Full product verification").put("conclusion", "skipped");
        assertThrows(IllegalArgumentException.class, fixture::verify);
    }

    @Test
    void acceptsOnlyTheBoundCompleteSuccessfulExecution() throws Exception {
        var fixture = new Fixture(temp);
        var receipt = fixture.verify();
        assertEquals("authenticated-main-ci", receipt.required("mode").textValue());
        assertEquals(Fixture.SHA, receipt.required("sourceRevision").textValue());
        assertEquals(Fixture.TREE, receipt.required("sourceTree").textValue());
        assertEquals(17, receipt.required("requiredJobs").size());
        assertTrue(receipt.required("requiredJobs").valueStream()
            .anyMatch(job -> OPTIMIZATION_SDK.equals(job.required("name").textValue())));
        assertEquals(fixture.artifact.required("digest"), receipt.required("artifactSha256"));
    }

    @Test
    void acceptsLatestAttemptWithCarriedSourceJobsAndFreshFinalEvidence() throws Exception {
        var fixture = new Fixture(temp);
        var originalMaven = fixture.existingJob("Complete Maven product and Docker authority").deepCopy();
        fixture.retry();
        var carriedMaven = fixture.existingJob("Complete Maven product and Docker authority");
        assertTrue(carriedMaven.required("id").longValue() != originalMaven.required("id").longValue());
        assertEquals(originalMaven.required("started_at"), carriedMaven.required("started_at"));
        assertEquals(originalMaven.required("completed_at"), carriedMaven.required("completed_at"));
        assertEquals(2, carriedMaven.required("run_attempt").intValue());
        var receipt = fixture.verify();
        assertEquals(2, receipt.required("runAttempt").intValue());
        assertEquals("2026-12-01T11:00:00Z", receipt.required("runStartedAt").textValue());
        assertEquals(201, receipt.required("artifactId").longValue());
        assertEquals(17, receipt.required("requiredJobs").size());
    }

    @ParameterizedTest(name = "optimization SDK: {0}")
    @ValueSource(strings = {"missing", "failure", "skipped", "cancelled"})
    void rejectsAnUnqualifiedOptimizationSdkAuthority(String outcome) throws Exception {
        var fixture = new Fixture(temp);
        var sdk = fixture.existingJob(OPTIMIZATION_SDK);
        if (outcome.equals("missing")) {
            for (int i = 0; i < fixture.jobs.size(); i++) {
                if (fixture.jobs.get(i) == sdk) { fixture.jobs.remove(i); break; }
            }
        } else {
            sdk.put("conclusion", outcome);
        }
        assertThrows(IllegalArgumentException.class, fixture::verify, outcome);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRetryMetadata")
    void rejectsUnboundCarryoverOrStaleFinalEvidence(String label, Consumer<Fixture> change) throws Exception {
        var fixture = new Fixture(temp);
        fixture.retry();
        change.accept(fixture);
        assertThrows(IllegalArgumentException.class, fixture::verify, label);
    }

    static Stream<Arguments> invalidRetryMetadata() {
        Map<String, Consumer<Fixture>> cases = new LinkedHashMap<>();
        cases.put("creation after attempt start", f -> f.run.put("created_at", "2026-12-01T11:00:01Z"));
        cases.put("completion before attempt start", f -> f.run.put("updated_at", "2026-12-01T10:59:59Z"));
        cases.put("source job before original run", f -> ((ObjectNode) f.jobs.get(0)).put("started_at", "2026-12-01T09:59:59Z"));
        cases.put("carried job from another run", f -> ((ObjectNode) f.jobs.get(0)).put("run_id", 101));
        cases.put("carried job from earlier attempt", f -> ((ObjectNode) f.jobs.get(0)).put("run_attempt", 1));
        cases.put("carried job from another head", f -> ((ObjectNode) f.jobs.get(0)).put("head_sha", "b".repeat(40)));
        cases.put("carried job from another branch", f -> ((ObjectNode) f.jobs.get(0)).put("head_branch", "release/request"));
        cases.put("old final job", f -> {
            var last = f.existingJob(ReleaseCiQualification.FINAL_JOB)
                .put("started_at", "2026-12-01T10:25:00Z").put("completed_at", "2026-12-01T10:30:00Z");
            last.required("steps").forEach(step -> ((ObjectNode) step)
                .put("started_at", "2026-12-01T10:26:00Z").put("completed_at", "2026-12-01T10:26:30Z"));
            f.artifact.put("created_at", "2026-12-01T10:27:00Z").put("updated_at", "2026-12-01T10:27:30Z");
        });
        cases.put("old final step", f -> ((ObjectNode) f.existingJob(ReleaseCiQualification.FINAL_JOB).required("steps").get(1))
            .put("started_at", "2026-12-01T10:20:00Z").put("completed_at", "2026-12-01T10:20:30Z"));
        cases.put("final step after final job", f -> ((ObjectNode) f.existingJob(ReleaseCiQualification.FINAL_JOB).required("steps").get(1))
            .put("completed_at", "2026-12-01T11:25:01Z"));
        cases.put("final step ends before it starts", f -> ((ObjectNode) f.existingJob(ReleaseCiQualification.FINAL_JOB).required("steps").get(1))
            .put("completed_at", "2026-12-01T11:21:59Z"));
        cases.put("old final artifact", f -> f.artifact
            .put("created_at", "2026-12-01T10:20:00Z").put("updated_at", "2026-12-01T10:20:30Z"));
        return cases.entrySet().stream().map(entry -> Arguments.of(entry.getKey(), entry.getValue()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidMetadata")
    void rejectsUnqualifiedExecutionMetadata(String label, Consumer<Fixture> change) throws Exception {
        var fixture = new Fixture(temp);
        change.accept(fixture);
        assertThrows(IllegalArgumentException.class, fixture::verify, label);
    }

    static Stream<Arguments> invalidMetadata() {
        Map<String, Consumer<Fixture>> cases = new LinkedHashMap<>();
        cases.put("stale head", f -> f.run.put("head_sha", "b".repeat(40)));
        cases.put("different tree", f -> ((ObjectNode) f.run.required("head_commit")).put("tree_id", "b".repeat(40)));
        cases.put("foreign workflow", f -> f.run.put("workflow_id", 999));
        cases.put("foreign workflow path", f -> f.run.put("path", ".github/workflows/other.yml"));
        cases.put("disabled workflow", f -> f.workflow.put("state", "disabled_manually"));
        cases.put("pull request", f -> f.run.put("event", "pull_request"));
        cases.put("other branch", f -> f.run.put("head_branch", "release/request"));
        cases.put("fork", f -> ((ObjectNode) f.run.required("head_repository")).put("fork", true));
        cases.put("foreign repository", f -> ((ObjectNode) f.run.required("repository")).put("id", 999));
        cases.put("incomplete run", f -> f.run.put("status", "in_progress"));
        cases.put("cancelled run", f -> f.run.put("conclusion", "cancelled"));
        cases.put("failed run", f -> f.run.put("conclusion", "failure"));
        cases.put("missing authority", f -> f.jobs.remove(0));
        cases.put("skipped authority", f -> ((ObjectNode) f.jobs.get(0)).put("conclusion", "skipped"));
        cases.put("failed authority", f -> ((ObjectNode) f.jobs.get(0)).put("conclusion", "failure"));
        cases.put("incomplete authority", f -> ((ObjectNode) f.jobs.get(0)).put("status", "queued"));
        cases.put("job from an earlier attempt", f -> ((ObjectNode) f.jobs.get(0)).put("run_attempt", 2));
        cases.put("duplicate authority", f -> f.jobs.add(f.jobs.get(0).deepCopy()));
        cases.put("skipped collection", f -> ((ObjectNode) f.existingJob(ReleaseCiQualification.FINAL_JOB).required("steps").get(1)).put("conclusion", "skipped"));
        cases.put("expired artifact", f -> f.artifact.put("expired", true));
        cases.put("foreign artifact", f -> ((ObjectNode) f.artifact.required("workflow_run")).put("id", 999));
        cases.put("artifact from an earlier attempt", f -> f.artifact.put("created_at", "2026-12-01T09:00:00Z"));
        cases.put("missing authenticated digest", f -> f.artifact.remove("digest"));
        cases.put("changed artifact bytes", f -> f.artifact.put("digest", "sha256:" + "0".repeat(64)));
        return cases.entrySet().stream().map(entry -> Arguments.of(entry.getKey(), entry.getValue()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidEvidence")
    void rejectsIncompleteOrUnboundEvidence(String label, Consumer<Fixture> change) throws Exception {
        var fixture = new Fixture(temp);
        change.accept(fixture);
        fixture.archive(); // Authenticated bytes still need a valid source and native result binding.
        assertThrows(IllegalArgumentException.class, fixture::verify, label);
    }

    static Stream<Arguments> invalidEvidence() {
        Map<String, Consumer<Fixture>> cases = new LinkedHashMap<>();
        cases.put("incomplete collection", f -> f.index.put("completeness", "INCOMPLETE"));
        cases.put("dirty source", f -> ((ObjectNode) f.index.required("checkout")).put("trackedChangesPresent", true));
        cases.put("old collection", f -> ((ObjectNode) f.index.required("checkout")).put("revision", "b".repeat(40)));
        cases.put("missing section", f -> ((ObjectNode) f.index.required("sections")).remove("coverage"));
        cases.put("unavailable section", f -> ((ObjectNode) f.index.at("/sections/coverage")).put("availability", "UNAVAILABLE"));
        cases.put("missing native outcome", f -> ((ArrayNode) f.index.at("/sections/coverage/outcomes")).removeAll());
        cases.put("failed native gate", f -> {
            f.files.put(Fixture.REPORT, "{\"schema\":\"coverage/v1\",\"status\":\"FAILED\"}".getBytes(StandardCharsets.UTF_8));
            ((ObjectNode) f.index.at("/sections/coverage/outcomes/0")).put("value", "FAILED");
        });
        cases.put("altered retained authority", f -> f.files.put(ReleaseCiQualification.WORKFLOW, "jobs: {}".getBytes(StandardCharsets.UTF_8)));
        cases.put("missing required report", f -> f.files.remove(Fixture.REPORT));
        return cases.entrySet().stream().map(entry -> Arguments.of(entry.getKey(), entry.getValue()));
    }

    @Test
    void rejectsAFileHashThatDoesNotMatchTheRetainedBytes() throws Exception {
        var fixture = new Fixture(temp);
        fixture.hashOverride = "sha256:" + "0".repeat(64);
        fixture.archive();
        assertThrows(IllegalArgumentException.class, fixture::verify);
    }

    @Test
    void neverChoosesAnOlderSuccessInsteadOfTheLatestExecution() throws Exception {
        var fixture = new Fixture(temp);
        var newest = fixture.run.deepCopy().put("id", 101).put("conclusion", "failure");
        assertEquals(newest, ReleaseCiGitHub.newest(JSON.createArrayNode().add(fixture.run).add(newest), Fixture.SHA));
        assertThrows(IllegalArgumentException.class,
            () -> ReleaseCiGitHub.newest(JSON.createArrayNode().add(fixture.run), "b".repeat(40)));
    }

    @Test
    void rejectsChangesToTheSourceAuthorityInventory() throws Exception {
        var fixture = new Fixture(temp);
        String workflow = new String(fixture.tracked.get(ReleaseCiQualification.WORKFLOW), StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> ReleaseCiQualification.workflow(
            workflow.replace("  preflight-contracts:\n", "  removed-contracts:\n").getBytes(StandardCharsets.UTF_8)));
        assertTrue(workflow.contains("Complete Maven product and Docker authority"));
    }

    private static final class Fixture {
        static final String SHA = "a".repeat(40), TREE = "c".repeat(40);
        static final String REPORT = "build/reports/quality/coverage-report.json";
        final ReleaseCiQualification.Source source = new ReleaseCiQualification.Source("carstenartur/Regelsuche", 42, SHA, TREE);
        final ObjectNode workflow = JSON.createObjectNode().put("id", 10).put("path", ReleaseCiQualification.WORKFLOW).put("state", "active");
        final ObjectNode run = JSON.createObjectNode().put("id", 100).put("workflow_id", 10).put("path", ReleaseCiQualification.WORKFLOW)
            .put("event", "push").put("head_branch", "main").put("head_sha", SHA).put("status", "completed").put("conclusion", "success")
            .put("run_attempt", 1).put("created_at", "2026-12-01T10:00:00Z")
            .put("run_started_at", "2026-12-01T10:00:00Z").put("updated_at", "2026-12-01T10:30:00Z");
        final ArrayNode jobs = JSON.createArrayNode();
        final ObjectNode artifact = JSON.createObjectNode().put("id", 200).put("name", "quality-acceptance-evidence").put("expired", false)
            .put("created_at", "2026-12-01T10:20:00Z").put("updated_at", "2026-12-01T10:20:00Z").put("expires_at", "2027-01-01T00:00:00Z");
        final ObjectNode index = JSON.createObjectNode().put("schema", "regelsuche.quality.acceptance-evidence-index/v1").put("completeness", "COMPLETE");
        final Map<String, byte[]> tracked = new LinkedHashMap<>(), files = new LinkedHashMap<>();
        final Path zip;
        String hashOverride;

        Fixture(Path directory) throws Exception {
            zip = directory.resolve("acceptance.zip");
            var repo = JSON.createObjectNode().put("id", 42).put("full_name", source.repository()).put("fork", false);
            run.set("repository", repo.deepCopy()); run.set("head_repository", repo.deepCopy()); run.putArray("pull_requests");
            run.putObject("head_commit").put("id", SHA).put("tree_id", TREE);
            StringBuilder yaml = new StringBuilder("jobs:\n  verification:\n    name: Checkout-local ciCheck\n    needs:\n");
            ReleaseCiQualification.AUTHORITIES.keySet().stream().sorted().forEach(id -> yaml.append("      - ").append(id).append('\n'));
            ReleaseCiQualification.AUTHORITIES.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                yaml.append("  ").append(entry.getKey()).append(":\n    name: ").append(entry.getValue()).append('\n');
                job(entry.getValue());
            });
            var last = job(ReleaseCiQualification.FINAL_JOB);
            var steps = last.putArray("steps");
            for (String name : List.of("Verify complete Maven coverage and render standard JaCoCo pages",
                    "Collect complete checkout-owned quality acceptance evidence", "Retain quality acceptance index and bound source files",
                    "Record complete verification authority")) steps.addObject().put("name", name).put("status", "completed").put("conclusion", "success")
                .put("started_at", "2026-12-01T10:20:00Z").put("completed_at", "2026-12-01T10:20:00Z");
            artifact.putObject("workflow_run").put("id", 100).put("repository_id", 42).put("head_repository_id", 42).put("head_sha", SHA).put("head_branch", "main");
            tracked.put(ReleaseCiQualification.WORKFLOW, yaml.toString().getBytes(StandardCharsets.UTF_8));
            var plan = JSON.createObjectNode();
            var coverage = plan.putObject("sections").putObject("coverage");
            coverage.putArray("policyFiles"); coverage.putArray("supportFiles").add(ReleaseCiQualification.WORKFLOW).add(ReleaseCiQualification.RETENTION);
            plan.putObject("reports").putArray("coverage").addArray().add(REPORT).add("coverage/v1").add("status").addArray();
            tracked.put(ReleaseCiQualification.RETENTION, JSON.writeValueAsBytes(plan));
            files.putAll(tracked);
            files.put(REPORT, "{\"schema\":\"coverage/v1\",\"status\":\"PASSED\"}".getBytes(StandardCharsets.UTF_8));
            index.putObject("checkout").put("revision", SHA).put("tree", TREE).put("trackedChangesPresent", false);
            index.putArray("problems");
            var section = index.putObject("sections").putObject("coverage").put("availability", "RETAINED");
            section.putArray("outcomes").addObject().put("sourcePath", REPORT).put("field", "status").put("value", "PASSED");
            archive();
        }

        ObjectNode job(String name) {
            var job = jobs.addObject().put("id", 1000 + jobs.size()).put("run_id", 100).put("run_attempt", 1).put("name", name)
                .put("head_sha", SHA).put("head_branch", "main").put("status", "completed").put("conclusion", "success")
                .put("started_at", "2026-12-01T10:05:00Z").put("completed_at", "2026-12-01T10:25:00Z");
            return job;
        }

        ObjectNode existingJob(String name) {
            return (ObjectNode) jobs.valueStream().filter(job -> name.equals(job.required("name").textValue()))
                .findFirst().orElseThrow();
        }

        void retry() {
            run.put("run_attempt", 2).put("run_started_at", "2026-12-01T11:00:00Z").put("updated_at", "2026-12-01T11:30:00Z");
            jobs.forEach(job -> ((ObjectNode) job).put("id", job.required("id").longValue() + 10000).put("run_attempt", 2));
            existingJob("Isolated JMH authority")
                .put("started_at", "2026-12-01T11:01:00Z").put("completed_at", "2026-12-01T11:20:00Z");
            var last = existingJob(ReleaseCiQualification.FINAL_JOB)
                .put("started_at", "2026-12-01T11:21:00Z").put("completed_at", "2026-12-01T11:25:00Z");
            var steps = last.required("steps");
            for (int i = 0; i < steps.size(); i++) {
                ((ObjectNode) steps.get(i)).put("started_at", "2026-12-01T11:" + (21 + i) + ":00Z")
                    .put("completed_at", "2026-12-01T11:" + (21 + i) + ":30Z");
            }
            artifact.put("id", 201).put("created_at", "2026-12-01T11:23:00Z").put("updated_at", "2026-12-01T11:23:30Z");
        }

        void archive() throws Exception {
            var inventory = index.putArray("files");
            files.forEach((path, bytes) -> inventory.addObject().put("sourcePath", path).put("path", "files/" + path).put("bytes", bytes.length)
                .put("sha256", hashOverride == null ? ReleaseCiQualification.hash(bytes) : hashOverride));
            try (var output = new ZipOutputStream(Files.newOutputStream(zip))) {
                output.putNextEntry(new ZipEntry("index.json")); output.write(JSON.writeValueAsBytes(index)); output.closeEntry();
                for (var entry : files.entrySet()) {
                    output.putNextEntry(new ZipEntry("files/" + entry.getKey())); output.write(entry.getValue()); output.closeEntry();
                }
            }
            artifact.put("size_in_bytes", Files.size(zip)).put("digest", ReleaseCiQualification.hash(Files.readAllBytes(zip)));
        }

        ObjectNode verify() throws Exception {
            return ReleaseCiQualification.verify(source, workflow, run, jobs, artifact, zip, tracked::get, Instant.parse("2026-12-12T12:00:00Z"));
        }
    }
}
