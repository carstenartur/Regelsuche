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

    private static void verifySubmissionCache(JsonNode job) {
        var steps = job.path("steps");
        var lookup = submissionStep(job, "maven-submission-cache");
        var validate = submissionStep(job, "maven-submission-validate");
        var save = submissionStep(job, "actions/cache/save@");
        assertEquals(lookup, steps.get(1), "capture the key directly after the clean checkout");
        assertEquals("${{ " + MAIN_PUSH + " }}", lookup.path("if").asText());
        assertTrue(lookup.path("uses").asText().startsWith("actions/cache/restore@"));
        assertTrue(lookup.path("with").path("lookup-only").asBoolean(), "keep the regular Maven restore");
        assertEquals("~/.m2/repository", lookup.path("with").path("path").asText());
        assertEquals("${{ runner.os }}-jdk21-temurin-maven-${{ hashFiles('**/pom.xml') }}",
                lookup.path("with").path("key").asText());
        assertEquals("${{ " + MAIN_PUSH + " && steps.maven-submission-cache.outputs.cache-hit != 'true' }}",
                validate.path("if").asText());
        assertEquals("mvn --batch-mode --no-transfer-progress validate", validate.path("run").asText());
        assertFalse(validate.path("continue-on-error").asBoolean());
        assertEquals("${{ " + MAIN_PUSH + " && steps.maven-submission-validate.outcome == 'success' }}",
                save.path("if").asText());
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
        assertTrue(ordered.indexOf(validate) < ordered.indexOf(save));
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
