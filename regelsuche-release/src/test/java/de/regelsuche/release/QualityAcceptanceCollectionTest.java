package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Comparator;
import org.junit.jupiter.api.io.TempDir;

class QualityAcceptanceCollectionTest {
    static final ObjectMapper JSON = new ObjectMapper();
    @TempDir Path root;

    void assemble() throws Exception {
        Path checkout = Path.of("..").toAbsolutePath();
        try (var zip = new ZipFile(Path.of(getClass().getResource("/quality-collection/synthetic-reports.zip").toURI()).toFile())) {
            var entries = JSON.readTree(zip.getInputStream(zip.getEntry("inputs.json")));
            for (var input : entries.properties()) {
                Path destination = root.resolve(input.getKey());
                Files.createDirectories(destination.getParent());
                var ref = input.getValue();
                if (ref.has("source")) Files.copy(checkout.resolve(ref.required("source").textValue()), destination);
                else try (var bytes = zip.getInputStream(zip.getEntry("reports/" + ref.required("fixture").textValue()))) {
                    Files.copy(bytes, destination);
                }
            }
        }
        bindSyntheticVisualReports();
    }

    private void bindSyntheticVisualReports() throws Exception {
        Path screenshots = root.resolve("app/src/e2eTest/resources/screenshots");
        var policy = JSON.readTree(screenshots.resolve("visual-regression-policy.json").toFile());
        for (var entry : policy.required("baselines").properties()) {
            String name = entry.getKey().replaceFirst("\\.png$", "");
            Path report = root.resolve("build/reports/visual-regression/" + name + ".comparison.json");
            var comparison = (ObjectNode) JSON.readTree(report.toFile());
            // These reports are synthetic fixtures, paired with the checkout's current baseline bytes.
            comparison.put("baselineSha256", sha256(screenshots.resolve("baseline/" + entry.getKey())));
            comparison.put("actualSha256", sha256(report.resolveSibling(name + ".actual.png")));
            JSON.writeValue(report.toFile(), comparison);
        }
    }

    private static String sha256(Path path) throws Exception {
        return "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
    }

    @Test void retainsAllOriginalPolicyAndResultBytesWithoutReevaluatingTheDecisions() throws Exception {
        assemble();
        Path output = Path.of("build/reports/quality/captured");
        var index = collectHistorical(root, output, identity());
        assertEquals("COMPLETE", index.required("completeness").asText(), index.required("problems")::toString);
        var policy = JSON.readTree(root.resolve("app/src/e2eTest/resources/screenshots/visual-regression-policy.json").toFile());
        var expectedComparisons = policy.required("baselines").propertyStream().map(entry ->
            "build/reports/visual-regression/" + entry.getKey().replaceFirst("\\.png$", ".comparison.json")).collect(Collectors.toSet());
        var retainedComparisons = index.required("sections").required("visual").required("outcomes").valueStream()
            .map(row -> row.required("sourcePath").asText()).collect(Collectors.toSet());
        assertEquals(expectedComparisons, retainedComparisons);
        for (var entry : index.required("files")) {
            assertEquals(-1, Files.mismatch(root.resolve(entry.required("sourcePath").asText()),
                root.resolve(output).resolve(entry.required("path").asText())));
        }
    }

