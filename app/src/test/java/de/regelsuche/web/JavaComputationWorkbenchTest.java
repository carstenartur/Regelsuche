package de.regelsuche.web;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.sdk.discovery.JavaComputationDomainProvider;
import de.regelsuche.sdk.discovery.computation.JavaComputationInput;
import de.regelsuche.sdk.optimization.*;
import de.regelsuche.search.program.JointComputationPlan;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

class JavaComputationWorkbenchTest {
    @Test @ResourceLock(Resources.SYSTEM_PROPERTIES)
    void normalAuthenticatedHttpRouteExecutesTheHostEnabledProvider() throws Exception {
        String old = System.getProperty("regelsuche.discovery.providers");
        System.setProperty("regelsuche.discovery.providers", JavaComputationDomainProvider.class.getName());
        var server = new WebWorkbenchServer("127.0.0.1", 0, new de.regelsuche.graph.InMemoryExpressionGraphStore(),
            new de.regelsuche.inventory.InMemoryRuleInventoryRepository(), new de.regelsuche.export.DefaultTransformationExportService(),
            WebSecurityConfig.builder().basicAuth("typed", "fixture-only").maxRequestBytes(16384).build());
        try {
            server.start();
            try (var client = java.net.http.HttpClient.newHttpClient()) {
                String credentials = java.util.Base64.getEncoder().encodeToString("typed:fixture-only".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                var request = java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://127.0.0.1:" + server.boundPort() + "/api/discovery-domains/run"))
                    .header("Authorization", "Basic " + credentials).header("Content-Type", "application/json")
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(input(0x13)))).build();
                var response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
                assertEquals(200, response.statusCode(), response::body);
                assertEquals("CONFIRMED", new com.fasterxml.jackson.databind.ObjectMapper().readTree(response.body()).path("outcome").asText());
            }
        } finally {
            server.stop();
            if (old == null) System.clearProperty("regelsuche.discovery.providers"); else System.setProperty("regelsuche.discovery.providers", old);
        }
    }
    @Test void appCliRouterUsesTheSameProviderAndEvidencePath(@TempDir java.nio.file.Path temp) throws Exception {
        var bytes = new java.io.ByteArrayOutputStream();
        var router = new de.regelsuche.cli.CliRouter(new java.io.PrintStream(bytes), new de.regelsuche.graph.InMemoryExpressionGraphStore(),
            new de.regelsuche.inventory.InMemoryRuleInventoryRepository(), new de.regelsuche.export.DefaultTransformationExportService(), true);
        var seed = java.nio.file.Files.writeString(temp.resolve("seed.json"), (String) input(0x13).get("seed"));
        var evidence = temp.resolve("evidence.json");
        assertEquals(0, router.run(new String[] {"domains", "run", JavaComputationDomainProvider.class.getName(), "java-computation@v1",
            "typed-app-cli", seed.toString(), evidence.toString(), "small"}), bytes::toString);
        assertTrue(java.nio.file.Files.readString(evidence).contains("INDEPENDENT_TYPED_VALUE_REPLAY"));
    }
    @Test void existingWorkbenchRunsAnExplicitlySelectedTypedFieldProvider() throws Exception {
        var service = DiscoveryDomainWorkbench.forHost(getClass().getClassLoader(), JavaComputationDomainProvider.class.getName());
        assertTrue(service.catalogJson().contains("\"domainId\":\"java-computation\""));
        var evidence = new com.fasterxml.jackson.databind.ObjectMapper().readTree(service.run(input(0x13)));
        assertEquals("CONFIRMED", evidence.path("outcome").asText());
        var certificate = new com.fasterxml.jackson.databind.ObjectMapper().readTree(evidence.path("certificate").path("rendered").asText());
        assertTrue(certificate.path("scope").asText().contains("pure typed values"));
        assertFalse(certificate.path("replacement").path("expression").asText().isBlank());
        assertTrue(certificate.path("replacementScore").asLong() < certificate.path("originalScore").asLong());
        assertThrows(IllegalArgumentException.class,
            () -> DiscoveryDomainWorkbench.forHost(getClass().getClassLoader(), "").run(input(0x13)));
    }
    @Test void workbenchCannotTurnAReduciblePolynomialIntoAFieldCertificate() throws Exception {
        var service = DiscoveryDomainWorkbench.forHost(getClass().getClassLoader(), JavaComputationDomainProvider.class.getName());
        var evidence = new com.fasterxml.jackson.databind.ObjectMapper().readTree(service.run(input(0x101)));
        assertEquals("UNSUPPORTED", evidence.path("outcome").asText());
        assertTrue(evidence.path("certificate").isNull());
    }
    private static Map<String, Object> input(int polynomial) {
        var field = new BinaryFieldExpressions.Field(31 - Integer.numberOfLeadingZeros(polynomial), polynomial,
            BinaryFieldExpressions.Representation.POLYNOMIAL_LOW_BITS_INT);
        var plan = new JointComputationPlan(Map.of("x", NumericKind.INT.type()), Map.of(), List.of(
            new JointComputationPlan.Output("inverse", NumericKind.INT.type(), BinaryFieldExpressions.inverseOrZero(field, new VariableExpr("x")))));
        var source = JavaComputationInput.fromPlan(plan, Set.of(NumericKind.INT), Set.of(),
            OptimizationGoal.LOWER_ESTIMATED_RUNTIME, OptimizationBudget.DEFAULT);
        return Map.of("providerId", "regelsuche-java-computation", "domainId", "java-computation", "revision", "v1",
            "campaignId", "computation-workbench", "seed", JavaComputationDomainProvider.inputCodec().encode(source), "budget", "small");
    }
}
