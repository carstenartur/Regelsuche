package de.regelsuche.build;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;

/** Consumes authenticated CI execution and source-bound evidence, never a cached test verdict. */
final class ReleaseCiQualification {
    static final ObjectMapper JSON = JsonMapper.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    static final String WORKFLOW = ".github/workflows/gradle.yml";
    static final String RETENTION = "regelsuche-release/src/main/resources/quality-collection/retention-map.json";
    private static final String PRODUCT_JOB = "Full product verification";
    static final String FINAL_JOB = "Checkout-local ciCheck";
    static final Map<String, String> AUTHORITIES = Map.ofEntries(
        Map.entry("preflight-contracts", "Fast build and workflow contracts"),
        Map.entry("jmh-verification", "Isolated JMH authority"),
        Map.entry("sympy-runtime-verification", "Isolated SymPy runtime authority"),
        Map.entry("maven-product-verification", "Complete Maven product and Docker authority"),
        Map.entry("optimization-sdk-distribution", "Independent optimization SDK reproducibility"),
        Map.entry("maven-git-free-verification", "Complete Git-free Maven lifecycle"),
        Map.entry("typed-external-polynomial-comparison", "Typed source-only learning comparison"),
        Map.entry("checked-proofs", "Checked Lean and SMT proof authority"),
        Map.entry("native-scalar-reproduction", "Independent clean and pinned scalar reproduction"),
        Map.entry("maven-polynomial-qualification", "Maven pinned polynomial pilot"),
        Map.entry("maven-native-polynomial-study", "Maven pinned native polynomial study"),
        Map.entry("maven-typed-polynomial-study", "Maven pinned typed polynomial study"),
        Map.entry("maven-schema-polynomial-study", "Maven pinned checked-schema polynomial study"),
        Map.entry("maven-student-sdk-archive-qualification", "Fresh Maven Student SDK archive qualification"),
        Map.entry("released-software-examples", "Three workflows using released Maven artifacts"),
        Map.entry("silverbox-scorer-qualification", "Frozen Silverbox scorer regression"));

    record Source(String repository, long repositoryId, String revision, String tree) {
        Source {
            require(repository.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+") && repositoryId > 0
                && revision.matches("[0-9a-f]{40}") && tree.matches("[0-9a-f]{40}"), "invalid source identity");
        }
    }
    interface TrackedSource { byte[] read(String path) throws IOException; }
    private ReleaseCiQualification() { }

    static void workflow(byte[] bytes) throws IOException {
        var jobs = new ObjectMapper(new YAMLFactory()).readTree(bytes).required("jobs");
        var needs = jobs.required("verification").required("needs");
        require(needs.isArray(), "CI authority inventory changed");
        Set<String> actual = new HashSet<>();
        for (var item : needs) require(actual.add(item.textValue()), "duplicate CI authority");
        // Release qualification still requires every independent main job.
        if (jobs.has("pr-reactors")) {
            require("github.event_name == 'pull_request' && !startsWith(github.head_ref, 'release/')".equals(text(jobs.required("pr-reactors"), "if"))
                && actual.remove("pr-reactors"), "unexpected PR reactor routing");
        }
        require(actual.equals(AUTHORITIES.keySet()), "CI authority inventory changed");
        var names = new HashMap<>(AUTHORITIES);
        if (jobs.has("required-check")) {
            names.put("required-check", FINAL_JOB);
            names.put("verification", PRODUCT_JOB);
        } else {
            names.put("verification", FINAL_JOB);
        }
        for (var item : names.entrySet()) {
            String name = text(jobs.required(item.getKey()), "name");
            require(name.equals(item.getValue()) || (name.startsWith("${{ github.event_name == 'create' && '")
                && name.endsWith("' || '" + item.getValue() + "' }}")), "CI authority name changed: " + item.getKey());
        }
    }

    static ObjectNode verify(Source source, JsonNode workflow, JsonNode run, JsonNode jobs,
            JsonNode artifact, Path archive, TrackedSource tracked, Instant now) throws IOException {
        byte[] workflowBytes = tracked.read(WORKFLOW);
        require(workflowBytes != null, "missing source workflow");
        workflow(workflowBytes);
        sourceRun(source, workflow, run, now);
        // Older revisions combined the branch-protection check and the evidence producer.
        boolean split = new ObjectMapper(new YAMLFactory()).readTree(workflowBytes)
            .required("jobs").has("required-check");
        Map<String, JsonNode> selected = authorityJobs(source, run, jobs, split);
        JsonNode finalJob = selected.get(split ? PRODUCT_JOB : FINAL_JOB);
        finalSteps(finalJob);
        artifact(source, number(run, "id"), artifact, finalJob, now);
        require(Files.size(archive) == number(artifact, "size_in_bytes"), "artifact size differs");
        try (InputStream input = Files.newInputStream(archive)) {
            require(hash(input).equals(text(artifact, "digest")), "authenticated artifact digest differs");
        }
        String indexDigest = evidence(source, archive, tracked);
        return receipt(source, workflowBytes, run, artifact, indexDigest, selected, now);
    }