    @TestFactory List<DynamicTest> replaysAllHistoricalCollectionControls() throws Exception {
        assemble();
        Path policy = root.resolve("app/src/e2eTest/resources/screenshots/visual-regression-policy.json");
        try (var historical = getClass().getResourceAsStream("/quality-collection/historical-visual-regression-policy.json")) {
            Files.copy(historical, policy, StandardCopyOption.REPLACE_EXISTING);
        }
        List<DynamicTest> tests = new ArrayList<>();
        Path cases = Path.of(getClass().getResource("/quality-collection/historical-collection-controls.zip").toURI());
        try (var zip = new ZipFile(cases.toFile())) {
            for (var control : JSON.readTree(zip.getInputStream(zip.getEntry("cases.json")))) {
                tests.add(DynamicTest.dynamicTest(control.required("name").asText(), () -> {
                    Path destination = Path.of("build/reports/quality/native-control-output");
                    Map<Path,byte[]> originals = new HashMap<>();
                    try (var changes = new ZipFile(cases.toFile())) {
                        for (var name : control.required("missing")) {
                            Path path = root.resolve(name.textValue());
                            originals.put(path, Files.readAllBytes(path));
                            Files.delete(path);
                        }
                        for (var name : control.required("redirected")) {
                            Path path = root.resolve(name.textValue());
                            originals.put(path, Files.readAllBytes(path));
                            Files.delete(path);
                            Files.createSymbolicLink(path, root.getParent().resolve("unavailable-source"));
                        }
                        for (var entry : control.required("changed").properties()) {
                            Path path = root.resolve(entry.getKey());
                            originals.put(path, Files.readAllBytes(path));
                            try (var bytes = changes.getInputStream(changes.getEntry("changes/" + entry.getValue().textValue()))) {
                                Files.write(path, bytes.readAllBytes());
                            }
                        }
                        var result = collectHistorical(root, destination, identity());
                        assertEquals(control.required("completeness"), result.required("completeness"), result::toString);
                        for (var entry : control.required("sections").properties())
                            assertEquals(entry.getValue(), result.required("sections").required(entry.getKey()).required("availability"), entry.getKey());
                        var outcomes = JSON.createObjectNode();
                        for (var entry : result.required("sections").properties()) {
                            for (var outcome : entry.getValue().required("outcomes"))
                                outcomes.withArray(entry.getKey()).add(outcome.required("value").textValue());
                        }
                        assertEquals(control.required("outcomes"), outcomes);
                    } finally {
                        for (var entry : originals.entrySet()) {
                            Files.deleteIfExists(entry.getKey());
                            Files.write(entry.getKey(), entry.getValue());
                        }
                        if (Files.exists(root.resolve(destination))) {
                            try (var files = Files.walk(root.resolve(destination))) {
                                for (var file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
                            }
                        }
                    }
                }));
            }
        }
        return tests;
    }

    @Test void existingDestinationsAndSymbolicOutputParentsAreRejected() throws Exception {
        Path target = Path.of("build/reports/quality/captured");
        Files.createDirectories(root.resolve(target));
        assertThrows(java.nio.file.FileAlreadyExistsException.class,
            () -> collectHistorical(root, target, identity()));
        Path link = target.resolveSibling("link");
        Files.createSymbolicLink(root.resolve(link), root.getParent());
        assertThrows(IllegalArgumentException.class, () -> collectHistorical(root, link.resolve("escape"), identity()));
    }

    @Test void rejectsAHistoryBenchmarkCountThatWrapsToTheActualCount() throws Exception {
        assemble();
        Path path = root.resolve("build/reports/quality/jmh-history/history.json");
        var history = (ObjectNode) JSON.readTree(path.toFile());
        history.put("benchmarkCount", wrappedCount(history, "benchmarkCount"));
        JSON.writeValue(path.toFile(), history);

        assertUnavailableSection("history");
    }

    @Test void rejectsAVisualBaselineLengthThatWrapsToTheRealLength() throws Exception {
        assemble();
        Path path = root.resolve("app/src/e2eTest/resources/screenshots/visual-regression-policy.json");
        var policy = JSON.readTree(path.toFile());
        var baseline = (ObjectNode) policy.required("baselines").elements().next();
        baseline.put("byteLength", wrappedCount(baseline, "byteLength"));
        JSON.writeValue(path.toFile(), policy);

        assertUnavailableSection("visual");
    }

    private void assertUnavailableSection(String section) throws Exception {
        var captured = collectHistorical(root, Path.of("build/reports/quality/wrapped-count"), identity());
        assertEquals("INCOMPLETE", captured.required("completeness").asText());
        assertEquals("UNAVAILABLE", captured.required("sections").required(section).required("availability").asText());
    }

    private static BigInteger wrappedCount(ObjectNode object, String field) {
        return object.required(field).bigIntegerValue().add(BigInteger.ONE.shiftLeft(Long.SIZE));
    }

    private static ObjectNode collectHistorical(Path root, Path output, ObjectNode checkout) throws Exception {
        try (var stream = QualityAcceptanceCollectionTest.class.getResourceAsStream("/quality-collection/gradle-v1-retention-map.json")) {
            var plan = (ObjectNode) JSON.readTree(stream);
            plan.putObject("layout")
                .put("historyDirectory", "build/reports/quality/jmh-history/")
                .put("inventoryDirectory", "build/reports/quality/supply-chain/")
                .put("scanPolicy", "config/quality/supply-chain-vulnerability-policy.json")
                .put("visualReportDirectory", "build/reports/visual-regression/")
                .put("httpReport", "app/build/test-results/test/TEST-de.regelsuche.web.WebWorkbenchServerRequestLimitTest.xml");
            return QualityAcceptanceCollection.collect(root, output, checkout, plan);
        }
    }

    @Test void liveCollectorRejectsLegacyBuildOutputs() throws Exception {
        assemble();
        var result = QualityAcceptanceCollection.collect(root, Path.of("build/reports/quality/maven-rejection"), identity());
        assertEquals("INCOMPLETE", result.required("completeness").asText());
        assertEquals("UNAVAILABLE", result.required("sections").required("coverage").required("availability").asText());
        assertEquals("UNAVAILABLE", result.required("sections").required("http").required("availability").asText());
    }

    @Test void liveCollectorReadsTheActualMavenRequestLimitSuite() throws Exception {
        assemble();
        Path target = root.resolve("app/target/surefire-reports/TEST-de.regelsuche.web.WebWorkbenchServerRequestLimitTest.xml");
        Files.createDirectories(target.getParent());
        Files.copy(root.resolve("app/build/test-results/test/" + target.getFileName()), target);
        var result = QualityAcceptanceCollection.collect(root, Path.of("build/reports/quality/maven-http"), identity());
        assertEquals("RETAINED", result.required("sections").required("http").required("availability").asText());
        assertTrue(result.required("files").valueStream().anyMatch(row ->
            row.required("sourcePath").asText().equals(root.relativize(target).toString())));
    }


    @Test void liveCollectorRetainsVisualImageAuthorityAndRejectsBrokenPolicy() throws Exception {
        assemble();
        Path checkout = Path.of("..").toAbsolutePath();
        String policyPath = "config/quality/container-image-policy.json";
        List<String> authorities = List.of(policyPath, "pom.xml", "regelsuche-browser-tests/pom.xml",
            "regelsuche-browser-tests/src/test/java/de/regelsuche/browser/BrowserSuiteContainerIT.java",
            "app/src/e2eTest/java/de/regelsuche/e2e/VisualRegressionContractTest.java");
        for (String relative : authorities) {
            Path destination = root.resolve(relative);
            Files.createDirectories(destination.getParent());
            Files.copy(checkout.resolve(relative), destination, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.deleteIfExists(root.resolve("Dockerfile.visual-regression"));
        Path validOutput = Path.of("build/reports/quality/visual-authority-valid");
        var valid = QualityAcceptanceCollection.collect(root, validOutput, identity());
        for (String relative : authorities) {
            var retained = valid.required("files").valueStream()
                .filter(row -> relative.equals(row.required("sourcePath").asText()))
                .findFirst().orElseThrow();
            assertEquals(-1, Files.mismatch(root.resolve(relative),
                root.resolve(validOutput).resolve(retained.required("path").asText())));
            assertFalse(valid.required("problems").valueStream().anyMatch(row ->
                relative.equals(row.required("path").asText())));
        }

        assertFalse(valid.required("sections").required("visual").required("supportFiles").valueStream()
            .anyMatch(node -> "Dockerfile.visual-regression".equals(node.asText())));
        Path browserPom = root.resolve("regelsuche-browser-tests/pom.xml");
        Files.delete(browserPom);
        var incomplete = QualityAcceptanceCollection.collect(root,
            Path.of("build/reports/quality/visual-authority-no-browser-pom"), identity());
        assertTrue(incomplete.required("problems").valueStream().anyMatch(row ->
            "visual".equals(row.required("section").asText()) &&
            "regelsuche-browser-tests/pom.xml".equals(row.required("path").asText())));
        Files.copy(checkout.resolve("regelsuche-browser-tests/pom.xml"), browserPom);
        Path policyFile = root.resolve(policyPath);
        var original = (ObjectNode) JSON.readTree(policyFile.toFile());
        var wrongSchema = original.deepCopy().put("schema", "unsupported");
        var emptyInventory = original.deepCopy();
        emptyInventory.putObject("files");
        var emptyPins = original.deepCopy();
        ((ObjectNode) emptyPins.required("files")).putArray("Dockerfile.visual-regression");
        var numericPin = original.deepCopy();
        ((ObjectNode) numericPin.required("files")).putArray("Dockerfile.visual-regression").add(123);
        var blankKey = original.deepCopy();
        blankKey.putObject("files").putArray(" ").add("example/image:1.2.3");
        int control = 0;
        for (var invalid : List.of(wrongSchema, emptyInventory, emptyPins, numericPin, blankKey)) {
            JSON.writeValue(policyFile.toFile(), invalid);
            var rejected = QualityAcceptanceCollection.collect(root,
                Path.of("build/reports/quality/visual-authority-invalid-" + control++), identity());
            assertEquals("INCOMPLETE", rejected.required("completeness").asText());
            assertTrue(rejected.required("problems").valueStream().anyMatch(row ->
                "visual".equals(row.required("section").asText()) &&
                policyPath.equals(row.required("path").asText())));
        }
        Files.delete(policyFile);
        var missing = QualityAcceptanceCollection.collect(root,
            Path.of("build/reports/quality/visual-authority-missing"), identity());
        assertTrue(missing.required("problems").valueStream().anyMatch(row ->
            "visual".equals(row.required("section").asText()) &&
            policyPath.equals(row.required("path").asText())));
        assertFalse(missing.required("files").valueStream().anyMatch(row ->
            policyPath.equals(row.required("sourcePath").asText())));
    }

    private static com.fasterxml.jackson.databind.node.ObjectNode identity() {
        return JSON.createObjectNode().put("revision", "a".repeat(40)).put("tree", "b".repeat(40)).put("trackedChangesPresent", false);
    }
}
