package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import de.regelsuche.discovery.scientific.ConfiguredFormulaProvider;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ConfiguredFormulaProposalsTest {
    @Test void explicitSdkFactoryFeedsProposalsIntoSharedFitAndHoldouts() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var requests = new AtomicInteger();
        server.createContext("/configured", exchange -> {
            requests.incrementAndGet();
            exchange.getRequestBody().readNBytes(65_537);
            byte[] response = "{\"choices\":[{\"message\":{\"content\":\"{\\\"formulas\\\":[{\\\"input\\\":0}]}\"}}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        var endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/configured");
        try (var provider = RegelsucheDiscovery.configuredFormulaProvider(endpoint, "local-test", () -> "", ConfiguredFormulaProvider.Limits.standard())) {
            var x = new double[64][1];
            var y = new double[64];
            for (int i = 0; i < x.length; i++) { x[i][0] = i / 10.0; y[i] = 2 + 3 * x[i][0]; }
            assertEquals(0, requests.get());
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, EquationSearchOptions.standard(),
                    List.of(provider), EquationCandidateBudget.standard());
            var fitted = result.ranked().stream().filter(r -> r.model().family().equals("provider_configured_endpoint")).findFirst().orElseThrow();
            assertTrue(fitted.interiorNmse() < 1e-20);
            assertTrue(fitted.edgeNmse() < 1e-20);
            assertEquals(32, fitted.model().predict(new double[]{10}), 1e-10);
            assertEquals(1, requests.get());
            assertTrue(provider.diagnostics().inputRows() < x.length);
            assertEquals(ConfiguredFormulaProvider.Status.PROPOSED, provider.diagnostics().status());
        } finally { server.stop(0); }
    }
}
