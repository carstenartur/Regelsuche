package de.regelsuche.discovery.dynamics;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.scientific.BoundedAffineProjection;
import de.regelsuche.math.algorithms.scientific.BoundedAffineScheduleProjection;
import de.regelsuche.math.algorithms.scientific.BoxBounds;
import de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign;
import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificDerivatives;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

class InverseControlDiscoveryTest {
    @Test void physicalRateConstraintsAreTransportedBoundAndIndependentlyRolledOut() {
        var original = request(false);
        var source = new InverseControlDiscovery.Request(original.sourceId(), original.trajectory(), original.designTimes(),
                original.initialState(), original.bounds(), original.reference(), original.scales(),
                new InverseOscillatorDesign.Options(9, 262144, BoundedAffineProjection.Options.defaults()),
                original.validationTimes(), original.forwardLimits(), original.operationLimits(), original.maximumRms())
                .withRateConstraints(new InverseOscillatorDesign.RateConstraints(
                        new InverseOscillatorDesign.Control(0, .3), BoundedAffineScheduleProjection.Options.defaults()));
        String encoded = InverseControlJson.encodeRequest(source);
        var decoded = InverseControlJson.decodeRequest(encoded);
        assertTrue(decoded.rateConstraints().isPresent());
        var result = InverseControlDiscovery.execute(decoded);
        assertTrue(result.accepted(), result.reason());
        var retained = InverseControlJson.decodeResult(InverseControlJson.encodeResult(result));
        assertTrue(InverseControlDiscovery.replay(source, retained).matches());
        var changed = source.withRateConstraints(new InverseOscillatorDesign.RateConstraints(
                new InverseOscillatorDesign.Control(.1, .2), BoundedAffineScheduleProjection.Options.defaults()));
        assertEquals("REQUEST_MISMATCH", InverseControlDiscovery.replay(changed, retained).reason());
        assertTrue(result.work().projectionEvaluations() > 0);
        assertEquals(1, result.work().forwardEvaluations());
    }

    @Test void preparedTargetUsesOneAnalyticSourceAndChecksItsPreparationInterval() {
        var source = request(false);
        var derivatives = ScientificDerivatives.differentiate(source.trajectory().displacement(), 0, 2,
                new IterationLimits(20_000_000, 100000, 30000));
        assertEquals(ScientificDerivatives.Status.SUPPORTED, derivatives.status(), derivatives.reason());
        var prepared = source.withPreparedTrajectory(derivatives.jet().orElseThrow(), source.trajectory().forcing());
        assertTrue(InverseControlDiscovery.execute(prepared).accepted());
        var tooShort = ScientificDerivatives.differentiate(source.trajectory().displacement(), 0, 1,
                new IterationLimits(20_000_000, 100000, 30000));
        assertThrows(IllegalArgumentException.class,
                () -> source.withPreparedTrajectory(tooShort.jet().orElseThrow(), source.trajectory().forcing()));
        var cancelled = InverseControlDiscovery.execute(prepared.withRateConstraints(new InverseOscillatorDesign.RateConstraints(
                new InverseOscillatorDesign.Control(0, 0), BoundedAffineScheduleProjection.Options.defaults())), () -> true);
        assertEquals(InverseControlDiscovery.Decision.CANCELLED, cancelled.decision());
    }

    @Test void boundedRefinementRevealsBetweenGridErrorsWithoutClaimingContinuousCertification() {
        var target = ScientificFormula.input(0).multiply(literal(2 * Math.PI)).sin().pow(literal(2));
        var supplied = new InverseControlDiscovery.Trajectory(target, literal(0), literal(0), literal(0));
        var source = new InverseControlDiscovery.Request("aliasing-negative-control", supplied, new double[]{0, 1},
                new double[]{0, 0}, BoxBounds.uniform(2, 0, 0), new InverseOscillatorDesign.Control(0, 0),
                new InverseOscillatorDesign.Control(1, 1), InverseOscillatorDesign.Options.defaults(),
                new double[]{0, .5, 1}, new MultipleShooting.EvaluationOptions(2, 100, 10000, .01, 1, 1e-8),
                new IterationLimits(20000, 20000, 30000), 1e-9);
        assertTrue(InverseControlDiscovery.execute(source).accepted());
        var refined = source.withValidationRefinement(2);
        assertEquals(source.operationLimits(), refined.operationLimits());
        assertEquals(source.forwardLimits().maximumResiduals(), refined.forwardLimits().maximumResiduals());
        assertEquals(InverseControlDiscovery.Decision.ACCURACY_REJECTED, InverseControlDiscovery.execute(refined).decision());
        assertNotEquals(InverseControlJson.requestHash(source), InverseControlJson.requestHash(refined));
        assertEquals(InverseControlJson.encodeRequest(refined),
                InverseControlJson.encodeRequest(InverseControlJson.decodeRequest(InverseControlJson.encodeRequest(refined))));
    }
    @Test void refinementRejectsGridsBeyondTheExistingSingleSegmentLimit() {
        var original = request(false);
        double[] dense = new double[513];
        for (int i = 0; i < dense.length; i++) dense[i] = 2.0 * i / (dense.length - 1);
        var source = new InverseControlDiscovery.Request(original.sourceId(), original.trajectory(), original.designTimes(),
                original.initialState(), original.bounds(), original.reference(), original.scales(), original.designLimits(),
                dense, original.forwardLimits(), original.operationLimits(), original.maximumRms());
        assertThrows(IllegalArgumentException.class, () -> source.withValidationRefinement(2));
        double[] tooLong = new double[1025];
        for (int i = 0; i < tooLong.length; i++) tooLong[i] = 2.0 * i / (tooLong.length - 1);
        assertThrows(IllegalArgumentException.class, () -> new InverseControlDiscovery.Request(original.sourceId(),
                original.trajectory(), original.designTimes(), original.initialState(), original.bounds(), original.reference(),
                original.scales(), original.designLimits(), tooLong, original.forwardLimits(), original.operationLimits(), original.maximumRms()));
    }

