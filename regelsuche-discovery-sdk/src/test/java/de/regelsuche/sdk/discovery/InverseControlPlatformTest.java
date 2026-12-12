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
    @Test void jointlyVaryingControlsAndBoundedFaceProposalReachTheRealCatalog() {
        var t = ScientificFormula.input(0);
        var x = literal(2).add(literal(.4).multiply(literal(6).multiply(t).sin()));
        var prepared = DynamicsDiscovery.prepareTimeDerivatives(x, 0, 1, new IterationLimits(20_000_000, 100000, 30000));
        var jet = prepared.jet().orElseThrow();
        var gamma = literal(.4).add(literal(.05).multiply(t));
        var stiffness = literal(2).add(literal(.08).multiply(t));
        var forcing = jet.acceleration().add(gamma.multiply(jet.velocity())).add(stiffness.multiply(jet.displacement()));
        double[] design = new double[65], validation = new double[513];
        for (int i = 0; i < design.length; i++) design[i] = i / 64.0;
        for (int i = 0; i < validation.length; i++) validation[i] = i / 512.0;
        var source = new InverseControlDiscovery.Request("two-control-catalog", new InverseControlDiscovery.Trajectory(
                jet.displacement(), jet.velocity(), jet.acceleration(), forcing), design,
                new double[]{jet.displacement().applyAsDouble(new double[]{0}), jet.velocity().applyAsDouble(new double[]{0})},
                new BoxBounds(new double[]{.05, 1}, new double[]{1, 3}), new InverseOscillatorDesign.Control(.1, 1.2),
                new InverseOscillatorDesign.Control(.3, 1), new InverseOscillatorDesign.Options(65, 4_000_000,
                        new de.regelsuche.math.algorithms.scientific.BoundedAffineProjection.Options(256, 1e-9, 1e-9)), validation,
                new MultipleShooting.EvaluationOptions(2, 1024, 20000, 1.0 / 4096, 1, 1e-8),
                new IterationLimits(4_100_000, 300000, 30000), 1e-4)
                .withRateConstraints(new InverseOscillatorDesign.RateConstraints(new InverseOscillatorDesign.Control(.3, .3),
                        new de.regelsuche.math.algorithms.scientific.BoundedAffineScheduleProjection.Options(64, 4_000_000, 1e-9, 1e-9, 1e-9)));
        var result = run(source, DiscoveryBudgets.small());
        assertTrue(result.isConfirmed(), result.canonicalEvidence());
        var retained = InverseControlJson.decodeResult(result.evidence().domainEvidence().properties().get("workflowResult"));
        assertTrue(retained.accepted());
        assertTrue(retained.design().orElseThrow().projectionEvaluations() < 4_000_000);
        assertEquals(1, retained.work().forwardEvaluations());
        assertTrue(retained.work().total() <= source.operationLimits().maximumWork());
        assertTrue(retained.forward().orElseThrow().estimate().orElseThrow().observationRms() < 1e-4);
    }

    @Test void configuredRateLimitsReachTheActualCatalogAndKeepRejectionEvidence() {
        var rates = new de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign.RateConstraints(
                new de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign.Control(0, 0),
                de.regelsuche.math.algorithms.scientific.BoundedAffineScheduleProjection.Options.defaults());
        var source = request(false, 20_000).withRateConstraints(rates);
        var configured = run(source, DiscoveryBudgets.small());
        assertTrue(configured.isConfirmed(), configured.canonicalEvidence());
        var retained = InverseControlJson.decodeResult(configured.evidence().domainEvidence().properties().get("workflowResult"));
        assertEquals(rates, retained.request().rateConstraints().orElseThrow());
        assertTrue(retained.accepted());
        var limits = new de.regelsuche.math.algorithms.scientific.BoundedAffineScheduleProjection.Options(1, 1, 1e-11, 1e-11, 1e-11);
        var limited = run(source.withRateConstraints(new InverseOscillatorDesign.RateConstraints(rates.maximumRates(), limits)),
                DiscoveryBudgets.small());
        assertFalse(limited.isConfirmed());
        var failed = InverseControlJson.decodeResult(limited.evidence().domainEvidence().properties().get("workflowResult"));
        assertEquals(InverseControlDiscovery.Decision.RESOURCE_LIMIT, failed.decision());
        assertEquals(0, failed.work().forwardEvaluations());
    }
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
        assertTrue(output.toString().contains("inverse-control@v2"));
        for (boolean inconsistent : new boolean[]{false, true}) {
            Path seed = Files.writeString(temp.resolve("request-" + inconsistent + ".json"), InverseControlJson.encodeRequest(request(inconsistent, 20_000)));
            Path evidence = temp.resolve("evidence-" + inconsistent + ".json");
            int code = DiscoveryCli.execute(new String[]{"run", provider, "inverse-control@v2",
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