    private static void sourceRun(Source source, JsonNode workflow, JsonNode run, Instant now) {
        require(text(workflow, "path").equals(WORKFLOW) && text(workflow, "state").equals("active"), "wrong workflow");
        require(number(run, "workflow_id") == number(workflow, "id") && text(run, "path").equals(WORKFLOW), "foreign workflow run");
        require(text(run, "event").equals("push") && text(run, "head_branch").equals("main"), "only a main push qualifies");
        repository(run.required("repository"), source);
        repository(run.required("head_repository"), source);
        require(run.required("pull_requests").isArray() && run.required("pull_requests").isEmpty(), "PR execution cannot qualify");
        require(text(run, "head_sha").equals(source.revision()) && text(run.required("head_commit"), "id").equals(source.revision())
            && text(run.required("head_commit"), "tree_id").equals(source.tree()), "stale source commit or tree");
        success(run, "CI run");
        Instant created = time(run, "created_at"), started = time(run, "run_started_at"), completed = time(run, "updated_at");
        require(!started.isBefore(created) && !completed.isBefore(started) && !completed.isAfter(now), "invalid CI completion time");
    }

    private static Map<String, JsonNode> authorityJobs(Source source, JsonNode run, JsonNode jobs, boolean split) {
        var requiredNames = new HashSet<>(AUTHORITIES.values());
        requiredNames.add(FINAL_JOB);
        if (split) requiredNames.add(PRODUCT_JOB);
        Map<String, JsonNode> selected = new HashMap<>();
        require(jobs.isArray(), "missing jobs inventory");
        for (var job : jobs) {
            String name = text(job, "name");
            if (!requiredNames.contains(name)) continue;
            require(selected.put(name, job) == null, "duplicate authority job: " + name);
            authorityJob(source, run, job, name);
        }
        require(selected.keySet().equals(requiredNames), "missing required CI authority");
        return selected;
    }

    private static void authorityJob(Source source, JsonNode run, JsonNode job, String name) {
        require(number(job, "run_id") == number(run, "id") && number(job, "run_attempt") == number(run, "run_attempt")
            && text(job, "head_sha").equals(source.revision()) && text(job, "head_branch").equals("main"), "foreign job: " + name);
        success(job, name);
        // GitHub carries successful source jobs into a retry with new IDs and the
        // current attempt, but retains their original execution timestamps.
        String earliest = FINAL_JOB.equals(name) || PRODUCT_JOB.equals(name) ? "run_started_at" : "created_at";
        require(!time(job, "started_at").isBefore(time(run, earliest)) && !time(job, "completed_at").isAfter(time(run, "updated_at"))
            && !time(job, "completed_at").isBefore(time(job, "started_at")), "invalid job time: " + name);
    }

    private static void finalSteps(JsonNode finalJob) {
        require(finalJob.required("steps").isArray(), "missing final authority steps");
        for (String step : List.of("Verify complete Maven coverage and render standard JaCoCo pages",
                "Collect complete checkout-owned quality acceptance evidence", "Retain quality acceptance index and bound source files",
                "Record complete verification authority")) {
            var matches = finalJob.required("steps").valueStream().filter(item -> step.equals(item.path("name").textValue())).toList();
            require(matches.size() == 1, "missing final authority step: " + step);
            var execution = matches.getFirst();
            success(execution, step);
            require(!time(execution, "started_at").isBefore(time(finalJob, "started_at"))
                && !time(execution, "completed_at").isAfter(time(finalJob, "completed_at"))
                && !time(execution, "completed_at").isBefore(time(execution, "started_at")), "invalid final step time: " + step);
        }
    }