    @Test void nonconstantTargetRequiresAnIndependentDenseRolloutBeforeAcceptance() {
        var result = InverseControlDiscovery.execute(request(false));
        assertEquals(InverseControlDiscovery.Decision.ACCEPTED, result.decision());
        assertTrue(result.accepted());
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.design().orElseThrow().status());
        assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, result.forward().orElseThrow().status());
        assertTrue(result.forward().orElseThrow().estimate().orElseThrow().observationRms() < 1e-8);
        assertEquals(1, result.work().forwardEvaluations());
        assertTrue(result.work().integrationSteps() >= 512);
        assertEquals(result.work().projectionEvaluations() + 1 + result.work().integrationSteps(), result.work().total());
        assertEquals(result.requestHash(), InverseControlJson.requestHash(result.request()));
    }

    @Test void inconsistentDerivativesRemainFeasibleAndEvaluatedButAreRejected() {
        var result = InverseControlDiscovery.execute(request(true));
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.design().orElseThrow().status());
        assertEquals(MultipleShooting.EvaluationStatus.EVALUATED, result.forward().orElseThrow().status());
        assertEquals(InverseControlDiscovery.Decision.ACCURACY_REJECTED, result.decision());
        assertFalse(result.accepted());
        assertTrue(result.forward().orElseThrow().estimate().orElseThrow().observationRms() > .1);
    }

    @Test void initialStateAndOneDeclaredForcingCannotBeSubstituted() {
        var original = request(false);
        var initial = copy(original, original.trajectory(), new double[]{1, 0}, original.bounds(),
                original.operationLimits(), original.maximumRms(), original.forwardLimits());
        assertEquals(InverseControlDiscovery.Decision.INITIAL_STATE_MISMATCH,
                InverseControlDiscovery.execute(initial).decision());
        var result = InverseControlDiscovery.execute(original);
        var source = original.trajectory();
        var changed = new InverseControlDiscovery.Trajectory(source.displacement(), source.velocity(),
                source.acceleration(), source.forcing().add(literal(.1)));
        var substituted = copy(original, changed, original.initialState(), original.bounds(),
                original.operationLimits(), original.maximumRms(), original.forwardLimits());
        var replay = InverseControlDiscovery.replay(substituted, result);
        assertFalse(replay.matches());
        assertEquals("REQUEST_MISMATCH", replay.reason());
        assertTrue(replay.actual().isEmpty());
    }

    @Test void impossibleConstraintsAndNumericalFailureHaveDifferentDecisions() {
        var source = request(false);
        var impossible = new InverseControlDiscovery.Trajectory(literal(0), literal(0), literal(0), literal(1));
        var result = InverseControlDiscovery.execute(copy(source, impossible, new double[]{0, 0}, source.bounds(),
                source.operationLimits(), source.maximumRms(), source.forwardLimits()));
        assertEquals(InverseControlDiscovery.Decision.INFEASIBLE, result.decision());
        assertEquals(BoundedAffineProjection.Status.INFEASIBLE, result.design().orElseThrow().status());
        assertTrue(result.forward().isEmpty());
        var overflow = new InverseControlDiscovery.Trajectory(literal(Double.MAX_VALUE).exp(), literal(0), literal(0), literal(1));
        var failed = InverseControlDiscovery.execute(copy(source, overflow, new double[]{1, 0}, source.bounds(),
                source.operationLimits(), source.maximumRms(), source.forwardLimits()));
        assertEquals(InverseControlDiscovery.Decision.NUMERICAL_FAILURE, failed.decision());
        assertFalse(failed.accepted());
    }

    @Test void aForcingPoleAwayFromDesignKnotsRemainsAForwardNumericalFailure() {
        var source = request(false);
        var delta = ScientificFormula.input(0).subtract(literal(1));
        var target = new InverseControlDiscovery.Trajectory(literal(1), literal(0), literal(0),
                literal(1).divide(delta.multiply(delta)));
        var singular = new InverseControlDiscovery.Request(source.sourceId(), target, new double[]{0, 2},
                new double[]{1, 0}, source.bounds(), source.reference(), source.scales(), source.designLimits(),
                source.validationTimes(), source.forwardLimits(), source.operationLimits(), source.maximumRms());
        var result = InverseControlDiscovery.execute(singular);
        assertEquals(BoundedAffineProjection.Status.FEASIBLE, result.design().orElseThrow().status());
        assertEquals(MultipleShooting.EvaluationStatus.NUMERICAL_FAILURE, result.forward().orElseThrow().status());
        assertEquals(InverseControlDiscovery.Decision.NUMERICAL_FAILURE, result.decision());
        assertFalse(result.accepted());
        assertTrue(result.work().integrationSteps() > 0);
    }

    @Test void designAndForwardWorkShareTheSameLedgerWithoutValidationReset() {
        var source = request(false);
        var successful = InverseControlDiscovery.execute(source);
        long designWork = successful.work().projectionEvaluations();
        var limited = copy(source, source.trajectory(), source.initialState(), source.bounds(),
                new IterationLimits(designWork + 2, 20_000, 30_000), source.maximumRms(), source.forwardLimits());
        var result = InverseControlDiscovery.execute(limited);
        assertEquals(InverseControlDiscovery.Decision.RESOURCE_LIMIT, result.decision());
        assertFalse(result.accepted());
        assertEquals(designWork, result.work().projectionEvaluations());
        assertEquals(1, result.work().forwardEvaluations());
        assertEquals(1, result.work().integrationSteps());
        assertEquals(designWork + 2, result.work().total());
        assertTrue(result.design().orElseThrow().schedule().isPresent());
        var forwardLimited = copy(source, source.trajectory(), source.initialState(), source.bounds(),
                source.operationLimits(), source.maximumRms(), new MultipleShooting.EvaluationOptions(2, 1024, 1, .002, 1, 1e-8));
        assertEquals(InverseControlDiscovery.Decision.RESOURCE_LIMIT, InverseControlDiscovery.execute(forwardLimited).decision());
    }

    @Test void cancellationDuringRolloutPreservesWorkAndNeverAccepts() {
        var source = request(false);
        var checks = new AtomicInteger();
        var completed = InverseControlDiscovery.execute(source, () -> { checks.incrementAndGet(); return false; });
        assertTrue(completed.accepted());
        var calls = new AtomicInteger();
        var cancelled = InverseControlDiscovery.execute(source, () -> calls.incrementAndGet() >= checks.get() - 3);
        assertEquals(InverseControlDiscovery.Decision.CANCELLED, cancelled.decision());
        assertFalse(cancelled.accepted());
        assertTrue(cancelled.design().orElseThrow().schedule().isPresent());
        assertTrue(cancelled.work().integrationSteps() > 0);
        Thread.currentThread().interrupt();
        try {
            assertEquals(InverseControlDiscovery.Decision.CANCELLED, InverseControlDiscovery.execute(source).decision());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    @Test void canonicalRequestAndEvidenceReplayBindBoundsForcingThresholdAndOriginalLimits() {
        var source = request(false);
        var json = InverseControlJson.encodeRequest(source);
        assertEquals(json, InverseControlJson.encodeRequest(InverseControlJson.decodeRequest(json)));
        var result = InverseControlDiscovery.execute(source);
        var evidence = InverseControlJson.encodeResult(result);
        var retained = InverseControlJson.decodeResult(evidence);
        assertEquals(evidence, InverseControlJson.encodeResult(retained));
        assertTrue(InverseControlDiscovery.replay(source, retained).matches());
        for (var changed : new InverseControlDiscovery.Request[]{
                copy(source, source.trajectory(), source.initialState(), new BoxBounds(new double[]{.4, .5}, new double[]{.4, 5}),
                        source.operationLimits(), source.maximumRms(), source.forwardLimits()),
                copy(source, source.trajectory(), source.initialState(), source.bounds(), source.operationLimits(), .01, source.forwardLimits()),
                copy(source, source.trajectory(), source.initialState(), source.bounds(), new IterationLimits(12_000, 20_000, 30_000),
                        source.maximumRms(), source.forwardLimits())}) {
            assertFalse(InverseControlDiscovery.replay(changed, retained).matches());
        }
        assertThrows(IllegalArgumentException.class, () -> InverseControlJson.decodeRequest(json + " "));
        assertThrows(IllegalArgumentException.class, () -> InverseControlJson.decodeRequest(json.replace("/request/v2", "/request/v99")));
        assertThrows(IllegalArgumentException.class, () -> InverseControlJson.decodeResult(evidence.replace(result.requestHash(),
                "sha256:" + "0".repeat(64))));
        assertThrows(IllegalArgumentException.class, () -> InverseControlJson.decodeResult(evidence.replace(result.forcingHash(),
                "sha256:" + "0".repeat(64))));
        source.designTimes()[0] = 100;
        source.initialState()[0] = 100;
        source.bounds().lower()[0] = 100;
        assertEquals(json, InverseControlJson.encodeRequest(source));
    }

    @Test void replayDetectsFabricatedAccuracyEvenWhenTransportAndRequestBindingsAreWellFormed() throws Exception {
        var source = request(true);
        var actual = InverseControlDiscovery.execute(source);
        var json = (com.fasterxml.jackson.databind.node.ObjectNode) new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(InverseControlJson.encodeResult(actual));
        json.put("decision", "ACCEPTED");
        json.withObject("/forward/estimate").put("observationRms", 0.0);
        var fabricated = InverseControlJson.decodeResult(json.toString());
        assertFalse(InverseControlDiscovery.replay(source, fabricated).matches());
    }

    @Test void domainRevisitsAndCandidateValidationDoNotResetTheOperation() {
        var checks = new AtomicInteger();
        var domain = new InverseControlDomain(() -> { checks.incrementAndGet(); return false; });
        var seed = de.regelsuche.discovery.domain.DiscoveryDomain.DiscoverySeed.create("one-run", InverseControlDomain.ID,
                InverseControlJson.encodeRequest(request(false)), "local-test");
        var initial = domain.generator().generate(seed).getFirst();
        String identity = domain.stateCodec().canonicalForm(initial);
        var completed = domain.operators().getFirst().apply(initial).getFirst().state();
        int afterRun = checks.get();
        var again = domain.operators().getFirst().apply(initial).getFirst().state();
        assertSame(completed.result().orElseThrow(), again.result().orElseThrow());
        var candidate = domain.candidateExtractor().extract(new de.regelsuche.discovery.domain.DiscoveryDomain.CandidateContext<>(
                initial, completed, java.util.List.of()));
        assertEquals(de.regelsuche.discovery.domain.DiscoveryDomain.EvaluationStatus.CONFIRMED,
                domain.evaluator().evaluate(candidate).status());
        assertEquals(afterRun, checks.get());
        assertEquals(identity, domain.stateCodec().canonicalForm(initial));
    }

    static InverseControlDiscovery.Request request(boolean inconsistent) {
        var t = ScientificFormula.input(0);
        var x = literal(1).add(t);
        var forcing = literal(.4).add(literal(2).add(literal(.2).multiply(t)).multiply(x));
        var trajectory = new InverseControlDiscovery.Trajectory(x, literal(inconsistent ? 0 : 1), literal(0), forcing);
        double[] design = new double[9], validation = new double[513];
        for (int i = 0; i < design.length; i++) design[i] = i / 4.0;
        for (int i = 0; i < validation.length; i++) validation[i] = i / 256.0;
        return new InverseControlDiscovery.Request("nonconstant-affine-target", trajectory, design,
                new double[]{1, inconsistent ? 0 : 1}, new BoxBounds(new double[]{.4, 1}, new double[]{.4, 4}),
                new InverseOscillatorDesign.Control(.4, 2), new InverseOscillatorDesign.Control(1, 1),
                new InverseOscillatorDesign.Options(9, 2304, BoundedAffineProjection.Options.defaults()), validation,
                new MultipleShooting.EvaluationOptions(2, 1024, 10_000, .002, 1, 1e-8),
                new IterationLimits(20_000, 20_000, 30_000), 1e-5);
    }

    static InverseControlDiscovery.Request copy(InverseControlDiscovery.Request source,
            InverseControlDiscovery.Trajectory trajectory, double[] initial, BoxBounds bounds,
            IterationLimits limits, double threshold, MultipleShooting.EvaluationOptions forward) {
        return new InverseControlDiscovery.Request(source.sourceId(), trajectory, source.designTimes(), initial,
                bounds, source.reference(), source.scales(), source.designLimits(), source.validationTimes(), forward, limits, threshold);
    }
}
