package de.regelsuche.build;

import static de.regelsuche.build.ReleaseCiQualification.JSON;
import static de.regelsuche.build.ReleaseCiQualification.number;
import static de.regelsuche.build.ReleaseCiQualification.require;
import static de.regelsuche.build.ReleaseCiQualification.text;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;

/** GitHub transport is opt-in; fixture tests exercise the same qualification without network access. */
final class ReleaseCiGitHub {
    private final Path output;
    private int request;

    private ReleaseCiGitHub(Path output) { this.output = output; }

    static void qualify(Path root, String expectedRevision) throws Exception {
        String repository = System.getenv("GITHUB_REPOSITORY");
        require("carstenartur/Regelsuche".equals(repository), "qualification is restricted to the release repository");
        require(expectedRevision != null && expectedRevision.matches("[0-9a-f]{40}"), "missing expected source revision");
        String destination = System.getenv("GITHUB_OUTPUT");
        require(destination != null && Files.isRegularFile(Path.of(destination)), "missing GitHub step output");
        Path output = root.resolve("build/reports/release-ci-qualification");
        Files.createDirectories(output.getParent());
        Files.createDirectory(output); // An earlier receipt must never authorize this execution.
        var client = new ReleaseCiGitHub(output);
        try (var git = Git.open(root.toFile()); var walk = new RevWalk(git.getRepository())) {
            require(git.status().call().isClean(), "release source is dirty");
            var commit = walk.parseCommit(git.getRepository().resolve(Constants.HEAD));
            require(commit.name().equals(expectedRevision), "checkout differs from the resolved release source");
            String api = "/repos/" + repository;
            var remote = client.json(api);
            var source = new ReleaseCiQualification.Source(repository, number(remote, "id"), commit.name(), commit.getTree().name());
            client.main(api, source.revision());
            var workflow = client.json(api + "/actions/workflows/gradle.yml");
            String runs = api + "/actions/workflows/" + number(workflow, "id")
                + "/runs?branch=main&event=push&head_sha=" + source.revision();
            var candidates = client.pages(runs, "workflow_runs");
            var selected = newest(candidates, source.revision());
            long runId = number(selected, "id");
            var run = client.json(api + "/actions/runs/" + runId);
            var jobs = client.pages(api + "/actions/runs/" + runId + "/attempts/" + number(run, "run_attempt") + "/jobs", "jobs");
            var artifacts = client.pages(api + "/actions/runs/" + runId + "/artifacts", "artifacts");
            var matches = artifacts.valueStream().filter(item -> "quality-acceptance-evidence".equals(item.path("name").textValue())).toList();
            require(matches.size() == 1, "missing or ambiguous main CI quality acceptance artifact");
            var artifact = matches.getFirst();
            Path archive = output.resolve("quality-acceptance-evidence.zip");
            client.download(api + "/actions/artifacts/" + number(artifact, "id") + "/zip", archive);
            var current = client.json(api + "/actions/runs/" + runId);
            require(number(current, "run_attempt") == number(run, "run_attempt")
                && current.required("status").equals(run.required("status"))
                && current.required("conclusion").equals(run.required("conclusion"))
                && current.required("updated_at").equals(run.required("updated_at")), "CI execution changed during qualification");
            require(number(newest(client.pages(runs, "workflow_runs"), source.revision()), "id") == runId,
                "a newer main CI execution appeared during qualification");
            client.main(api, source.revision());
            ReleaseCiQualification.TrackedSource tracked = path -> {
                try (var tree = TreeWalk.forPath(git.getRepository(), path, commit.getTree())) {
                    return tree == null ? null : git.getRepository().open(tree.getObjectId(0), Constants.OBJ_BLOB).getBytes();
                }
            };
            var receipt = ReleaseCiQualification.verify(source, workflow, current, jobs, artifact, archive, tracked, Instant.now());
            Files.writeString(output.resolve("qualification.json"), receipt.toString() + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            // Only a completed authenticated validation may enable the release packaging path.
            Files.writeString(Path.of(destination), "qualified=true\nrun_id=" + runId + "\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            System.out.println("Qualified complete main CI run " + runId + " attempt " + number(run, "run_attempt")
                + " for source " + source.revision() + "; receipt: " + output.resolve("qualification.json"));
        }
    }

    static JsonNode newest(ArrayNode candidates, String revision) {
        var selected = candidates.valueStream().filter(item -> revision.equals(item.path("head_sha").textValue())
            && "main".equals(item.path("head_branch").textValue()) && "push".equals(item.path("event").textValue()))
            .max(Comparator.comparingLong(item -> number(item, "id")));
        require(selected.isPresent(), "no main push CI exists for the exact release source");
        // Do not filter by success: a newer incomplete or failed run invalidates an older success.
        return selected.orElseThrow();
    }

    private void main(String api, String revision) throws Exception {
        require(revision.equals(text(json(api + "/git/ref/heads/main").required("object"), "sha")), "release source is no longer main");
    }

    private JsonNode json(String endpoint) throws Exception {
        Path file = output.resolve("github-" + (++request) + ".json");
        download(endpoint, file);
        return JSON.readTree(file.toFile());
    }

    private ArrayNode pages(String endpoint, String field) throws Exception {
        var result = JSON.createArrayNode();
        long total = -1;
        for (int page = 1; page <= 100; page++) {
            var value = json(endpoint + (endpoint.contains("?") ? "&" : "?") + "per_page=100&page=" + page);
            long count = value.required("total_count").longValue();
            require(value.required("total_count").isIntegralNumber() && count >= 0, "invalid GitHub inventory count");
            require(total < 0 || total == count, "GitHub inventory changed during pagination");
            total = count;
            var items = value.required(field);
            require(items.isArray(), "invalid GitHub inventory");
            result.addAll((ArrayNode) items);
            require(result.size() <= total, "duplicate GitHub inventory page");
            if (result.size() == total) return result;
            require(items.size() == 100, "incomplete GitHub inventory page");
        }
        throw new IllegalArgumentException("GitHub inventory exceeds qualification limit");
    }

    private void download(String endpoint, Path destination) throws Exception {
        var command = List.of("gh", "api", "--hostname", "github.com", "--method", "GET",
            "-H", "Accept: application/vnd.github+json", "-H", "X-GitHub-Api-Version: 2022-11-28", endpoint);
        Path errors = output.resolve("github-request.stderr");
        var process = new ProcessBuilder(command).redirectOutput(destination.toFile()).redirectError(errors.toFile()).start();
        if (!process.waitFor(120, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("GitHub qualification request timed out");
        }
        require(process.exitValue() == 0, "GitHub qualification request failed; no prior result is accepted");
    }
}
