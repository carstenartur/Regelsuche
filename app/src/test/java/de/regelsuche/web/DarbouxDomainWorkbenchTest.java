package de.regelsuche.web;

import de.regelsuche.application.discovery.DomainDiscoveryApplicationService;

import de.regelsuche.sdk.discovery.DarbouxDomainProvider;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DarbouxDomainWorkbenchTest {
    @Test void onlyHostEnabledDarbouxDomainRunsThroughTheOrdinaryWorkbench() throws Exception {
        var root = Path.of(System.getProperty("regelsuche.repositoryRoot", "..")).toAbsolutePath().normalize();
        String seed = Files.readString(root.resolve("docs/discovery/darboux-oscillator.json"));
        var input = Map.<String, Object>of("providerId", "regelsuche-darboux-planar", "domainId", "darboux-planar",
            "revision", "v1", "campaignId", "workbench-oscillator", "seed", seed, "budget", "tiny");
        var loader = getClass().getClassLoader();
        var disabled = DomainDiscoveryApplicationService.forHost(loader, "");
        assertThrows(IllegalArgumentException.class, () -> disabled.run(input));
        var enabled = DomainDiscoveryApplicationService.forHost(loader, DarbouxDomainProvider.class.getName());
        assertTrue(enabled.catalogJson().contains("darboux-planar"));
        String evidence = enabled.run(input);
        assertTrue(evidence.contains("EXACT_IDENTITIES_IN_COMPLETE_DECLARED_DOMAIN"));
        assertTrue(evidence.contains("sdk.provider.artifactSha256"));
        assertTrue(evidence.contains("darbouxRun"));
    }
}
