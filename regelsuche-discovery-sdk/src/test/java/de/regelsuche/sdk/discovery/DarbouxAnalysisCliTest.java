package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.discovery.darboux.DarbouxAnalysisJson;
import de.regelsuche.sdk.discovery.cli.DiscoveryCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DarbouxAnalysisCliTest {
    @Test void theOrdinaryProviderCliAndTypedSdkReachLogarithmicIntegrals(@TempDir Path temp) throws Exception {
        String provider = DarbouxDomainProvider.class.getName();
        var catalog = DiscoveryDomainCatalog.load(getClass().getClassLoader(), Set.of(provider));
        assertTrue(catalog.find("darboux-planar", "v1").isPresent());
        assertTrue(catalog.find("darboux-analysis", "v1").isPresent());
        var root = Path.of(System.getProperty("regelsuche.repositoryRoot", "..")).toAbsolutePath().normalize();
        String input = Files.readString(root.resolve("docs/discovery/darboux-predator-prey-integral.json"), StandardCharsets.UTF_8);
        var request = DarbouxAnalysisJson.decodeRequest(input);
        var typed = RegelsucheDiscovery.forDomain(DarbouxDiscovery.analysisDomain(() -> false)).campaign("exact-integrals")
            .seed("predator-prey", request, "declared-exact-model").budget(DiscoveryBudgets.tiny()).run();
        assertTrue(typed.isConfirmed());
        var evidence = DarbouxDiscovery.analysisEvidence(typed);
        assertTrue(evidence.complete()); assertEquals(1, evidence.integrals().certificates().size());
        assertTrue(DarbouxDiscovery.verifyIdentities(evidence, request.limits(), () -> false).allValid());
        var cancelled = RegelsucheDiscovery.forDomain(DarbouxDiscovery.analysisDomain(() -> true)).campaign("cancelled-integrals")
            .seed("predator-prey", request, "declared-exact-model").budget(DiscoveryBudgets.tiny()).run();
        assertFalse(cancelled.isConfirmed()); assertEquals("CANCELLED", DarbouxDiscovery.analysisEvidence(cancelled).reason());
        Path requestFile = Files.writeString(temp.resolve("request.json"), input, StandardCharsets.UTF_8);
        Path evidenceFile = temp.resolve("evidence.json");
        var output = new ByteArrayOutputStream();
        assertEquals(0, DiscoveryCli.execute(new String[]{"run", provider, "darboux-analysis@v1", "predator-prey",
            requestFile.toString(), evidenceFile.toString(), "tiny"}, new PrintStream(output, true, StandardCharsets.UTF_8), getClass().getClassLoader()));
        String exported = Files.readString(evidenceFile, StandardCharsets.UTF_8);
        assertTrue(exported.contains("darbouxAnalysisRun")); assertTrue(exported.contains("sdk.provider.artifactSha256"));
    }
}
