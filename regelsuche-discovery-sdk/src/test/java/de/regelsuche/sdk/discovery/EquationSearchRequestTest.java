package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.json.JsonReader;
import de.regelsuche.math.algorithms.scientific.ActivationMode;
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
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EquationSearchRequestTest {
    private static String sample() {
        return IntStream.range(0, 24).mapToObj(i -> i + "," + (2 * i + 3)).collect(Collectors.joining("\n"));
    }

    @Test void catalogMatchesEveryProfileAndMode() {
        var doc = new JsonReader(EquationSearchRequest.catalogJson()).readObject();
        assertEquals(SearchCapability.values().length, ((List<?>) doc.get("capabilities")).size());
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
