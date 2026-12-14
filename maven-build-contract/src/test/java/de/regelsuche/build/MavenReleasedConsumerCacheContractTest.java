package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The released examples must not consume the reactor cache or publish unverified dependencies. */
class MavenReleasedConsumerCacheContractTest {
    private static final String CACHE_PATH = "${{ runner.temp }}/regelsuche-released-maven-repository";
    private static final String CACHE_KEY = "${{ runner.os }}-${{ runner.arch }}-jdk25-released-consumer-v1-${{ hashFiles('reproduction/software/pom.xml') }}";
    private static final String SAVE_CONDITION = "${{ github.event_name == 'push' && github.ref == 'refs/heads/main' && steps.released-consumer-cache.outputs.cache-hit != 'true' && steps.released-consumer-verify.outcome == 'success' }}";
    private static final String OFFLINE_MODE = "${{ steps.released-consumer-cache.outputs.cache-hit == 'true' && '--offline' || '' }}";
    private static final String VERIFY_COMMAND =
        "mvn --batch-mode --no-transfer-progress $RELEASED_MAVEN_OFFLINE "
            + "\"-Dmaven.repo.local=$RUNNER_TEMP/regelsuche-released-maven-repository\" verify > verification.log 2>&1";

    @Test
    void exactCacheRemainsSeparateFromReactorAndOnlySuccessfulMainCanWrite() throws Exception {
        verify(job());
    }

    @Test
    void rejectsUnqualifiedWritesAndFallbackRepositories() throws Exception {
        for (String invalid : List.of("always()", "${{ github.event_name == 'pull_request' }}",
                "${{ github.ref == 'refs/heads/main' }}")) {
            var changed = job();
            step(changed, "actions/cache/save@").put("if", invalid);
            assertThrows(AssertionError.class, () -> verify(changed), invalid);
        }
        var fallback = job();
        ((ObjectNode) step(fallback, "released-consumer-cache").path("with")).put("restore-keys", "maven-");
        assertThrows(AssertionError.class, () -> verify(fallback));
        var shared = job();
        ((ObjectNode) step(shared, "released-consumer-cache").path("with")).put("path", "~/.m2/repository");
        assertThrows(AssertionError.class, () -> verify(shared));
    }

    @Test
    void rejectsUnverifiedCacheUseAndBypassedConsumer() throws Exception {
        var online = job();
        ((ObjectNode) step(online, "released-consumer-verify").path("env")).put("RELEASED_MAVEN_OFFLINE", "");
        assertThrows(AssertionError.class, () -> verify(online));
        var skipped = job();
        step(skipped, "released-consumer-verify").put("run", VERIFY_COMMAND.replace("verify", "validate"));
        assertThrows(AssertionError.class, () -> verify(skipped));
        var ignored = job();
        step(ignored, "released-consumer-verify").put("continue-on-error", true);
        assertThrows(AssertionError.class, () -> verify(ignored));
        var wrongKey = job();
        ((ObjectNode) step(wrongKey, "actions/cache/save@").path("with")).put("key", "unbound-key");
        assertThrows(AssertionError.class, () -> verify(wrongKey));
    }

    private static void verify(JsonNode job) {
        var restore = step(job, "released-consumer-cache");
        var consumer = step(job, "released-consumer-verify");
        var save = step(job, "actions/cache/save@");
        assertTrue(restore.path("uses").asText().startsWith("actions/cache/restore@"));
        assertEquals(restore.path("uses").asText().replace("/restore@", "/save@"), save.path("uses").asText());
        assertEquals(CACHE_PATH, restore.path("with").path("path").asText());
        assertEquals(CACHE_KEY, restore.path("with").path("key").asText());
        assertFalse(restore.path("with").has("restore-keys"));
        assertFalse(restore.path("with").path("lookup-only").asBoolean());
        assertEquals(CACHE_PATH, save.path("with").path("path").asText());
        assertEquals("${{ steps.released-consumer-cache.outputs.cache-primary-key }}", save.path("with").path("key").asText());
        assertEquals(SAVE_CONDITION, save.path("if").asText());
        assertEquals(OFFLINE_MODE, consumer.path("env").path("RELEASED_MAVEN_OFFLINE").asText());
        assertEquals("${{ runner.temp }}/regelsuche-software-examples", consumer.path("working-directory").asText());
        assertEquals(VERIFY_COMMAND, consumer.path("run").asText());
        assertFalse(consumer.has("if") || consumer.has("continue-on-error"));
        var steps = job.path("steps").valueStream().toList();
        assertTrue(steps.indexOf(restore) < steps.indexOf(consumer));
        assertTrue(steps.indexOf(consumer) < steps.indexOf(save));
        assertFalse(step(job, "actions/setup-java@").path("with").has("cache"));
    }

    private static ObjectNode step(JsonNode job, String identity) {
        return (ObjectNode) job.path("steps").valueStream()
            .filter(s -> s.path("id").asText().equals(identity) || s.path("uses").asText().startsWith(identity))
            .findFirst().orElseThrow(() -> new AssertionError("missing released-consumer step: " + identity));
    }

    private static ObjectNode job() throws Exception {
        String yaml = Files.readString(MavenPomTestSupport.repositoryRoot().resolve(".github/workflows/gradle.yml"),
            StandardCharsets.UTF_8);
        return (ObjectNode) new ObjectMapper(new YAMLFactory()).readTree(yaml).at("/jobs/released-software-examples");
    }
}