    private static ObjectNode receipt(Source source, byte[] workflowBytes, JsonNode run, JsonNode artifact,
            String indexDigest, Map<String, JsonNode> selected, Instant now) {
        var receipt = JSON.createObjectNode().put("schema", "regelsuche.release-ci-qualification/v1")
            .put("mode", "authenticated-main-ci").put("repository", source.repository())
            .put("sourceRevision", source.revision()).put("sourceTree", source.tree())
            .put("workflowPath", WORKFLOW).put("workflowSha256", hash(workflowBytes))
            .put("runId", number(run, "id")).put("runAttempt", number(run, "run_attempt")).put("runCompletedAt", time(run, "updated_at").toString())
            .put("runStartedAt", time(run, "run_started_at").toString())
            .put("artifactId", number(artifact, "id")).put("artifactSha256", text(artifact, "digest"))
            .put("artifactCreatedAt", time(artifact, "created_at").toString()).put("artifactUpdatedAt", time(artifact, "updated_at").toString())
            .put("artifactBytes", number(artifact, "size_in_bytes"))
            .put("indexSha256", indexDigest).put("verifiedAt", now.toString());
        var retained = receipt.putArray("requiredJobs");
        selected.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> retained.addObject()
            .put("name", entry.getKey()).put("id", number(entry.getValue(), "id")).put("conclusion", "success"));
        return receipt;
    }

    private static void repository(JsonNode value, Source source) {
        require(text(value, "full_name").equals(source.repository()) && number(value, "id") == source.repositoryId()
            && value.required("fork").isBoolean() && !value.required("fork").booleanValue(), "foreign or fork repository");
    }

    private static void artifact(Source source, long runId, JsonNode artifact, JsonNode finalJob, Instant now) {
        require(text(artifact, "name").equals("quality-acceptance-evidence")
            && artifact.required("expired").isBoolean() && !artifact.required("expired").booleanValue()
            && time(artifact, "expires_at").isAfter(now), "missing or expired acceptance artifact");
        var origin = artifact.required("workflow_run");
        require(number(origin, "id") == runId && number(origin, "repository_id") == source.repositoryId()
            && number(origin, "head_repository_id") == source.repositoryId()
            && text(origin, "head_sha").equals(source.revision()) && text(origin, "head_branch").equals("main"), "foreign artifact");
        require(text(artifact, "digest").matches("sha256:[0-9a-f]{64}"), "missing authenticated artifact digest");
        require(!time(artifact, "created_at").isBefore(time(finalJob, "started_at"))
            && !time(artifact, "updated_at").isBefore(time(artifact, "created_at"))
            && !time(artifact, "updated_at").isAfter(time(finalJob, "completed_at")), "artifact is from another attempt");
    }

    private static String evidence(Source source, Path archive, TrackedSource tracked) throws IOException {
        try (var zip = new ZipFile(archive.toFile())) {
            Set<String> names = new HashSet<>();
            for (var entry : zip.stream().toList()) require(names.add(entry.getName()), "duplicate archive member");
            byte[] indexBytes = member(zip, "index.json");
            var index = JSON.readTree(indexBytes);
            var plan = JSON.readTree(tracked.read(RETENTION));
            index(source, index, plan);
            Set<String> files = files(index, zip, tracked);
            Set<String> outcomes = outcomes(index, plan, zip, files);
            for (var reports : plan.required("reports"))
                for (var report : reports) report(report, zip, files, outcomes);
            return hash(indexBytes);
        }
    }

    private static void index(Source source, JsonNode index, JsonNode plan) {
        require(text(index, "schema").equals("regelsuche.quality.acceptance-evidence-index/v1")
            && text(index, "completeness").equals("COMPLETE") && index.required("problems").isArray()
            && index.required("problems").isEmpty(), "acceptance collection is incomplete");
        var checkout = index.required("checkout");
        require(text(checkout, "revision").equals(source.revision()) && text(checkout, "tree").equals(source.tree())
            && checkout.required("trackedChangesPresent").isBoolean() && !checkout.required("trackedChangesPresent").booleanValue(),
            "acceptance source differs or is dirty");
        require(index.required("sections").propertyStream().map(Map.Entry::getKey).collect(java.util.stream.Collectors.toSet())
            .equals(plan.required("sections").propertyStream().map(Map.Entry::getKey).collect(java.util.stream.Collectors.toSet())), "acceptance sections differ");
    }

    private static Set<String> files(JsonNode index, ZipFile zip, TrackedSource tracked) throws IOException {
        Set<String> files = new HashSet<>();
        require(index.required("files").isArray() && !index.required("files").isEmpty(), "empty file inventory");
        for (var entry : index.required("files")) {
            String path = text(entry, "sourcePath");
            require(files.add(path), "duplicate evidence path");
            file(entry, path, zip, tracked);
        }
        require(files.contains(WORKFLOW) && files.contains(RETENTION), "source authorities missing");
        return files;
    }

    private static void file(JsonNode entry, String path, ZipFile zip, TrackedSource tracked) throws IOException {
        require(!path.startsWith("/") && !path.contains("\\") && Path.of(path).normalize().toString().equals(path)
            && !path.startsWith("../") && text(entry, "path").equals("files/" + path), "unsafe evidence path");
        byte[] bytes = member(zip, "files/" + path);
        require(entry.required("bytes").isIntegralNumber() && entry.required("bytes").longValue() == bytes.length
            && hash(bytes).equals(text(entry, "sha256")), "retained file binding differs: " + path);
        byte[] original = tracked.read(path);
        require(original == null || java.util.Arrays.equals(original, bytes), "retained source differs: " + path);
    }

    private static Set<String> outcomes(JsonNode index, JsonNode plan, ZipFile zip, Set<String> files) throws IOException {
        Set<String> outcomes = new HashSet<>();
        for (var section : plan.required("sections").properties()) {
            var retained = index.required("sections").required(section.getKey());
            section(section.getKey(), section.getValue(), retained, files);
            for (var outcome : retained.required("outcomes")) outcome(section.getKey(), outcome, zip, files, outcomes);
        }
        return outcomes;
    }

    private static void section(String name, JsonNode plan, JsonNode retained, Set<String> files) {
        require(text(retained, "availability").equals("RETAINED"), "unavailable acceptance section");
        for (String group : List.of("policyFiles", "supportFiles"))
            for (var path : plan.required(group)) require(files.contains(path.textValue()), "missing retained authority: " + path);
        require(retained.required("outcomes").isArray(), "invalid outcome inventory");
        if (Set.of("visual", "vulnerability").contains(name)) require(!retained.required("outcomes").isEmpty(), "missing native section outcomes");
    }

    private static void outcome(String section, JsonNode outcome, ZipFile zip, Set<String> files, Set<String> outcomes) throws IOException {
        String path = text(outcome, "sourcePath"), field = text(outcome, "field");
        require(files.contains(path) && outcomes.add(path + "#" + field), "unbound or duplicate native outcome");
        var report = JSON.readTree(member(zip, "files/" + path));
        String value = text(outcome, "value");
        require(value.equals(text(report, field)), "native outcome binding differs");
        require(Set.of("PASSED", "PASS").contains(value) || (section.equals("inventory")
            && field.equals("vulnerabilityScanStatus") && path.equals("build/reports/quality/supply-chain/supply-chain-evidence.json")
            && value.equals("NOT_EVALUATED")), "nonpassing native outcome: " + value);
    }

    private static void report(JsonNode report, ZipFile zip, Set<String> files, Set<String> outcomes) throws IOException {
        String path = report.get(0).textValue();
        require(files.contains(path), "missing required report");
        if (!report.get(1).isNull()) require(report.get(1).textValue()
            .equals(text(JSON.readTree(member(zip, "files/" + path)), "schema")), "native report schema differs");
        if (!report.get(2).isNull()) require(outcomes.contains(path + "#" + report.get(2).textValue()), "missing native report outcome");
    }

    private static byte[] member(ZipFile zip, String path) throws IOException {
        var entry = zip.getEntry(path);
        require(entry != null && !entry.isDirectory() && entry.getSize() >= 0 && entry.getSize() <= 256L * 1024 * 1024,
            "missing or oversized archive member: " + path);
        try (InputStream input = zip.getInputStream(entry)) { return input.readAllBytes(); }
    }
    static String hash(byte[] bytes) { return "sha256:" + HexFormat.of().formatHex(digest().digest(bytes)); }
    private static String hash(InputStream input) throws IOException {
        var digest = digest();
        byte[] buffer = new byte[16384];
        int count;
        while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        return "sha256:" + HexFormat.of().formatHex(digest.digest());
    }
    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    static String text(JsonNode node, String key) {
        var value = node.required(key);
        require(value.isTextual() && !value.textValue().isBlank(), "missing text: " + key);
        return value.textValue();
    }
    static long number(JsonNode node, String key) {
        var value = node.required(key);
        require(value.isIntegralNumber() && value.canConvertToLong() && value.longValue() > 0, "invalid number: " + key);
        return value.longValue();
    }
    private static Instant time(JsonNode node, String key) { return Instant.parse(text(node, key)); }
    private static void success(JsonNode node, String label) {
        require(text(node, "status").equals("completed") && text(node, "conclusion").equals("success"), "incomplete or failed " + label);
    }
    static void require(boolean valid, String reason) { if (!valid) throw new IllegalArgumentException(reason); }
}
