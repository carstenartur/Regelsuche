package de.regelsuche.discovery.program;

import static de.regelsuche.discovery.program.ProgramPlan.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.discovery.domain.DiscoveryDomain;
import de.regelsuche.discovery.domain.DiscoveryDomain.DiscoveryBudget;
import de.regelsuche.discovery.domain.DiscoveryDomain.DiscoverySeed;
import de.regelsuche.discovery.domain.DomainDiscoveryEvidence.Outcome;
import de.regelsuche.discovery.domain.DomainDiscoveryRunner;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.ByteSequenceSegments;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction;
import de.regelsuche.math.algorithms.planning.ScratchReuse;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Module-local domain qualification; SDK registration is checked separately by the SDK reactor. */
class ProgramPlanDomainTest {
    static final IterationLimits LIMITS = new IterationLimits(200_000, 30_000, 10_000);
    private static final DiscoveryBudget BUDGET = new DiscoveryBudget(8, 500, 5000, 128, 128, 10_000);

    static DomainDiscoveryRunner.RunResult<ProgramPlanDiscoveryDomain.Candidate, ProgramPlanDiscoveryDomain.Certificate>
            run(ProgramPlan source) {
        return new DomainDiscoveryRunner().run("direct-program-domain", new ProgramPlanDiscoveryDomain(),
                seed(ProgramPlanJson.encode(source)), BUDGET);
    }

    static DiscoverySeed seed(String payload) {
        return DiscoverySeed.create("independent-source", ProgramPlanDiscoveryDomain.ID, payload, "domain-test-original-program");
    }

    static ProgramPlan input(Region region, List<Claim> claims) {
        return new ProgramPlan(List.of(region), claims, Weights.structural(), LIMITS);
    }

    static Alternative selected(Region source) {
        return selected(input(source, assumptions(source)));
    }

    static Alternative selected(ProgramPlan source) {
        var result = run(source);
        assertEquals(Outcome.CONFIRMED, result.evidence().outcome(), result.evidence().toCanonicalJson());
        assertFalse(result.selectedCertificate().orElseThrow().authorizesJavaRewrite());
        return result.selectedCandidate().orElseThrow().alternative();
    }

    static List<Claim> assumptions(Region region) {
        return obligations(region).stream()
                .map(o -> new Claim(region.id(), o, Assertion.ASSUMED, "test-model-premise/" + o)).toList();
    }

