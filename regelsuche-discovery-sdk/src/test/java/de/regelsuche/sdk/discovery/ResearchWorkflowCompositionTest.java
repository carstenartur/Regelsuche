package de.regelsuche.sdk.discovery;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.discovery.darboux.DarbouxAnalysisJson;
import de.regelsuche.discovery.darboux.DarbouxAnalysisRequest;
import de.regelsuche.discovery.dynamics.InverseControlDiscovery;
import de.regelsuche.discovery.dynamics.InverseControlJson;
import de.regelsuche.math.algorithms.dynamics.DarbouxIntegrals;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.scientific.BoundedAffineScheduleProjection;
import de.regelsuche.math.algorithms.scientific.BoxBounds;
import de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign;
import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import de.regelsuche.math.algorithms.scientific.ScientificDerivatives;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.PolynomialVariable;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Exercises consumers across numerical discovery, portable storage, calculus and bounded design. */
class ResearchWorkflowCompositionTest {
    @Test void discoveredAndTransportedTargetFeedsConsistentDerivativesAndIndependentRollout() {
        double[][] times = new double[64][1];
        double[] observations = new double[times.length];
        for (int i = 0; i < times.length; i++) {
            double t = i / 63.0;
            times[i][0] = t;
            observations[i] = 1 + t + t * t;
        }
        var discovered = RegelsucheDiscovery.discoverEquations(times, observations);
        var entry = ScientificLawArchive.Entry.from("independent-target-fit",
                List.of(new ScientificLawArchive.Unit("time", 1, 0)), discovered).orElseThrow();
        var restored = RegelsucheDiscovery.decodeLawArchive(RegelsucheDiscovery.encodeLawArchive(
                new ScientificLawArchive(List.of(entry))));
        var displacement = restored.entries().getFirst().model().archiveFormula().orElseThrow();
        var prepared = RegelsucheDiscovery.differentiateEquation(displacement, 0, 1,
                new IterationLimits(8_000_000, 100_000, 30_000));
        assertEquals(ScientificDerivatives.Status.SUPPORTED, prepared.status(), prepared.reason());
        var jet = prepared.jet().orElseThrow();
        for (double t : new double[]{0, .13, .57, 1}) {
            assertEquals(1 + t + t * t, jet.displacement().applyAsDouble(new double[]{t}), 1e-10);
            assertEquals(1 + 2 * t, jet.velocity().applyAsDouble(new double[]{t}), 1e-10);
            assertEquals(2, jet.acceleration().applyAsDouble(new double[]{t}), 1e-10);
        }
        var t = ScientificFormula.input(0);
        var forcing = literal(2).add(literal(.4).multiply(literal(1).add(literal(2).multiply(t))))
                .add(literal(2).multiply(literal(1).add(t).add(t.multiply(t))));
        var target = new InverseControlDiscovery.Trajectory(displacement, jet.velocity(), jet.acceleration(), forcing);
        double[] validation = new double[129];
        for (int i = 0; i < validation.length; i++) validation[i] = i / 128.0;
        var request = new InverseControlDiscovery.Request("archived-quadratic-target", target,
                new double[]{0, .5, 1}, new double[]{jet.displacement().applyAsDouble(new double[]{0}),
                    jet.velocity().applyAsDouble(new double[]{0})},
                new BoxBounds(new double[]{.1, 1}, new double[]{1, 3}),
                new InverseOscillatorDesign.Control(.4, 2), new InverseOscillatorDesign.Control(1, 1),
                InverseOscillatorDesign.Options.defaults(), validation,
                new MultipleShooting.EvaluationOptions(2, 1024, 10_000, .002, 1, 1e-8),
                new IterationLimits(1_000_000, 100_000, 30_000), 1e-6)
                .withPreparedTrajectory(jet, forcing)
                .withRateConstraints(new InverseOscillatorDesign.RateConstraints(
                        new InverseOscillatorDesign.Control(0, 0), BoundedAffineScheduleProjection.Options.defaults()));
        var transported = InverseControlJson.decodeRequest(InverseControlJson.encodeRequest(request));
        var result = RegelsucheDiscovery.designAndValidateOscillator(transported);
        assertTrue(result.accepted(), result.reason());
        assertEquals(1, result.work().forwardEvaluations());
        assertTrue(result.forward().orElseThrow().estimate().orElseThrow().observationRms() < 1e-6);
        var controls = result.design().orElseThrow().schedule().orElseThrow().controls();
        for (var control : controls) {
            assertEquals(.4, control.damping(), 1e-8);
            assertEquals(2, control.stiffness(), 1e-8);
        }
        assertEquals(InverseControlDiscovery.Decision.CANCELLED,
                RegelsucheDiscovery.designAndValidateOscillator(transported, () -> true).decision());
    }

    @Test void exactLogIntegralUsesDeclaredFieldAndIndependentReplayAfterTransport() {
        var ring = new PolynomialRing<>(ExactRationalField.INSTANCE,
                List.of(new PolynomialVariable("x"), new PolynomialVariable("y")),
                PolynomialRing.MonomialOrder.GRADED_LEXICOGRAPHIC);
        var x = new SparsePolynomial<>(ring, Map.of(Monomial.of(1, 0), ExactRational.ONE));
        var y = new SparsePolynomial<>(ring, Map.of(Monomial.of(0, 1), ExactRational.ONE));
        var one = new SparsePolynomial<>(ring, Map.of(Monomial.of(0, 0), ExactRational.ONE));
        var field = new DarbouxPolynomials.Field(x.subtract(x.multiply(y)), x.multiply(y).subtract(y));
        var factors = List.of(new DarbouxPolynomials.Certificate(field, x, one.subtract(y)),
                new DarbouxPolynomials.Certificate(field, y, x.subtract(one)));
        var limits = new IterationLimits(2_000_000, 100_000, 30_000);
        var request = DarbouxAnalysisRequest.integrals(new DarbouxIntegrals.Request(field, 1, factors), limits);
        var evidence = RegelsucheDiscovery.analyzeDarboux(request, () -> false);
        assertTrue(evidence.complete(), evidence.reason());
        assertFalse(evidence.integrals().certificates().isEmpty());
        var replay = DarbouxDiscovery.verifyIdentities(DarbouxAnalysisJson.decodeEvidence(
                DarbouxAnalysisJson.encodeEvidence(evidence)), limits, () -> false);
        assertTrue(replay.allValid(), replay.reason());
        assertEquals(evidence.verifiedIdentityCount(), replay.verifiedIdentities());
        assertTrue(evidence.integrals().certificates().stream()
                .allMatch(certificate -> certificate.domain().contains("nonzero")));
    }
}
