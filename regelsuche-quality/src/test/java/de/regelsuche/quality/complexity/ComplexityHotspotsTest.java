package de.regelsuche.quality.complexity;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.util.JavacTask;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

class ComplexityHotspotsTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final LocalDate DATE = LocalDate.of(2026, 11, 14);
    @TempDir Path directory;

    @Test
    @EnabledIfSystemProperty(named = "regelsuche.complexityResult", matches = ".+")
    void evaluatesCheckoutPolicyAgainstExtractorOutput() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot", "..")).toAbsolutePath().normalize();
        Path input = root.resolve(System.getProperty("regelsuche.complexityResult"));
        Path output = root.resolve("regelsuche-quality/target/reports/quality/complexity");
        ComplexityHotspotReportMain.main(new String[] {
            input.toString(), root.resolve("config/quality/complexity-hotspots.json").toString(), output.toString()
        });
        var report = JSON.readTree(output.resolve("complexity-hotspot-report.json").toFile());
        assertEquals("PASSED", report.get("status").textValue());
        assertTrue(report.get("currentHotspotCount").intValue() > 0);
    }

    @Test
    void matchesRetainedDecisionForEveryMethod() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot", ".."));
        var expected = JSON.readTree(root.resolve("ai-knowledge/baseline-history/2026-10-11-maind7ec8b51/complexity-hotspot-report.json").toFile());
        var policy = JSON.readTree(root.resolve("config/quality/complexity-hotspots.json").toFile());
        var measured = JSON.readTree(root.resolve(
            "ai-knowledge/baseline-history/2026-11-10-main-c267b7f/main-native-complexity.json").toFile());
        var report = ComplexityHotspotReportMain.evaluate(measured, policy, DATE);
        // Parser simplification exposed this unchanged main method in the current top ten.
        // It is absent from the archived rankings, so only sorted retired-baseline metadata grows.
        ((ArrayNode) expected.path("retiredOrNoLongerTopHotspots")).insert(2, JSON.createObjectNode()
            .put("sourceFile", "regelsuche-core/src/main/java/de/regelsuche/value/ExprValueFactory.java")
            .put("type", "de.regelsuche.value.ExprValueFactory")
            .put("signature", "private ExprValue fromExprRecursive(Expr expression, IdentityHashMap<Expr,ExprValue> valuesBySyntax)")
            .put("cyclomaticComplexity", 18).put("cognitiveComplexity", 34).put("maxNestingDepth", 6));
        assertEquals(expected, report);
    }

    @Test
    void enforcesBothLimitsAndIncludesAnUnqualifiedViolationInBothReports() throws Exception {
        ObjectNode policy = policy();
        var measurement = measurement();
        var method = (ObjectNode) measurement.at("/codeComplexity/topCognitiveMethods/0");
        method.put("cognitiveComplexity", 12).put("cyclomaticComplexity", 11);
        assertEquals("PASSED", ComplexityHotspotReportMain.evaluate(measurement, policy, DATE).get("status").asText());
        method.put("cyclomaticComplexity", 12);
        Path raw = directory.resolve("raw.json");
        Path limits = directory.resolve("policy.json");
        JSON.writeValue(raw.toFile(), measurement);
        JSON.writeValue(limits.toFile(), policy);
        assertThrows(IllegalStateException.class, () -> ComplexityHotspotReportMain.main(new String[] {
            raw.toString(), limits.toString(), directory.toString()
        }));
        var report = JSON.readTree(directory.resolve("complexity-hotspot-report.json").toFile());
        assertEquals("FAILED", report.path("status").asText());
        assertEquals("WORSENED", report.at("/changes/0/status").asText());
        assertEquals(2, report.at("/changes/0/cyclomaticIncrease").intValue());
        var markdown = Files.readString(directory.resolve("complexity-hotspot-report.md"));
        assertTrue(markdown.contains(report.at("/violations/0").asText()));
    }

    @Test
    void preservesEscapedUnicodeInTheVersionedJson() throws Exception {
        var raw = measurement();
        ((ObjectNode) raw.at("/codeComplexity/topCognitiveMethods/0")).put("type", "AΩ𝕩");
        Path input = directory.resolve("input.json");
        Path limits = directory.resolve("policy.json");
        JSON.writeValue(input.toFile(), raw);
        JSON.writeValue(limits.toFile(), policy());
        ComplexityHotspotReportMain.main(new String[] {input.toString(), limits.toString(), directory.toString()});
        String json = Files.readString(directory.resolve("complexity-hotspot-report.json"));
        assertTrue(json.contains("A\\u03a9\\ud835\\udd69"), json);
    }

    @Test
    void newHotspotNeedsAnUnexpiredExactExceptionAndBothCeilings() {
        var raw = measurement();
        var current = (ObjectNode) raw.at("/codeComplexity/topCognitiveMethods/0");
        current.put("signature", "newMethod()");
        var policy = policy();
        var failures = ComplexityHotspotReportMain.evaluate(raw, policy, DATE);
        assertEquals("NEW_HOTSPOT", failures.at("/changes/0").get("status").asText());
        assertEquals(1, failures.get("retiredOrNoLongerTopHotspots").size());
        var exception = policy.putArray("exceptions").addObject();
        exception.put("id", "debt-1").put("sourceFile", "A.java").put("signature", "newMethod()")
            .put("maximumCognitiveComplexity", 10).put("maximumCyclomaticComplexity", 10)
            .put("rationale", "control").put("expiresOn", DATE.toString());
        assertEquals("PASSED", ComplexityHotspotReportMain.evaluate(raw, policy, DATE).get("status").asText());
        exception.put("maximumCognitiveComplexity", 9);
        assertEquals("FAILED", ComplexityHotspotReportMain.evaluate(raw, policy, DATE).get("status").asText());
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(raw, policy, DATE.plusDays(1)));
        policy.withArray("exceptions").add(exception.deepCopy());
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(raw, policy, DATE));
    }

    @Test
    void rejectsMissingRankingsAndConflictingMeasurements() {
        var raw = measurement();
        var policy = policy();
        raw.withObject("/codeComplexity").withArray("topCyclomaticMethods").removeAll();
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(raw, policy, DATE));
        raw.withObject("/codeComplexity").withArray("topCyclomaticMethods").add(method().put("cognitiveComplexity", 9));
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(raw, policy, DATE));
        var duplicate = method();
        policy.withArray("baselineHotspots").add(duplicate);
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(measurement(), policy, DATE));
    }

    @Test
    void relocationRetainsBothOriginalCeilingsAndDoesNotAuthorizeANewMethod() {
        var policy = policy();
        addRelocation(policy);
        var raw = measurement();
        var moved = (ObjectNode) raw.at("/codeComplexity/topCognitiveMethods/0");
        moved.put("sourceFile", "B.java").put("type", "B").put("signature", "movedMethod()");
        var accepted = ComplexityHotspotReportMain.evaluate(raw, policy, DATE);
        assertEquals("PASSED", accepted.path("status").asText());
        assertEquals("A.java|method()", accepted.at("/changes/0/relocatedFrom").asText());
        assertEquals(10, accepted.at("/changes/0/baseline/cognitiveComplexity").intValue());
        assertEquals("A.java", accepted.at("/changes/0/baseline/sourceFile").asText());
        moved.put("cognitiveComplexity", 13);
        assertEquals("WORSENED", ComplexityHotspotReportMain.evaluate(raw, policy, DATE).at("/changes/0/status").asText());
        moved.put("cognitiveComplexity", 10).put("cyclomaticComplexity", 12);
        assertEquals("FAILED", ComplexityHotspotReportMain.evaluate(raw, policy, DATE).path("status").asText());
        moved.put("cyclomaticComplexity", 10).put("signature", "unrelatedMethod()");
        assertEquals("NEW_HOTSPOT", ComplexityHotspotReportMain.evaluate(raw, policy, DATE).at("/changes/0/status").asText());
    }

    @Test
    void relocationDoesNotRewriteHistoricalDecisions() {
        var policy = policy();
        var before = ComplexityHotspotReportMain.evaluate(measurement(), policy, DATE);
        addRelocation(policy);
        assertEquals(before, ComplexityHotspotReportMain.evaluate(measurement(), policy, DATE));
    }

    @Test
    void rejectsMissingOwnersBaselinesAndAmbiguousRelocations() {
        var policy = policy();
        var relocation = addRelocation(policy);
        relocation.withObject("/from").put("signature", "unknown()");
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(measurement(), policy, DATE));
        relocation.withObject("/from").put("signature", "method()");
        relocation.withObject("/to").remove("type");
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(measurement(), policy, DATE));
        relocation.withObject("/to").put("type", "B");
        policy.withArray("methodRelocations").add(relocation.deepCopy());
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(measurement(), policy, DATE));
        policy.withArray("methodRelocations").remove(1);
        var second = method().put("sourceFile", "C.java").put("type", "C");
        policy.withArray("baselineHotspots").add(second);
        var collision = relocation.deepCopy();
        collision.withObject("/from").put("sourceFile", "C.java");
        policy.withArray("methodRelocations").add(collision);
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(measurement(), policy, DATE));
        policy.withArray("methodRelocations").remove(1);
        var raw = measurement();
        raw.withObject("/codeComplexity").withArray("topCognitiveMethods").add(
            method().put("sourceFile", "B.java").put("type", "B").put("signature", "movedMethod()"));
        assertThrows(IllegalArgumentException.class, () -> ComplexityHotspotReportMain.evaluate(raw, policy, DATE),
            "one baseline must not admit both the old method and its purported replacement");
    }

    @Test
    void checkoutRelocationTargetsHaveTheExactDeclaredOwnerAndSignature() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot", "..")).toAbsolutePath().normalize();
        var policy = JSON.readTree(root.resolve("config/quality/complexity-hotspots.json").toFile());
        var compiler = ToolProvider.getSystemJavaCompiler();
        for (var relocation : policy.withArray("methodRelocations")) {
            var target = relocation.path("to");
            Path source = root.resolve(target.path("sourceFile").asText()).normalize();
            assertTrue(source.startsWith(root) && Files.isRegularFile(source), "missing relocation target " + source);
            try (var manager = compiler.getStandardFileManager(null, null, null)) {
                var task = (JavacTask) compiler.getTask(null, manager, null, List.of("-proc:none"), null,
                    manager.getJavaFileObjects(source));
                int matches = 0;
                for (var unit : task.parse()) {
                    for (var declaration : unit.getTypeDecls()) {
                        if (!(declaration instanceof ClassTree type)
                            || !(unit.getPackageName() + "." + type.getSimpleName()).equals(target.path("type").asText())) continue;
                        for (var member : type.getMembers()) {
                            if (!(member instanceof MethodTree method)) continue;
                            String modifiers = method.getModifiers().toString().strip();
                            String parameters = method.getParameters().stream()
                                .map(parameter -> parameter.getType() + " " + parameter.getName())
                                .collect(Collectors.joining(", "));
                            String signature = (modifiers.isEmpty() ? "" : modifiers + " ") + method.getReturnType()
                                + " " + method.getName() + "(" + parameters + ")";
                            if (signature.equals(target.path("signature").asText())) matches++;
                        }
                    }
                }
                assertEquals(1, matches, "missing or ambiguous relocation target " + target);
            }
        }
    }

    private static ObjectNode addRelocation(ObjectNode policy) {
        var entry = policy.withArray("methodRelocations").addObject();
        entry.putObject("from").put("sourceFile", "A.java").put("signature", "method()");
        entry.putObject("to").put("sourceFile", "B.java").put("signature", "movedMethod()").put("type", "B");
        return entry.put("reason", "move without a new allowance");
    }

    private static ObjectNode policy() {
        var policy = JSON.createObjectNode().put("schema", "regelsuche.quality.complexity-hotspot-policy/v1")
            .put("allowedCognitiveIncrease", 2).put("allowedCyclomaticIncrease", 1);
        policy.putArray("baselineHotspots").add(method());
        return policy;
    }

    private static ObjectNode measurement() {
        var raw = JSON.createObjectNode();
        var code = raw.putObject("codeComplexity");
        var method = method();
        code.putArray("topCyclomaticMethods").add(method);
        code.putArray("topCognitiveMethods").add(method);
        return raw;
    }

    private static ObjectNode method() {
        return JSON.createObjectNode().put("sourceFile", "A.java").put("signature", "method()").put("type", "A")
            .put("cognitiveComplexity", 10).put("cyclomaticComplexity", 10).put("maxNestingDepth", 2);
    }
}