    private static EnumSet<Obligation> obligations(Region region) {
        if (region instanceof BinaryPowerLoop) return EnumSet.noneOf(Obligation.class);
        if (region instanceof ArrayReduction) return EnumSet.of(Obligation.TOTAL_BOUNDED_ACCESSES,
                Obligation.STABLE_INPUTS_AND_BOUNDS, Obligation.EXCLUSIVE_DISJOINT_OUTPUT,
                Obligation.NO_OTHER_OBSERVABLE_EFFECTS, Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        if (region instanceof FreshScratchCalls) return EnumSet.of(Obligation.COMPLETE_ACCESS_TRACE,
                Obligation.PRIVATE_NONESCAPING_STORAGE, Obligation.NONOVERLAPPING_BORROWS,
                Obligation.STORAGE_IDENTITY_UNOBSERVED, Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        if (region instanceof EffectSequence) return EnumSet.of(Obligation.COMPLETE_STATE_SNAPSHOTS,
                Obligation.PURE_TOTAL_COMPUTATIONS, Obligation.FRESH_VALUE_COPY,
                Obligation.STORAGE_IDENTITY_UNOBSERVED, Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        return EnumSet.of(Obligation.COMPLETE_STATE_SNAPSHOTS, Obligation.CHUNK_INVARIANT_CONSUMER,
                Obligation.RETAINED_CHECKS_AND_EFFECTS, Obligation.STORAGE_IDENTITY_UNOBSERVED,
                Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
    }

    static ArrayReduction reduction(OrderedScalarReduction.Scalar scalar, int terms) {
        return new ArrayReduction("pixel-fold", scalar, 2,
                List.of(OrderedScalarReduction.Axis.TERM, OrderedScalarReduction.Axis.BLOCK), terms, 20);
    }

    static FreshScratchCalls scratch() {
        var borrower = new ScratchReuse.Borrower(List.of(ScratchReuse.Access.read(1), ScratchReuse.Access.write(1),
                ScratchReuse.Access.write(0), ScratchReuse.Access.read(0)));
        return new FreshScratchCalls("codec-workspace", 64, List.of(borrower, borrower, borrower));
    }

    static EffectSequence effects() {
        return new EffectSequence("parsed-record-with-audit", new EffectPreservingReuse.Program(List.of(
                new EffectPreservingReuse.Snapshot("a", "record-version-1"),
                new EffectPreservingReuse.Effect("audit-1", List.of("a")),
                new EffectPreservingReuse.Compute("parsed-1", "parse", List.of("a")),
                new EffectPreservingReuse.Snapshot("b", "record-version-1"),
                new EffectPreservingReuse.Effect("audit-2", List.of("b")),
                new EffectPreservingReuse.Compute("parsed-2", "parse", List.of("b")))), 4);
    }

    static ConcatConsumption concat() {
        return new ConcatConsumption("wire-frame", new ByteSequenceSegments.Input(List.of(
                new ByteSequenceSegments.Segment("header-v1", 16, 0, 8),
                new ByteSequenceSegments.Segment("header-v1", 16, 8, 8),
                new ByteSequenceSegments.Segment("header-v1", 16, 16, 0),
                new ByteSequenceSegments.Segment("payload-v1", 32, 0, 32))));
    }

    static List<Region> conditionalSources() {
        return List.of(reduction(OrderedScalarReduction.Scalar.INT32, 7), scratch(), effects(), concat());
    }

    static Alternative changedTarget(Alternative original, Target target) {
        return new Alternative(original.region(), target, original.originalCost(), original.targetCost(),
                original.requirements(), original.rule());
    }

    @Test void conditionalProofsRetainOpenObligationsAndExplicitCallerAssumptions() {
        for (Region source : conditionalSources()) {
            var pending = run(input(source, List.of()));
            assertNotEquals(Outcome.CONFIRMED, pending.evidence().outcome());
            assertTrue(pending.selectedCandidate().isEmpty());
            assertTrue(pending.evidence().toCanonicalJson().contains("OPEN_CALLER_OBLIGATIONS"));
            var accepted = run(input(source, assumptions(source)));
            assertEquals(Admission.CALLER_CONTRACT, accepted.selectedCertificate().orElseThrow().admission());
            assertEquals("false", accepted.evidence().domainEvidence().properties().get("javaRewriteAuthorized"));
        }
    }

    @Test void violatedAliasAndConsumerPremisesRetainCounterexamples() {
        assertViolated(scratch(), Obligation.PRIVATE_NONESCAPING_STORAGE, "output aliases scratch array");
        assertViolated(concat(), Obligation.CHUNK_INVARIANT_CONSUMER, "consumer inserts a delimiter per chunk");
    }

    private static void assertViolated(Region source, Obligation obligation, String reason) {
        var claims = new ArrayList<>(assumptions(source));
        claims.removeIf(c -> c.obligation() == obligation);
        claims.add(new Claim(source.id(), obligation, Assertion.VIOLATED, reason));
        var result = run(input(source, claims));
        assertTrue(result.selectedCertificate().isEmpty());
        assertTrue(result.evidence().candidateAttempts().stream()
                .anyMatch(a -> a.counterexampleStatus() == DiscoveryDomain.CounterexampleStatus.FOUND));
        assertTrue(result.evidence().toCanonicalJson().contains(reason));
    }

    @Test void distinctSnapshotVersionsPreventReuseAcrossAStateChangingCallback() {
        var source = effects();
        var events = new ArrayList<>(source.body().events());
        events.set(3, new EffectPreservingReuse.Snapshot("b", "record-after-audit"));
        var changed = new EffectSequence(source.id(), new EffectPreservingReuse.Program(events), source.resultCells());
        var result = run(input(changed, assumptions(changed)));
        assertTrue(result.selectedCandidate().isEmpty());
        assertTrue(result.evidence().toCanonicalJson().contains("NO_REPEATED_VALUE"));
    }

    @Test void privateControlCannotBeSpecializedAndOriginalsRemainVisible() {
        var source = new BinaryPowerLoop("secret-control", BigInteger.valueOf(511), false);
        var result = run(input(source, List.of()));
        assertTrue(result.selectedCandidate().isEmpty());
        String analysis = result.evidence().domainEvidence().properties().get("analysis");
        assertTrue(analysis.contains("CONTROL_IS_NOT_PUBLIC"));
        assertTrue(analysis.contains("originals"));
    }

    @Test void exactStructuralRankingPreservesLargeDifferencesWithoutClaimingRuntimeGains() {
        var source = new ProgramPlan(List.of(new BinaryPowerLoop("smaller", BigInteger.valueOf(511), true),
                new BinaryPowerLoop("larger", BigInteger.valueOf(65535), true)), List.of(),
                new Weights(0, 1_000_000, 0, 0, 0, 0, 0), LIMITS);
        assertEquals(1, selected(source).region());
        var ranked = run(source);
        assertEquals("structural model; no measured speedup", ranked.evidence().domainEvidence().properties().get("costScope"));
        var zero = new ProgramPlan(source.regions(), List.of(), new Weights(0, 0, 0, 0, 0, 0, 0), LIMITS);
        var result = run(zero);
        assertTrue(result.selectedCertificate().isEmpty());
        assertTrue(result.evidence().toCanonicalJson().contains("ORIGINAL_STRUCTURAL_COST_IS_NOT_WORSE"));
    }

    @Test void alteredCostsRulesPremisesAndRegionNumbersCannotReuseACertificate() {
        Region source = scratch();
        ProgramPlan plan = input(source, assumptions(source));
        Alternative original = selected(plan);
        var zero = new Cost(0, 0, 0, 0, 0, 0, 0);
        var forgeries = List.of(
                new Alternative(99, original.target(), original.originalCost(), original.targetCost(), original.requirements(), original.rule()),
                new Alternative(0, original.target(), original.originalCost(), zero, original.requirements(), original.rule()),
                new Alternative(0, original.target(), zero, original.targetCost(), original.requirements(), original.rule()),
                new Alternative(0, original.target(), original.originalCost(), original.targetCost(), List.of(), original.rule()),
                new Alternative(0, original.target(), original.originalCost(), original.targetCost(), original.requirements(), "untrusted-rule/v1"),
                changedTarget(original, new PowerRuns(List.of())));
        for (Alternative forged : forgeries) assertFalse(ProgramPlanPlanner.verify(plan, forged, LIMITS).accepted());
        assertTrue(ProgramPlanPlanner.verify(plan, original, LIMITS).accepted());
    }

    @Test void mathematicalWorkAndStorageLimitsCannotYieldSelectedCandidates() {
        Region source = new BinaryPowerLoop("long-loop", BigInteger.ONE.shiftLeft(1023).subtract(BigInteger.ONE), true);
        for (var limits : List.of(new IterationLimits(1, 30_000, 10_000), new IterationLimits(200_000, 1, 10_000))) {
            var result = run(new ProgramPlan(List.of(source), List.of(), Weights.structural(), limits));
            assertTrue(result.selectedCertificate().isEmpty());
            assertTrue(result.evidence().toCanonicalJson().contains("LIMIT"));
        }
    }

    @Test void interruptedDiscoveryPreservesCancellationWithoutAProof() {
        try {
            Thread.currentThread().interrupt();
            var result = run(input(new BinaryPowerLoop("cancelled-loop", BigInteger.valueOf(511), true), List.of()));
            assertTrue(result.selectedCandidate().isEmpty());
            assertTrue(result.evidence().toCanonicalJson().contains("CANCELLED"));
        } finally {
            Thread.interrupted();
        }
    }

    @Test void exhaustedCounterexampleAndReplayBudgetsAreNotEvidenceOfValidity() {
        var plan = input(new BinaryPowerLoop("replay-budget", BigInteger.valueOf(511), true), List.of());
        var result = run(plan);
        var candidate = result.selectedCandidate().orElseThrow();
        var attempts = new ProgramPlanDiscoveryDomain().counterexampleGenerator().search(candidate, 0);
        assertEquals(DiscoveryDomain.CounterexampleStatus.INCONCLUSIVE, attempts.status());
        assertEquals(0, attempts.attempts());
        assertFalse(ProgramPlanPlanner.verify(plan, candidate.alternative(), new IterationLimits(1, 30_000, 10_000)).accepted());
    }

    @Test void stoppingDuringRankingCannotResumeVerificationWithUnpaidWork() {
        var source = new ProgramPlan(List.of(new BinaryPowerLoop("first", BigInteger.ZERO, true),
                new BinaryPowerLoop("second", BigInteger.ZERO, true)), List.of(), Weights.structural(), LIMITS);
        var initial = new ProgramPlanDiscoveryDomain().generator().generate(seed(ProgramPlanJson.encode(source))).getFirst();
        long work = initial.analysis().work();
        var limited = new ProgramPlan(source.regions(), List.of(), source.weights(),
                new IterationLimits(work - 1, LIMITS.maximumTerms(), LIMITS.timeoutMillis()));
        var result = run(limited);
        assertTrue(result.selectedCertificate().isEmpty());
        String report = result.evidence().domainEvidence().properties().get("analysis");
        assertTrue(report.contains("power-runs"));
        assertTrue(report.contains("WORK_LIMIT"));
    }
}
