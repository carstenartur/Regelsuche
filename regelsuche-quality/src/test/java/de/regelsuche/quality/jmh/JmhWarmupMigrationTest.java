package de.regelsuche.quality.jmh;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The fourteen historical warmup controls, with no benchmark or host interpreter execution. */
class JmhWarmupMigrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String THRESHOLD = "jmh-regression-policy-more-warmup-v1";
    private static final String DECISION = "jmh-regression-decision-policy-more-warmup-v1";
    private static final String PUBLICATION = "jmh-baseline-more-warmup-v1";
    private final Path root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
    private final Path policies = root.resolve("config/quality");
    @TempDir Path temporary;

    @Test
    void preservesEveryHistoricalCeilingAndReference() throws Exception {
        var previous = policy("jmh-regression-policy-v2");
        var current = policy(THRESHOLD);
        for (String field : List.of("benchmarks", "baselineRevision", "baselineArtifactDigest")) {
            assertEquals(previous.required(field), current.required(field), field);
        }
        assertEquals(previous.required("execution"), current.required("baselineExecution"));
        var execution = previous.withObject("execution").deepCopy();
        assertEquals(2, execution.required("warmupIterations").intValue());
        execution.put("warmupIterations", 6).put("warmupTime", "1s").put("measurementTime", "1s");
        assertEquals(execution, current.required("execution"));
        assertEquals("regelsuche.jmh-latency-execution/more-warmup-v1",
                current.required("executionRevision").textValue());
    }

    @Test
    void decisionSemanticsStayUnchangedAndCurrentPolicyIsContentBound() throws Exception {
        var previous = policy("jmh-regression-decision-policy-v3");
        var current = policy(DECISION);
        for (String field : List.of("schema", "thresholdPolicySchema", "decisionStatistic", "failureCondition",
                "inconclusiveCondition", "boundaryPolicy", "lowPrecisionDiagnostic")) {
            assertEquals(previous.required(field), current.required(field), field);
        }
        Path threshold = Path.of("config/quality/" + THRESHOLD + ".json");
        assertEquals(threshold.toString().replace('\\', '/'), current.required("thresholdPolicyPath").textValue());
        byte[] bytes = Files.readAllBytes(root.resolve(threshold));
        var blob = MessageDigest.getInstance("SHA-1");
        blob.update(("blob " + bytes.length + "\0").getBytes(StandardCharsets.US_ASCII));
        assertEquals(HexFormat.of().formatHex(blob.digest(bytes)),
                current.required("thresholdPolicyGitBlobSha1").textValue());
    }

    @Test
    void publicationPolicyPreservesItsOwnCeiling() throws Exception {
        var previous = policy("jmh-baseline");
        var current = policy(PUBLICATION);
        for (String field : List.of("benchmarks", "baselineRevision")) {
            assertEquals(previous.required(field), current.required(field), field);
        }
        assertEquals(previous.required("measurementPolicy"), current.required("baselineMeasurementPolicy"));
        assertEquals(previous.withObject("measurementPolicy").deepCopy().put("warmupIterations", 6),
                current.required("measurementPolicy"));
    }

    @Test
    void sixWarmupInventoryPasses() throws Exception {
        var report = regression(rows(6), false, "PASSED");
        assertEquals(29, report.required("benchmarkCount").intValue());
        assertEquals(policies.resolve(THRESHOLD + ".json").toString(),
                report.required("thresholdPolicy").textValue());
    }

    @Test
    void oldWarmupCountIsRejectedByCurrentContract() throws Exception {
        var report = regression(rows(2), false, "FAILED");
        assertTrue(report.required("violations").toString().contains("warmup iterations"));
    }

    @Test
    void historicalContractStillAcceptsTwoWarmups() throws Exception {
        regression(rows(2), true, "PASSED");
    }

    @Test
    void preciseRegressionRemainsFailure() throws Exception {
        var rows = rows(6);
        double maximum = policy("jmh-regression-policy-v2").required("benchmarks").get(0)
                .required("maximumAllowedScore").doubleValue();
        ((ObjectNode) rows.get(0).required("primaryMetric"))
                .put("score", maximum * 1.2).put("scoreError", maximum * 0.01);
        regression(rows, false, "FAILED");
    }

    @Test
    void overlapStillFailsClosedWithoutRetry() throws Exception {
        var rows = rows(6);
        double maximum = policy("jmh-regression-policy-v2").required("benchmarks").get(0)
                .required("maximumAllowedScore").doubleValue();
        ((ObjectNode) rows.get(0).required("primaryMetric"))
                .put("score", maximum * 1.1).put("scoreError", maximum * 0.2);
        var report = regression(rows, false, "INCONCLUSIVE");
        assertEquals(1, report.required("inconclusiveCount").intValue());
    }

    @Test
    void wrongUnitIsRejected() throws Exception {
        var rows = rows(6);
        ((ObjectNode) rows.get(0).required("primaryMetric")).put("scoreUnit", "ns/op");
        regression(rows, false, "FAILED");
    }

    @Test
    void autocrlfCheckoutPreservesContentBoundPolicyBytes() throws Exception {
        var attributes = Files.readAllLines(root.resolve(".gitattributes"));
        for (String name : List.of("jmh-regression-policy-v2", "jmh-regression-decision-policy-v3",
                THRESHOLD, DECISION, PUBLICATION)) {
            assertTrue(attributes.contains("/config/quality/" + name + ".json text eol=lf"), name);
            assertFalse(Files.readString(policies.resolve(name + ".json")).contains("\r"), name);
        }
        Path checkout = temporary.resolve("autocrlf-checkout");
        try (var git = Git.init().setDirectory(checkout.toFile()).call()) {
            var configuration = git.getRepository().getConfig();
            configuration.setBoolean("core", null, "autocrlf", true);
            configuration.save();
            Files.copy(root.resolve(".gitattributes"), checkout.resolve(".gitattributes"));
            for (String name : List.of(THRESHOLD, DECISION, PUBLICATION)) {
                Path target = checkout.resolve("config/quality/" + name + ".json");
                Files.createDirectories(target.getParent());
                Files.copy(policies.resolve(name + ".json"), target);
            }
            git.add().addFilepattern(".").call();
            for (String name : List.of(THRESHOLD, DECISION, PUBLICATION)) {
                Files.delete(checkout.resolve("config/quality/" + name + ".json"));
            }
            var restore = git.checkout();
            for (String name : List.of(THRESHOLD, DECISION, PUBLICATION)) {
                restore.addPath("config/quality/" + name + ".json");
            }
            restore.call();
            for (String name : List.of(THRESHOLD, DECISION, PUBLICATION)) {
                assertArrayEquals(Files.readAllBytes(policies.resolve(name + ".json")),
                        Files.readAllBytes(checkout.resolve("config/quality/" + name + ".json")), name);
            }
        }
    }

    @Test
    void durationContractMatchesPublicationAndExecution() throws Exception {
        var execution = policy(THRESHOLD).required("execution");
        var publication = policy(PUBLICATION).required("measurementPolicy");
        assertEquals(publication.required("warmupTime"), execution.required("warmupTime"));
        assertEquals(publication.required("measurementTime"), execution.required("measurementTime"));
        String app = Files.readString(root.resolve("app/build.gradle"));
        assertTrue(app.contains("timeOnIteration = latencyExecution.measurementTime"));
        assertTrue(app.contains("warmup = latencyExecution.warmupTime"));
        assertTrue(regressionTask().contains("'verifyJmhBenchmark'"));
    }

    @Test
    void mavenImageBuilderIncludesQualityPolicies() throws Exception {
        assertEquals(List.of("COPY", "a b", "c#d", "e f", ""),
                shellWords("COPY 'a b' \"c#d\" e\\ f '' # ignored"));
        assertEquals(List.of("COPY", "a\\q", "b\\c", "d\"e", "./"),
                shellWords("COPY \"a\\q\" \"b\\\\c\" \"d\\\"e\" ./"));
        assertThrows(AssertionError.class, () -> shellWords("COPY 'unfinished"));
        assertThrows(AssertionError.class, () -> shellWords("COPY unfinished\\"));
        String dockerfile = Files.readString(root.resolve("Dockerfile.proof"));
        int boundary = dockerfile.indexOf("\nFROM eclipse-temurin:");
        String builder = boundary < 0 ? dockerfile : dockerfile.substring(0, boundary);
        assertFalse(builder.contains("./gradlew"));
        var copied = new HashSet<Path>();
        for (String line : builder.lines().filter(value -> value.startsWith("COPY ")).toList()) {
            var words = shellWords(line);
            if (words.size() < 3 || words.get(1).startsWith("--")) continue;
            String destinationText = words.getLast();
            Path destination = Path.of(destinationText);
            for (String source : words.subList(1, words.size() - 1)) {
                Path origin = root.resolve(source).normalize();
                if (Files.isDirectory(origin)) {
                    for (String name : List.of(THRESHOLD, DECISION, PUBLICATION)) {
                        Path policy = policies.resolve(name + ".json");
                        if (policy.startsWith(origin)) {
                            copied.add(destination.resolve(origin.relativize(policy)).normalize());
                        }
                    }
                } else if (Files.isRegularFile(origin)) {
                    copied.add((destinationText.endsWith("/")
                            ? destination.resolve(origin.getFileName()) : destination).normalize());
                }
            }
        }
        for (String name : List.of(THRESHOLD, DECISION, PUBLICATION)) {
            assertTrue(copied.contains(Path.of("config/quality/" + name + ".json")), name);
        }
    }

    @Test
    void mavenProofImageRetainsTheTrackedPolicyContext() throws Exception {
        String proof = Files.readString(root.resolve("Dockerfile.proof"));
        assertTrue(proof.contains("FROM maven:3.10.0-eclipse-temurin-25-noble AS build"));
        assertTrue(proof.contains("COPY . ."));
        assertTrue(proof.contains("-Pfull -pl app -am"));
        assertFalse(proof.contains("./gradlew"));
        String ignored = Files.readString(root.resolve(".dockerignore"));
        // Retain the historical literal-backslash guards and check actual line boundaries too.
        assertFalse(ignored.contains("\\nconfig/quality"));
        assertFalse(ignored.contains("\\nconfig\\n"));
        assertFalse(excludesPolicyDirectory(ignored));
        for (String forbidden : List.of("config\n", "config/quality\n", "other\nconfig\n", "config/quality\r\n")) {
            assertTrue(excludesPolicyDirectory(forbidden), forbidden);
        }
        assertFalse(excludesPolicyDirectory("# config\nother\n"));
        for (String name : List.of(THRESHOLD, DECISION, PUBLICATION)) {
            assertTrue(Files.isRegularFile(policies.resolve(name + ".json")), name);
        }
    }

    @Test
    void gradleUsesOneExecutionSourceAndCurrentJavaVerifiers() throws Exception {
        String app = Files.readString(root.resolve("app/build.gradle"));
        assertTrue(app.contains("config/quality/" + THRESHOLD + ".json"));
        assertTrue(app.contains("warmupIterations = latencyExecution.warmupIterations"));
        String task = regressionTask();
        for (String required : List.of("config/quality/" + THRESHOLD + ".json", "config/quality/" + DECISION + ".json",
                "testJmhMoreWarmupPolicy", "tasks.register('verifyJmhRegression', JavaExec)",
                "mainClass = 'de.regelsuche.quality.jmh.JmhRegressionV3Main'", "JavaLanguageVersion.of(25)",
                "':regelsuche-quality:classes'")) assertTrue(task.contains(required), required);
        assertFalse(task.contains("qualityVerificationPython"));
        assertFalse(task.contains("scripts/verify-jmh-regression-v3.py"));
        String publication = Files.readString(root.resolve("regelsuche-quality/build.gradle"));
        assertTrue(publication.substring(publication.indexOf("tasks.register('publishJmhBenchmark'"))
                .contains("config/quality/" + PUBLICATION + ".json"));
        String controls = taskBlock("def testJmhMoreWarmupPolicy =");
        assertTrue(controls.contains("dependsOn ':regelsuche-quality:test'"));
        assertFalse(controls.contains("Exec)"));
        assertFalse(controls.contains("qualityVerificationPython"));
        assertFalse(controls.contains("scripts/test-jmh-more-warmup-policy.py"));
    }

    private ArrayNode rows(int warmups) throws Exception {
        var rows = JSON.createArrayNode();
        for (var declared : policy("jmh-regression-policy-v2").required("benchmarks")) {
            var row = rows.addObject();
            row.put("jmhVersion", "1.36").put("benchmark", declared.required("benchmark").textValue())
                    .put("mode", "avgt").put("threads", 1).put("forks", 1).put("jdkVersion", "25.0.4")
                    .put("warmupIterations", warmups).put("warmupTime", "1 s").put("warmupBatchSize", 1)
                    .put("measurementBatchSize", 1).put("measurementIterations", 3).put("measurementTime", "1 s");
            double baseline = declared.required("baselineScore").doubleValue();
            row.putObject("primaryMetric").put("score", baseline / 2).put("scoreError", baseline / 100)
                    .put("scoreUnit", declared.required("unit").textValue());
            row.putObject("secondaryMetrics");
        }
        return rows;
    }

    private JsonNode regression(ArrayNode rows, boolean historical, String expected) throws Exception {
        Path result = temporary.resolve("result.json");
        Path report = temporary.resolve("report.json");
        JSON.writeValue(result.toFile(), rows);
        String[] args = {root.toString(), result.toString(),
                policies.resolve((historical ? "jmh-regression-policy-v2" : THRESHOLD) + ".json").toString(),
                policies.resolve((historical ? "jmh-regression-decision-policy-v3" : DECISION) + ".json").toString(),
                report.toString(), temporary.resolve("report.md").toString()};
        if (expected.equals("PASSED")) assertDoesNotThrow(() -> JmhRegressionV3Main.main(args));
        else assertThrows(IllegalStateException.class, () -> JmhRegressionV3Main.main(args));
        assertTrue(Files.isRegularFile(report));
        var document = JSON.readTree(report.toFile());
        assertEquals(expected, document.required("status").textValue());
        return document;
    }

    private JsonNode policy(String name) throws Exception {
        return JSON.readTree(policies.resolve(name + ".json").toFile());
    }

    private String regressionTask() throws Exception { return taskBlock("def verifyJmhRegression ="); }

    private static boolean excludesPolicyDirectory(String source) {
        return source.lines().map(String::strip)
                .anyMatch(line -> line.equals("config") || line.startsWith("config/quality"));
    }

    private String taskBlock(String marker) throws Exception {
        String source = Files.readString(root.resolve("gradle/quality-gates.gradle"));
        int start = source.indexOf(marker);
        assertTrue(start >= 0, marker);
        int end = source.indexOf("\ndef ", start + marker.length());
        return source.substring(start, end < 0 ? source.length() : end);
    }

    private static List<String> shellWords(String line) {
        var tokenizer = new CopyWords();
        for (int i = 0; i < line.length(); i++) {
            if (!tokenizer.accept(line.charAt(i))) break;
        }
        return tokenizer.finish();
    }

    /** Bounded shell-form COPY reader: quoting and escapes belong to one token state. */
    private static final class CopyWords {
        private final List<String> words = new ArrayList<>();
        private final StringBuilder word = new StringBuilder();
        private char quote;
        private boolean escaped;
        private boolean started;

        private boolean accept(char character) {
            if (escaped) {
                appendEscaped(character);
                return true;
            }
            if (character == '\\' && quote != '\'') {
                escaped = true;
                started = true;
                return true;
            }
            if (quote != 0) {
                if (character == quote) quote = 0;
                else word.append(character);
                return true;
            }
            return acceptUnquoted(character);
        }

        private void appendEscaped(char character) {
            if (quote == '"' && character != '"' && character != '\\') word.append('\\');
            word.append(character);
            escaped = false;
        }

        private boolean acceptUnquoted(char character) {
            if (character == '#') return false;
            if (character == '\'' || character == '"') {
                quote = character;
                started = true;
            } else if (Character.isWhitespace(character)) {
                finishWord();
            } else {
                word.append(character);
                started = true;
            }
            return true;
        }

        private void finishWord() {
            if (started) words.add(word.toString());
            word.setLength(0);
            started = false;
        }

        private List<String> finish() {
            assertEquals(0, quote, "unterminated Docker COPY quote");
            assertFalse(escaped, "unterminated Docker COPY escape");
            finishWord();
            return words;
        }
    }
}
