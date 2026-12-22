package de.regelsuche.quality.jmh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.annotation.JacksonAnnotation;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.DecimalNode;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/** The required legacy characterization now executes the real Java CLI, without Python. */
class JmhRegressionV3CliParityTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String RESOURCE = "/jmh-regression-v3-cli-parity.json";

    @TempDir Path temporary;

    @TestFactory
    Stream<DynamicTest> preservesEveryLegacyCliOutcomeAndCompleteReport() throws Exception {
        JsonNode fixture;
        try (var source = getClass().getResourceAsStream(RESOURCE)) {
            assertTrue(source != null, "frozen legacy CLI fixture is required");
            fixture = JSON.readTree(source);
        }
        assertEquals("regelsuche.jmh-v3-cli-parity/v1", fixture.path("schema").asText());
        assertEquals(17, fixture.path("cases").size());
        assertSourceIdentity(fixture, "legacyVerifierGitBlob", "scripts/verify-jmh-regression-v3.py");
        assertSourceIdentity(fixture, "legacyCharacterizationGitBlob", "scripts/test-verify-jmh-regression-v3.py");
        var tests = new ArrayList<DynamicTest>();
        for (JsonNode scenario : fixture.path("cases")) {
            tests.add(DynamicTest.dynamicTest(scenario.path("name").asText(), () -> replay(scenario)));
        }
        return tests.stream();
    }

    @Test
    void requiredCompatibilityGateUsesTheNativeCliTestsAndNoHostInterpreter() throws Exception {
        String owner = Files.readString(repository().resolve("regelsuche-quality/pom.xml"))
            .replaceAll("\\s+", "");
        int strictStart = owner.indexOf("<id>jmh-v3-cli-strict-tests</id>");
        int strictEnd = owner.indexOf("</execution>", strictStart);
        assertTrue(strictStart >= 0 && strictEnd > strictStart, "strict Maven compilation is mandatory");
        String strict = owner.substring(strictStart, strictEnd);
        for (String required : List.of("<phase>process-test-classes</phase>",
                "<goal>testCompile</goal>", "<testInclude>**/JmhRegressionV3CliParityTest.java</testInclude>",
                "<arg>-Xlint:all</arg>", "<arg>-Werror</arg>", "<failOnWarning>true</failOnWarning>")) {
            assertTrue(strict.contains(required), required);
        }
        assertTrue(owner.contains("<artifactId>maven-surefire-plugin</artifactId>"));
        assertTrue(owner.contains("<regelsuche.repositoryRoot>${maven.multiModuleProjectDirectory}</regelsuche.repositoryRoot>"));

        String workflow = Files.readString(repository().resolve(".github/workflows/gradle.yml"));
        int start = workflow.indexOf("  jmh-verification:\n");
        int end = workflow.indexOf("  sympy-runtime-verification:\n", start);
        assertTrue(start >= 0 && end > start, "isolated native JMH authority is mandatory");
        String job = workflow.substring(start, end).replaceAll("\\s+", " ");
        assertNativeReplayBeforeMeasurement(job);
        assertThrows(AssertionError.class, () -> assertNativeReplayBeforeMeasurement(
            job.replace(",JmhRegressionV3CliParityTest", "")));
        assertThrows(AssertionError.class, () -> assertNativeReplayBeforeMeasurement(
            job.replace("SympyFactorizationReportTest verify", "SympyFactorizationReportTest -DskipTests verify")));
        assertThrows(AssertionError.class, () -> assertNativeReplayBeforeMeasurement(job + " continue-on-error: true"));
    }

    private static void assertNativeReplayBeforeMeasurement(String job) {
        String replay = "mvn --batch-mode --no-transfer-progress -pl regelsuche-quality "
            + "-Dtest=JmhWarmupMigrationTest,JmhRegressionV3VerifierTest,JmhRegressionV3CliParityTest,"
            + "JmhPublicationTest,JmhAllocationReportMainTest,SympyFactorizationReportTest verify";
        String measure = "mvn --batch-mode --no-transfer-progress --fail-at-end -Pjmh-qualification "
            + "-pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify";
        int replayStart = job.indexOf(replay);
        int measurementStart = job.indexOf(measure);
        assertTrue(replayStart >= 0 && measurementStart > replayStart,
            "all frozen Java CLI cases must execute before fresh measurement");
        for (String retired : List.of("continue-on-error", "./gradlew", "prepareVerificationEnvironment",
                "qualityVerificationPython", "scripts/verify-jmh-regression-v3.py",
                "scripts/test-verify-jmh-regression-v3.py")) {
            assertFalse(job.contains(retired), "retired or fail-open regression authority: " + retired);
        }
    }

    private void replay(JsonNode scenario) throws Exception {
        Path directory = Files.createDirectory(temporary.resolve(scenario.path("name").asText()));
        write(directory, "threshold-policy.json", scenario.path("thresholdInput").asText());
        write(directory, "decision-policy.json", scenario.path("decisionInput").asText());
        write(directory, "result.json", scenario.path("resultInput").asText());
        int exit = execute(directory);
        assertEquals(scenario.path("expectedExit").asInt(), exit, () -> log(directory));
        if (scenario.has("expectedReport")) {
            JsonNode actual = JSON.readTree(directory.resolve("report.json").toFile());
            assertEquals(canonical(scenario.path("expectedReport")), canonical(actual));
            assertEquals(scenario.path("expectedMarkdown").asText(), Files.readString(directory.resolve("report.md")));
            assertTrue(log(directory).contains("jmhRegressionStatus=" + actual.path("status").asText()));
        } else {
            assertFalse(Files.exists(directory.resolve("report.json")), "invalid policy must not emit decision evidence");
            assertFalse(Files.exists(directory.resolve("report.md")), "invalid policy must not emit decision evidence");
            assertTrue(log(directory).contains(scenario.path("expectedNativeDiagnostic").asText()), () -> log(directory));
        }
        assertInputUnchanged(directory, scenario, "threshold-policy.json", "thresholdInput");
        assertInputUnchanged(directory, scenario, "decision-policy.json", "decisionInput");
        assertInputUnchanged(directory, scenario, "result.json", "resultInput");
    }

    private static int execute(Path directory) throws Exception {
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        var command = List.of(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
            "-cp", runtimeClasspath(), JmhRegressionV3Main.class.getName(), ".", "result.json",
            "threshold-policy.json", "decision-policy.json", "report.json", "report.md");
        ProcessBuilder builder = new ProcessBuilder(command).directory(directory.toFile())
            .redirectErrorStream(true).redirectOutput(directory.resolve("java-cli.log").toFile());
        // The qualified child needs only this JDK and its Java classpath, even when
        // no host interpreter or executable can be discovered through PATH.
        builder.environment().put("PATH", Files.createDirectory(directory.resolve("no-host-tools")).toString());
        Process process = builder.start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "Java CLI did not terminate: " + directory);
            return process.exitValue();
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
    }

    private static String runtimeClasspath() throws Exception {
        var locations = new ArrayList<String>();
        for (Class<?> type : List.of(JmhRegressionV3Main.class, ObjectMapper.class,
                JsonFactory.class, JacksonAnnotation.class)) {
            locations.add(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        }
        return String.join(File.pathSeparator, locations);
    }

    /** JSON numeric spelling (0 versus 0.0) is not a change to a numeric value. */
    private static JsonNode canonical(JsonNode node) {
        if (node.isNumber()) return DecimalNode.valueOf(node.decimalValue().stripTrailingZeros());
        if (node.isArray()) {
            var array = JSON.createArrayNode();
            node.forEach(value -> array.add(canonical(value)));
            return array;
        }
        if (node.isObject()) {
            var object = JSON.createObjectNode();
            node.properties().forEach(entry -> object.set(entry.getKey(), canonical(entry.getValue())));
            return object;
        }
        return node;
    }

    private static void assertSourceIdentity(JsonNode fixture, String field, String relative) throws Exception {
        byte[] bytes = Files.readAllBytes(repository().resolve(relative));
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        digest.update(("blob " + bytes.length + '\0').getBytes(StandardCharsets.US_ASCII));
        assertEquals(fixture.path(field).asText(), HexFormat.of().formatHex(digest.digest(bytes)), relative);
    }

    private static Path repository() {
        String property = System.getProperty("regelsuche.repositoryRoot");
        assertTrue(property != null && !property.isBlank(), "Maven/Gradle must supply the checkout root");
        return Path.of(property);
    }

    private static void write(Path directory, String name, String value) throws Exception {
        Files.writeString(directory.resolve(name), value, StandardCharsets.UTF_8);
    }

    private static void assertInputUnchanged(Path directory, JsonNode scenario, String file, String field) throws Exception {
        assertEquals(scenario.path(field).asText(), Files.readString(directory.resolve(file)), file);
    }

    private static String log(Path directory) {
        try { return Files.readString(directory.resolve("java-cli.log")); }
        catch (java.io.IOException error) { return error.toString(); }
    }
}
