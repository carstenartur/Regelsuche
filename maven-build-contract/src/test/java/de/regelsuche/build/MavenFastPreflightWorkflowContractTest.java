package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.nio.file.Files;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Cheap structural failures must stop costly authorities without serializing them against each other. */
class MavenFastPreflightWorkflowContractTest {
    private static final String MAIN_PUSH = "github.event_name == 'push' && github.ref == 'refs/heads/main'";
    private static final String QUALIFY_CACHE = "(" + MAIN_PUSH + ") || github.event_name == 'pull_request'";
    private static final List<String> AUTHORITIES = List.of(
        "gradle-verification", "jmh-verification", "sympy-runtime-verification", "maven-product-verification",
        "maven-git-free-verification", "maven-student-sdk-archive-qualification", "maven-polynomial-qualification",
        "maven-native-polynomial-study", "maven-typed-polynomial-study", "maven-schema-polynomial-study",
        "checked-proofs", "native-scalar-reproduction");

    @Test
    void staticPreflightIsAFailClosedPrerequisiteForEveryRequiredAuthority() throws Exception {
        String text = Files.readString(MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"));
        var jobs = new ObjectMapper(new YAMLFactory()).readTree(text).path("jobs");
        var preflight = jobs.path("preflight-contracts");
        assertFalse(preflight.isMissingNode(), "a failing cheap contract must be noticed before expensive execution");
        assertFalse(preflight.has("needs"));
        assertFalse(preflight.path("continue-on-error").asBoolean());
        assertTrue(preflight.path("timeout-minutes").asInt() > 0 && preflight.path("timeout-minutes").asInt() <= 10);
        String commands = preflight.path("steps").toString();
        assertTrue(commands.contains("-pl maven-build-contract,regelsuche-core"));
        assertTrue(commands.contains("Maven*ContractTest,StrategyCodeReferencesTest"));
        assertFalse(commands.contains("-DskipTests"));
        assertFalse(commands.contains("continue-on-error"));
        for (String name : AUTHORITIES) {
            assertEquals("preflight-contracts", jobs.path(name).path("needs").asText(), name);
            assertFalse(jobs.path(name).path("if").asText().contains("always()"), name);
        }
        var archives = jobs.required("typed-external-polynomial-comparison");
        assertEquals(List.of("preflight-contracts", "maven-typed-polynomial-study", "maven-native-polynomial-study"),
            archives.required("needs").valueStream().map(n -> n.asText()).toList());
        assertFalse(archives.required("if").asText().contains("always()"));
        var aggregate = jobs.path("verification");
        assertTrue(aggregate.path("needs").toString().contains("preflight-contracts"));
        assertTrue(aggregate.path("if").asText().contains("always()"));
        assertTrue(aggregate.path("steps").toString().contains("needs.preflight-contracts.result != 'success'"));
    }

    @Test
    void managedSubmissionCacheUsesValidatedMainPushAndTheCleanCheckoutKey() throws Exception {
        verifySubmissionCache(preflight());
    }

    @Test
    void rejectsUntrustedOrUnvalidatedCachePublication() throws Exception {
        for (String condition : List.of("${{ always() }}",
                "${{ github.event_name == 'pull_request' }}",
                "${{ " + MAIN_PUSH + " }}")) {
            var job = preflight();
            submissionStep(job, "actions/cache/save@").put("if", condition);
            assertThrows(AssertionError.class, () -> verifySubmissionCache(job), condition);
        }
        var job = preflight();
        submissionStep(job, "maven-submission-validate").put("run", "mvn validate || true");
        assertThrows(AssertionError.class, () -> verifySubmissionCache(job));
    }

    @Test
    void rejectsIncompatibleCachePathsAndHashingAfterGeneratedPoms() throws Exception {
        var changedPath = preflight();
        ((ObjectNode) submissionStep(changedPath, "actions/cache/save@").path("with"))
                .put("path", "build/maven-repository");
        assertThrows(AssertionError.class, () -> verifySubmissionCache(changedPath));
        var lateHash = preflight();
        ((ObjectNode) submissionStep(lateHash, "actions/cache/save@").path("with"))
                .put("key", "Linux-jdk21-temurin-maven-${{ hashFiles('**/pom.xml') }}");
        assertThrows(AssertionError.class, () -> verifySubmissionCache(lateHash));
        var lateLookup = preflight();
        var steps = (com.fasterxml.jackson.databind.node.ArrayNode) lateLookup.path("steps");
        steps.add(steps.remove(1));
        assertThrows(AssertionError.class, () -> verifySubmissionCache(lateLookup));
    }

    @Test
    void rejectsMissingOfflineGraphOrPublicationWithoutQualifiedStage() throws Exception {
        var noOffline = preflight();
        var validate = submissionStep(noOffline, "maven-submission-validate");
        validate.put("run", validate.path("run").asText().replace("--offline ", ""));
        assertThrows(AssertionError.class, () -> verifySubmissionCache(noOffline));
        var noStage = preflight();
        submissionStep(noStage, "actions/cache/save@").put("if",
                "${{ " + MAIN_PUSH + " && steps.maven-submission-validate.outcome == 'success' }}");
        assertThrows(AssertionError.class, () -> verifySubmissionCache(noStage));
    }

    @Test
    void submissionSettingsPreserveTheDefaultHttpBlockerWithoutChangingCentralIdentity() throws Exception {
        var settings = MavenPomTestSupport.parse(MavenPomTestSupport.repositoryRoot()
                .resolve(".mvn/managed-submission-settings.xml")).getDocumentElement();
        assertEquals("settings", settings.getLocalName());
        var mirrors = settings.getElementsByTagNameNS("*", "mirror");
        assertEquals(1, mirrors.getLength());
        var mirror = (org.w3c.dom.Element) mirrors.item(0);
        assertEquals("maven-default-http-blocker", MavenPomTestSupport.directChildText(mirror, "id"));
        assertEquals("external:http:*", MavenPomTestSupport.directChildText(mirror, "mirrorOf"));
        assertEquals("true", MavenPomTestSupport.directChildText(mirror, "blocked"));
        assertNull(MavenPomTestSupport.directChild(settings, "profiles"));
        assertNull(MavenPomTestSupport.directChild(settings, "servers"));
        assertNull(MavenPomTestSupport.directChild(settings, "localRepository"));
    }

    private static void verifySubmissionCache(JsonNode job) {
        var steps = job.path("steps");
        var lookup = submissionStep(job, "maven-submission-cache");
        var validate = submissionStep(job, "maven-submission-validate");
        var stage = submissionStep(job, "maven-submission-stage");
        var save = submissionStep(job, "actions/cache/save@");
        var restore = submissionStep(job, "maven-submission-restore");
        assertEquals(lookup, steps.get(1), "capture the key directly after the clean checkout");
        assertEquals("${{ " + QUALIFY_CACHE + " }}", lookup.path("if").asText());
        assertTrue(lookup.path("uses").asText().startsWith("actions/cache/restore@"));
        assertTrue(lookup.path("with").path("lookup-only").asBoolean(), "keep the regular Maven restore");
        assertEquals("~/.m2/repository", lookup.path("with").path("path").asText());
        assertEquals("${{ runner.os }}-jdk21-temurin-maven-${{ hashFiles('**/pom.xml') }}",
                lookup.path("with").path("key").asText());
        assertEquals("${{ (" + QUALIFY_CACHE + ") && steps.maven-submission-cache.outputs.cache-hit != 'true' }}",
                validate.path("if").asText());
        assertEquals(List.of(
            "set -euo pipefail",
            "work=$(mktemp -d \"$RUNNER_TEMP/managed-maven-submission.XXXXXXXX\")",
            "java maven-build-contract/src/test/java/de/regelsuche/build/StudentSdkStageCache.java \"$HOME/.m2/repository\" \"$work/repository\"",
            "maven_args=(--batch-mode --no-transfer-progress --global-settings .mvn/managed-submission-settings.xml --settings .mvn/managed-submission-settings.xml \"-Dmaven.repo.local=$work/repository\")",
            "graph_args=(com.github.ferstl:depgraph-maven-plugin:4.0.3:graph -DgraphFormat=json -DoutputFileName=maven-dependency-submission-action-depgraph.json)",
            "mvn \"${maven_args[@]}\" validate",
            "mvn \"${maven_args[@]}\" \"${graph_args[@]}\"",
            "mvn \"${maven_args[@]}\" --offline validate",
            "mvn \"${maven_args[@]}\" --offline \"${graph_args[@]}\"",
            "printf 'root=%s\\n' \"$work\" >> \"$GITHUB_OUTPUT\""), validate.path("run").asText().stripTrailing().lines().toList());
        assertFalse(validate.path("continue-on-error").asBoolean());
        assertEquals("${{ " + MAIN_PUSH + " && steps.maven-submission-validate.outcome == 'success' }}",
                stage.path("if").asText());
        assertEquals(List.of(
            "set -euo pipefail",
            "mv \"$HOME/.m2/repository\" \"$SUBMISSION_STAGE_ROOT/regular-repository\"",
            "mv \"$SUBMISSION_STAGE_ROOT/repository\" \"$HOME/.m2/repository\""), stage.path("run").asText().stripTrailing().lines().toList());
        assertEquals("${{ " + MAIN_PUSH + " && steps.maven-submission-stage.outcome == 'success' }}",
                save.path("if").asText());
        assertEquals("${{ always() && !cancelled() && " + MAIN_PUSH + " && steps.maven-submission-validate.outcome == 'success' }}",
                restore.path("if").asText());
        assertEquals(List.of(
            "set -euo pipefail",
            "if [[ -d \"$SUBMISSION_STAGE_ROOT/regular-repository\" ]]; then",
            "  if [[ -e \"$HOME/.m2/repository\" ]]; then",
            "    mv \"$HOME/.m2/repository\" \"$SUBMISSION_STAGE_ROOT/qualified-repository\"",
            "  fi",
            "  mv \"$SUBMISSION_STAGE_ROOT/regular-repository\" \"$HOME/.m2/repository\"",
            "fi"), restore.path("run").asText().stripTrailing().lines().toList());
        assertEquals("${{ steps.maven-submission-validate.outputs.root }}", stage.path("env").path("SUBMISSION_STAGE_ROOT").asText());
        assertEquals(stage.path("env"), restore.path("env"));
        assertEquals(lookup.path("uses").asText().replace("/restore@", "/save@"), save.path("uses").asText());
        assertEquals(lookup.path("with").path("path"), save.path("with").path("path"));
        assertEquals("${{ steps.maven-submission-cache.outputs.cache-primary-key }}",
                save.path("with").path("key").asText());
        var ordered = steps.valueStream().toList();
        int contracts = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).path("run").asText().contains("Maven*ContractTest,StrategyCodeReferencesTest")) contracts = i;
        }
        assertTrue(contracts >= 0 && contracts < ordered.indexOf(validate));
        assertTrue(ordered.indexOf(validate) < ordered.indexOf(stage));
        assertTrue(ordered.indexOf(stage) < ordered.indexOf(save));
        assertTrue(ordered.indexOf(save) < ordered.indexOf(restore));
    }

    private static ObjectNode submissionStep(JsonNode job, String identity) {
        return (ObjectNode) job.path("steps").valueStream()
                .filter(step -> step.path("id").asText().equals(identity)
                        || step.path("uses").asText().startsWith(identity))
                .findFirst().orElseThrow(() -> new AssertionError("missing submission step: " + identity));
    }

    private static ObjectNode preflight() throws Exception {
        String text = Files.readString(MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"));
        return (ObjectNode) new ObjectMapper(new YAMLFactory()).readTree(text).path("jobs").path("preflight-contracts");
    }
}
