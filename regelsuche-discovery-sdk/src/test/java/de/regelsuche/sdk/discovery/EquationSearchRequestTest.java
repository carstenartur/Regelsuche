package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.json.JsonReader;
import de.regelsuche.math.algorithms.scientific.ActivationMode;
import de.regelsuche.math.algorithms.scientific.FormulaConstant;
import de.regelsuche.math.algorithms.scientific.FormulaLanguage;
import de.regelsuche.math.algorithms.scientific.FormulaOperator;
import de.regelsuche.math.algorithms.scientific.SearchCapability;
import de.regelsuche.math.algorithms.scientific.SearchPhase;
import de.regelsuche.math.algorithms.scientific.SearchProfile;
import de.regelsuche.sdk.discovery.cli.DiscoveryCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EquationSearchRequestTest {
    private static String sample() {
        return IntStream.range(0, 24).mapToObj(i -> i + "," + (2 * i + 3)).collect(Collectors.joining("\n"));
    }

    @Test void savedFormellaborJobsRunWithoutAnHttpServer(@TempDir Path temp) throws Exception {
        var job = """
                {"profile":"STANDARD","cpuMillis":1200,"positiveRealReciprocals":false,
                 "overrides":{},"allowedOperators":["ADD","MULTIPLY"],"allowedConstants":[],
                 "data":"%s"}
                """.formatted(sample().replace("\n", "\\n"));
        var file = Files.writeString(temp.resolve("job.json"), job, StandardCharsets.UTF_8);
        var bytes = new ByteArrayOutputStream();
        try (var stream = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            var loader = getClass().getClassLoader();
            var args = new String[]{"scientific", "run", file.toString()};
            assertEquals(0, DiscoveryCli.execute(args, stream, loader));
            var answer = new JsonReader(bytes.toString(StandardCharsets.UTF_8)).readObject();
            assertEquals(List.of("ADD", "MULTIPLY"), answer.get("allowedOperators"));
            assertEquals(List.of(), answer.get("allowedConstants"));
            assertTrue(answer.get("formula").toString().contains("x0"));
            for (var invalid : List.of(job.replace("1200", "1200.001"), job.replace("1200", "2100"),
                    job.replace("[]", "[[]]"), job.replace("allowedConstants", "unknown"), " ".repeat(524289))) {
                Files.writeString(file, invalid, StandardCharsets.UTF_8);
                assertNotEquals(0, DiscoveryCli.execute(args, stream, loader));
            }
        }
    }

    @Test void catalogMatchesEveryProfileAndMode() {
        var doc = new JsonReader(EquationSearchRequest.catalogJson()).readObject();
        assertEquals(SearchCapability.values().length, ((List<?>) doc.get("capabilities")).size());
        assertEquals(List.of("ADD", "SUBTRACT", "MULTIPLY", "DIVIDE", "SIN", "COS", "TAN", "LOG", "EXP"),
                doc.get("erbenchPreset"));
        assertTrue(((List<?>) doc.get("operators")).containsAll((List<?>) doc.get("erbenchPreset")));
        assertTrue(((List<?>) doc.get("constants")).containsAll(List.of("PI", "E", "SQRT_TWO")));
        assertTrue(((List<?>) doc.get("capabilities")).stream()
                .allMatch(cap -> ((Map<?, ?>) cap).get("titleDe") instanceof String title && !title.isBlank()));
        var profiles = (List<?>) doc.get("profiles");
        assertEquals(SearchProfile.values().length, profiles.size());
        for (var item : profiles) {
            var profile = (Map<?, ?>) item;
            var expected = SearchProfile.valueOf((String) profile.get("name")).modes();
            expected.forEach((key, mode) -> assertEquals(mode.name(),
                    ((Map<?, ?>) profile.get("defaults")).get(key.name())));
        }
    }

    @Test void explicitDisableHasPrecedenceAndAliasesCannotConflict() {
        var req = EquationSearchRequest.parse("standard", Map.of(
            "TRANSIENT_FITTING", "enabled", "robust-fitting", "DISABLED"), 100, 1000, false);
        assertEquals(ActivationMode.DISABLED, req.search().modes().get(SearchCapability.ROBUST_FITTING));
        assertThrows(IllegalArgumentException.class, () -> EquationSearchRequest.parse(
            "standard", Map.of("OUTPUT_POWERS", "AUTO", "output-powers", "DISABLED"), 50, 500, false));
        assertThrows(IllegalArgumentException.class, () -> req.fit(sample(), 23, 1));
        assertThrows(IllegalArgumentException.class, () -> req.fit(sample() + "\n1,2,3", 32, 2));
        assertThrows(IllegalArgumentException.class, () -> req.fit(sample() + "\nNaN,2", 32, 2));
        assertThrows(IllegalArgumentException.class, () -> req.fit("1,2", 32, 2));
    }

    @Test void disabledSignalAnalysisBlocksItsDependentStrategy() {
        var req = EquationSearchRequest.parse("standard", Map.of(
                "DYNAMIC_SIGNAL_DIAGNOSTICS", "enabled", "SIGNAL_DIAGNOSTICS", "disabled"), 1500, 5000, false);
        var decision = req.fit((sample() + "\n").repeat(5), 120, 1).plan().decisions().stream()
                .filter(d -> d.capability() == SearchCapability.DYNAMIC_SIGNAL_DIAGNOSTICS)
                .findFirst().orElseThrow();
        assertFalse(decision.active());
        assertTrue(decision.reason().contains("SIGNAL_DIAGNOSTICS"));
    }

    @Test void restrictedReportUsesTheExecutableTreeForAQuadraticModel() {
        var request = EquationSearchRequest.parse("standard", Map.of(), 2000, 5000, false)
                .withLanguage(Map.of("allowedOperators", List.of("ADD", "MULTIPLY")));
        var data = IntStream.range(-12, 12).mapToObj(i -> i + "," + (i * i + 2))
                .collect(Collectors.joining("\n"));
        var result = request.fit(data, 24, 1);
        var formula = result.bestFormula().orElseThrow();
        var report = new JsonReader(request.reportJson(result)).readObject();
        assertTrue(request.language().allows(formula));
        assertEquals(formula.expression(), report.get("formula"));
        assertEquals(27.0, formula.applyAsDouble(new double[]{5}), 1e-10);
        assertEquals(171.0, formula.applyAsDouble(new double[]{-13}), 1e-10);
    }

    @Test void reportIncludesMeasuredCountsAndCpuByProcedure() {
        var request = EquationSearchRequest.parse("standard", Map.of(), 2000, 5000, false);
        var result = request.fit(sample(), 24, 1);
        var doc = new JsonReader(request.reportJson(result)).readObject();
        var rows = (List<?>) doc.get("costs");
        assertFalse(rows.isEmpty());
        assertEquals(result.costs().size(), rows.size());
        for (int i = 0; i < rows.size(); i++) {
            var row = (Map<?, ?>) rows.get(i);
            var expected = result.costs().get(i);
            assertEquals(expected.procedure(), row.get("procedure"));
            assertEquals(expected.calls(), ((Number) row.get("calls")).longValue());
            assertEquals(expected.generated(), ((Number) row.get("generated")).longValue());
            assertEquals(expected.admitted(), ((Number) row.get("admitted")).longValue());
            assertEquals(expected.validated(), ((Number) row.get("validated")).longValue());
            assertEquals(expected.winner(), row.get("winner"));
            assertEquals(expected.cpuNanos(), ((Number) row.get("cpuNanos")).longValue());
        }
    }

    @Test void providerPlansImportBudgetsAndPreserveTheLegacyBasePortfolio() {
        for (String named : List.of("bidirectional", "recursive-structure,phase-blocks")) {
            var providers = de.regelsuche.discovery.scientific.EquationProviderPlan.named(named);
            var configured = de.regelsuche.discovery.scientific.EquationSearchConfiguration.standard()
                    .withProviders(providers).toBuilder().build();
            assertEquals(providers.budget(), configured.budget().work());
            assertEquals(7, configured.modes().values().stream().filter(mode -> mode == ActivationMode.ENABLED).count());
            for (var capability : SearchCapability.values()) {
                var expected = capability.phase() == SearchPhase.BASE ? ActivationMode.ENABLED : ActivationMode.DISABLED;
                assertEquals(expected, configured.modes().get(capability), capability.name());
            }
        }
    }

    @Test void headlessCommandUsesTheProfileAndRejectsConflictingSwitches(@TempDir Path temp) throws Exception {
        var file = Files.writeString(temp.resolve("data.csv"), sample(), StandardCharsets.UTF_8);
        var bytes = new ByteArrayOutputStream();
        try (var stream = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            var loader = getClass().getClassLoader();
            assertEquals(0, DiscoveryCli.execute(new String[] { "scientific", "list" }, stream, loader));
            assertEquals(EquationSearchRequest.catalogJson(), bytes.toString(StandardCharsets.UTF_8).strip());
            bytes.reset();
            assertEquals(0, DiscoveryCli.execute(new String[] { "scientific", "fit", file.toString(),
                    "--profile", "symbolic-regression", "--disable", "joint-scale" }, stream, loader));
            var doc = new JsonReader(bytes.toString(StandardCharsets.UTF_8)).readObject();
            assertEquals("SYMBOLIC_REGRESSION", doc.get("profile"));
            assertNotNull(doc.get("formula"));
            assertTrue(((List<?>) doc.get("decisions")).stream().map(Map.class::cast)
                    .anyMatch(d -> "JOINT_SCALE".equals(d.get("name")) && Boolean.FALSE.equals(d.get("active"))));
            assertEquals(1, DiscoveryCli.execute(new String[] { "scientific", "fit", file.toString(),
                    "--enable", "joint-scale", "--disable", "JOINT_SCALE" }, stream, loader));
        }
    }

    @Test void vocabularyKeepsUnspecifiedLimitsOpenAndRejectsDuplicateAliases() {
        var request = EquationSearchRequest.parse("standard", Map.of(), 2000, 5000, false);
        assertEquals(FormulaLanguage.unrestricted(), request.search().language());
        var preferred = request.withLanguage(Map.of("preferredOperators", List.of("sin", "TAN"),
                "allowedConstants", List.of("sqrt-two")));
        var language = preferred.search().language();
        assertEquals(Set.of(FormulaOperator.SIN, FormulaOperator.TAN), language.preferredOperators());
        assertEquals(FormulaLanguage.unrestricted().allowedOperators(), language.allowedOperators());
        assertEquals(Set.of(FormulaConstant.SQRT_TWO), language.allowedConstants());
        assertThrows(IllegalArgumentException.class, () -> request.withLanguage(Map.of(
                "allowedConstants", List.of("sqrt-two", "SQRT_TWO"))));
        assertThrows(IllegalArgumentException.class, () -> request.withLanguage(Map.of(
                "allowedOperators", List.of(), "preferredOperators", List.of("SIN"))));
        assertThrows(IllegalArgumentException.class, () -> request.withLanguage(Map.of("operators", List.of())));
    }

    @Test void commandPreservesRestrictionsAndChecksConflictingPreferences(@TempDir Path temp) throws Exception {
        var path = Files.writeString(temp.resolve("input.csv"), sample(), StandardCharsets.UTF_8).toString();
        var loader = getClass().getClassLoader();
        var bytes = new ByteArrayOutputStream();
        try (var stream = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            assertEquals(0, DiscoveryCli.execute(new String[]{"scientific", "fit", path,
                    "--allowed-operators", "multiply,add", "--preferred-operators", "add",
                    "--allowed-constants", "none"}, stream, loader));
            var result = new JsonReader(bytes.toString(StandardCharsets.UTF_8)).readObject();
            assertEquals(List.of("ADD", "MULTIPLY"), result.get("allowedOperators"));
            assertEquals(List.of("ADD"), result.get("preferredOperators"));
            assertEquals(List.of(), result.get("allowedConstants"));
            assertNotNull(result.get("formula"));
            for (String invalid : List.of("sin", "ADD,add", "unknown", "add,", "erbench")) {
                assertEquals(1, DiscoveryCli.execute(new String[]{"scientific", "fit", path,
                        "--allowed-operators", "add", "--preferred-operators", invalid}, stream, loader));
            }
            bytes.reset();
            assertEquals(0, DiscoveryCli.execute(new String[]{"scientific", "fit", path,
                    "--preferred-operators", "erbench"}, stream, loader));
            result = new JsonReader(bytes.toString(StandardCharsets.UTF_8)).readObject();
            assertFalse(result.containsKey("allowedOperators"));
            assertTrue(((List<?>) result.get("preferredOperators")).containsAll(List.of("TAN", "LOG")));
        }
    }

    @SuppressWarnings("deprecation")
    @Test void replacementPreservesTheSpecializedEntryPoint() {
        var x = new double[24][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i;
            y[i] = 2 * i + 3;
        }
        var previous = RegelsucheDiscovery.discoverEquationsWithOutputPowers(x, y);
        var current = RegelsucheDiscovery.equations().enable(SearchCapability.OUTPUT_POWERS)
                .build().discover(x, y).run().result();
        assertEquals(previous.ranked().stream().map(r -> r.model().expression()).toList(),
                current.ranked().stream().map(r -> r.model().expression()).toList());
    }
}
