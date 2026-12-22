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
        String latency = mavenLatencySource();
        assertLatencyBindings(latency);
        assertThrows(AssertionError.class, () -> assertLatencyBindings(
                latency.replace("required(\"execution\")", "required(\"baselineExecution\")")));
        assertThrows(AssertionError.class, () -> assertLatencyBindings(
                latency.replace(".warmupTime(TimeValue.fromString(execution.required(\"warmupTime\").textValue()))",
                        ".warmupTime(TimeValue.seconds(1))")));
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
    void mavenUsesOneExecutionSourceAndCurrentJavaVerifiers() throws Exception {
        String latency = mavenLatencySource();
        assertLatencyBindings(latency);
        assertDecisionBindings(latency);
        assertThrows(AssertionError.class, () -> assertDecisionBindings(
                latency.replace("JmhRegressionV3Main.main", "missingRegression")));
        assertThrows(AssertionError.class, () -> assertDecisionBindings(
                latency.replace("JmhPublicationMain.main", "missingPublication")));

        String pom = Files.readString(root.resolve("regelsuche-jmh/pom.xml")).replaceAll("\\s+", "");
        assertMavenOwner(pom);
        assertThrows(AssertionError.class, () -> assertMavenOwner(
                pom.replace("<goal>verify</goal>", "<goal>skip</goal>")));

        String workflow = Files.readString(root.resolve(".github/workflows/gradle.yml"));
        String job = sourceSection(workflow, "  jmh-verification:\n", "  sympy-runtime-verification:\n")
                .replaceAll("\\s+", " ");
        assertReplayBeforeMeasurement(job);
        assertThrows(AssertionError.class, () -> assertReplayBeforeMeasurement(
                job.replace("-Dtest=JmhWarmupMigrationTest,", "-Dtest=")));
    }

    private String mavenLatencySource() throws Exception {
        String source = Files.readString(root.resolve(
                "regelsuche-jmh/src/test/java/de/regelsuche/benchmark/ApplicationBenchmarksIT.java"));
        assertTrue(source.contains("ROOT.resolve(\"config/quality/" + THRESHOLD + ".json\")"));
        return sourceSection(source, "void measureLatencyAndApplyBothPublishedGates()",
                "void measureNormalizedAllocationForAllSixDeclaredBenchmarks()");
    }

    private static String sourceSection(String source, String start, String end) {
        int first = source.indexOf(start);
        assertTrue(first >= 0, start);
        int last = source.indexOf(end, first + start.length());
        assertTrue(last > first, end);
        return source.substring(first, last);
    }

    private static void assertLatencyBindings(String latency) {
        for (String required : List.of(
                "readTree(POLICY.toFile()).required(\"execution\")",
                ".forks(execution.required(\"forks\").intValue())",
                ".warmupIterations(execution.required(\"warmupIterations\").intValue())",
                ".measurementIterations(execution.required(\"measurementIterations\").intValue())",
                ".warmupTime(TimeValue.fromString(execution.required(\"warmupTime\").textValue()))",
                ".measurementTime(TimeValue.fromString(execution.required(\"measurementTime\").textValue()))",
                ".shouldFailOnError(true)",
                ".resultFormat(ResultFormatType.JSON).result(raw.toString())",
                "Files.deleteIfExists(raw)",
                "new Runner(options.build()).run()")) {
            assertTrue(latency.contains(required), required);
        }
        assertTrue(latency.indexOf("Files.deleteIfExists(raw)") < latency.indexOf("new Runner(options.build()).run()"));
    }

    private static void assertDecisionBindings(String latency) {
        for (String required : List.of(
                "JmhRegressionV3Main.main(new String[]{ROOT.toString(), raw.toString(), POLICY.toString(),",
                "ROOT.resolve(\"config/quality/jmh-regression-decision-policy-more-warmup-v1.json\")",
                "JmhPublicationMain.main(new String[]{raw.toString(),",
                "ROOT.resolve(\"config/quality/jmh-baseline-more-warmup-v1.json\")",
                "assertAll(\"independent decisions over the original latency measurement\"")) {
            assertTrue(latency.contains(required), required);
        }
        int measurement = latency.indexOf("new Runner(options.build()).run()");
        assertTrue(measurement >= 0);
        assertTrue(latency.indexOf("JmhRegressionV3Main.main") > measurement);
        assertTrue(latency.indexOf("JmhPublicationMain.main") > measurement);
        assertFalse(latency.contains("ProcessBuilder"));
        assertFalse(latency.contains(".py"));
    }

    private static void assertMavenOwner(String pom) {
        for (String required : List.of(
                "<id>measure-and-verify-application-benchmarks</id>",
                "<goals><goal>integration-test</goal><goal>verify</goal></goals>",
                "<test>de.regelsuche.benchmark.ApplicationBenchmarksIT</test>",
                "<skipTests>false</skipTests>",
                "<failIfNoTests>true</failIfNoTests>",
                "<failIfNoSpecifiedTests>true</failIfNoSpecifiedTests>",
                "<regelsuche.repositoryRoot>${maven.multiModuleProjectDirectory}</regelsuche.repositoryRoot>",
                "<regelsuche.jmh.output>${project.build.directory}/reports/jmh</regelsuche.jmh.output>")) {
            assertTrue(pom.contains(required), required);
        }
    }

    private static void assertReplayBeforeMeasurement(String job) {
        String replay = "mvn --batch-mode --no-transfer-progress -pl regelsuche-quality -Dtest=JmhWarmupMigrationTest,JmhRegressionV3VerifierTest,JmhRegressionV3CliParityTest,JmhPublicationTest,JmhAllocationReportMainTest,SympyFactorizationReportTest verify";
        String measure = "mvn --batch-mode --no-transfer-progress --fail-at-end -Pjmh-qualification -pl regelsuche-jmh,regelsuche-sympy-jmh -am -DskipTests verify";
        assertTrue(job.contains("java-version: '25'"));
        assertTrue(job.contains(replay), replay);
        assertTrue(job.contains(measure), measure);
        assertTrue(job.indexOf(replay) < job.indexOf(measure));
        assertFalse(job.contains("continue-on-error"));
        assertFalse(job.contains("./gradlew"));
        assertFalse(job.contains("qualityVerificationPython"));
        assertFalse(job.contains("scripts/verify-jmh-regression-v3.py"));
        assertFalse(job.contains("scripts/test-jmh-more-warmup-policy.py"));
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

    private static boolean excludesPolicyDirectory(String source) {
        return source.lines().map(String::strip)
                .anyMatch(line -> line.equals("config") || line.startsWith("config/quality"));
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
