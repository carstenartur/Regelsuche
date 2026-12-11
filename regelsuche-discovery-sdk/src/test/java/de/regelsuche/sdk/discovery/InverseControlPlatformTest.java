package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.domain.DomainDiscoveryEvidence;
import de.regelsuche.discovery.dynamics.InverseControlDiscovery;
import de.regelsuche.discovery.dynamics.InverseControlDomain;
import de.regelsuche.discovery.dynamics.InverseControlJson;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.scientific.BoxBounds;
import de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign;
import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.sdk.discovery.cli.DiscoveryCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

class InverseControlPlatformTest {
    @Test void thinSdkAndHostSelectedCatalogReachTheSameBoundWorkflow() {
        var source = request(false, 20_000);
        var facade = DynamicsDiscovery.designAndValidateOscillator(source);
        var run = run(source, DiscoveryBudgets.small());
        assertTrue(facade.accepted());
        assertTrue(run.isConfirmed(), run.canonicalEvidence());
        var candidate = assertInstanceOf(InverseControlDomain.Candidate.class, run.selectedCandidate().orElseThrow());
        assertEquals(InverseControlJson.encodeResult(facade), InverseControlJson.encodeResult(candidate.result()));
        assertEquals(1, candidate.result().work().forwardEvaluations());
        assertTrue(run.evidence().domainEvidence().properties().get("scope").contains("finite-grid"));
        assertTrue(DiscoveryDomainCatalog.load(getClass().getClassLoader(), Set.of()).registrations().isEmpty());
    }

    @Test void refutedAndIncompleteResultsRemainInDomainEvidenceWithoutSelectedCertificates() {
        for (var source : List.of(request(true, 20_000), request(false, 1))) {
            var run = run(source, DiscoveryBudgets.small());
            assertFalse(run.isConfirmed());
            assertTrue(run.selectedCandidate().isEmpty());
            assertTrue(run.selectedCertificate().isEmpty());
            var retained = InverseControlJson.decodeResult(run.evidence().domainEvidence().properties().get("workflowResult"));
            assertEquals(source.operationLimits().maximumWork() == 1 ? InverseControlDiscovery.Decision.RESOURCE_LIMIT
                    : InverseControlDiscovery.Decision.ACCURACY_REJECTED, retained.decision());
            assertEquals(retained.decision().name(), run.evidence().domainEvidence().properties().get("workflowStatus"));
            assertEquals(source.operationLimits().maximumWork() == 1 ? DomainDiscoveryEvidence.Outcome.INCONCLUSIVE
                    : DomainDiscoveryEvidence.Outcome.REFUTED, run.outcome());
        }
    }

    @Test void graphBudgetCannotSilentlyRunTheMathematicalWorkflow() {
        var budget = new de.regelsuche.discovery.domain.DiscoveryDomain.DiscoveryBudget(0, 1, 1, 1, 1, 1);
        var run = run(request(false, 20_000), budget);
        assertFalse(run.isConfirmed());
        assertEquals("NOT_EXECUTED", run.evidence().domainEvidence().properties().get("workflowStatus"));
        assertFalse(run.evidence().domainEvidence().properties().containsKey("workflowResult"));
    }

    @Test void ordinaryCliRunsTheEnabledProviderAndExportsSuccessAndRejection(@TempDir Path temp) throws Exception {
        var output = new ByteArrayOutputStream();
        String provider = InverseControlDomainProvider.class.getName();
        var loader = getClass().getClassLoader();
        assertEquals(0, DiscoveryCli.execute(new String[]{"list", provider}, new PrintStream(output), loader));
        assertTrue(output.toString().contains("inverse-control@v1"));
        for (boolean inconsistent : new boolean[]{false, true}) {
            Path seed = Files.writeString(temp.resolve("request-" + inconsistent + ".json"), InverseControlJson.encodeRequest(request(inconsistent, 20_000)));
            Path evidence = temp.resolve("evidence-" + inconsistent + ".json");
            int code = DiscoveryCli.execute(new String[]{"run", provider, "inverse-control@v1",
                    "inverse-platform-test", seed.toString(), evidence.toString()}, new PrintStream(output), loader);
            assertEquals(inconsistent ? 2 : 0, code, output.toString());
            String json = Files.readString(evidence);
            assertTrue(json.contains("sdk.provider.artifactSha256"));
            assertTrue(json.contains(inconsistent ? "ACCURACY_REJECTED" : "INDEPENDENT_GRID_RMS_ACCEPTED"));
            assertTrue(json.contains("workflowResult"));
        }
    }

    private static DiscoveryDomainCatalog catalog() {
        return DiscoveryDomainCatalog.load(InverseControlPlatformTest.class.getClassLoader(),
                Set.of(InverseControlDomainProvider.class.getName()));
    }
    private static DiscoveryRun<?, ?> run(InverseControlDiscovery.Request source,
            de.regelsuche.discovery.domain.DiscoveryDomain.DiscoveryBudget budget) {
        var registration = catalog().find(InverseControlDomain.ID, InverseControlDomain.REVISION).orElseThrow();
        return RegelsucheDiscovery.forRegistration(registration).campaign("inverse-control-platform")
                .seed("portable-target", InverseControlDomainProvider.inputCodec().encode(source), "independent-target")
                .budget(budget).run();
    }
    private static InverseControlDiscovery.Request request(boolean inconsistent, long work) {
        var t = ScientificFormula.input(0);
        var x = literal(1).add(t);
        var target = new InverseControlDiscovery.Trajectory(x, literal(inconsistent ? 0 : 1), literal(0),
                literal(.4).add(literal(2).multiply(x)));
        double[] design = {0, 1}, validation = new double[129];
        for (int i = 0; i < validation.length; i++) validation[i] = i / 128.0;
        return new InverseControlDiscovery.Request("portable-affine-target", target, design,
                new double[]{1, inconsistent ? 0 : 1}, new BoxBounds(new double[]{.4, 1}, new double[]{.4, 3}),
                new InverseOscillatorDesign.Control(.4, 2), new InverseOscillatorDesign.Control(1, 1),
                InverseOscillatorDesign.Options.defaults(), validation,
                new MultipleShooting.EvaluationOptions(2, 1024, 10_000, .002, 1, 1e-8),
                new IterationLimits(work, 20_000, 30_000), 1e-5);
    }
}
