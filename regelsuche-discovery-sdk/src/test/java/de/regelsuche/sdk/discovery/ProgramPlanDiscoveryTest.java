package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.program.ProgramPlan;
import de.regelsuche.discovery.program.ProgramPlanDiscoveryDomain;
import de.regelsuche.discovery.program.ProgramPlanJson;
import de.regelsuche.discovery.program.ProgramPlanPlanner;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.ByteSequenceSegments;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction;
import de.regelsuche.math.algorithms.planning.ScratchReuse;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static de.regelsuche.discovery.program.ProgramPlan.*;
import static org.junit.jupiter.api.Assertions.*;

class ProgramPlanDiscoveryTest {
    private static final IterationLimits LIMITS = new IterationLimits(200_000, 30_000, 10_000);
    private static DiscoveryDomainCatalog.Registration registration;

    @BeforeAll static void register() {
        registration = RegelsucheDiscovery.loadDomains().find(ProgramPlanDiscoveryDomain.ID, ProgramPlanDiscoveryDomain.REVISION).orElseThrow();
        assertEquals("regelsuche-program-plans", registration.providerId());
        assertTrue(registration.artifact().isPresent());
    }
    private static DiscoveryRun<?, ?> run(ProgramPlan source) {
        return RegelsucheDiscovery.forRegistration(registration).campaign("program-discovery-test")
            .seed("independent-program", ProgramPlanDomainProvider.inputCodec().encode(source), "non-BC-test-programs")
            .budget(DiscoveryBudgets.small()).run();
    }
    private static ProgramPlan input(Region region, List<Claim> claims) {
        return new ProgramPlan(List.of(region), claims, Weights.structural(), LIMITS);
    }
    private static ProgramPlanDiscoveryDomain.Candidate selected(ProgramPlan input) {
        var result = run(input);
        assertTrue(result.isConfirmed(), result.canonicalEvidence());
        return assertInstanceOf(ProgramPlanDiscoveryDomain.Candidate.class, result.selectedCandidate().orElseThrow());
    }
    private static List<Claim> assumptions(Region region) {
        EnumSet<Obligation> obligations;
        if (region instanceof ArrayReduction) obligations = EnumSet.of(Obligation.TOTAL_BOUNDED_ACCESSES,
            Obligation.STABLE_INPUTS_AND_BOUNDS, Obligation.EXCLUSIVE_DISJOINT_OUTPUT,
            Obligation.NO_OTHER_OBSERVABLE_EFFECTS, Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        else if (region instanceof FreshScratchCalls) obligations = EnumSet.of(Obligation.COMPLETE_ACCESS_TRACE,
            Obligation.PRIVATE_NONESCAPING_STORAGE, Obligation.NONOVERLAPPING_BORROWS,
            Obligation.STORAGE_IDENTITY_UNOBSERVED, Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        else if (region instanceof EffectSequence) obligations = EnumSet.of(Obligation.COMPLETE_STATE_SNAPSHOTS,
            Obligation.PURE_TOTAL_COMPUTATIONS, Obligation.FRESH_VALUE_COPY, Obligation.STORAGE_IDENTITY_UNOBSERVED,
            Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        else obligations = EnumSet.of(Obligation.COMPLETE_STATE_SNAPSHOTS, Obligation.CHUNK_INVARIANT_CONSUMER,
            Obligation.RETAINED_CHECKS_AND_EFFECTS, Obligation.STORAGE_IDENTITY_UNOBSERVED,
            Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        return obligations.stream().map(o -> new Claim(region.id(), o, Assertion.ASSUMED, "test-model-premise/" + o)).toList();
    }

    @Test void registeredDiscoverySpecializesObservableOperationsWithoutAlgebraicPremises() {
        for (int exponent : new int[]{0, 1, 7, 15, 63, 511, 1024}) {
            var source = new BinaryPowerLoop("nonassociative-machine", BigInteger.valueOf(exponent), true);
            var candidate = selected(input(source, List.of()));
            assertEquals(Admission.MODEL_IDENTITY, candidate.alternative().admission());
            var target = assertInstanceOf(PowerRuns.class, candidate.alternative().target());
            for (int throwAt = -1; throwAt < 12; throwAt++) {
                assertEquals(trace(source, null, throwAt), trace(source, target, throwAt));
            }
        }
        assertFalse(run(input(new BinaryPowerLoop("secret-control", BigInteger.valueOf(511), false), List.of())).isConfirmed());
    }
    private static String trace(BinaryPowerLoop source, PowerRuns target, int throwAt) {
        final class Machine {
            int calls; int[] result = {1}, base = {3}; final StringBuilder trace = new StringBuilder();
            void step(boolean multiply) {
                if (multiply) {
                    observe("m"); result[0] = result[0] * 5 - base[0];
                    if ((calls & 1) == 0) result = base; // deliberately return an alias
                }
                observe("s"); base[0] = base[0] * 3 + 7;
            }
            void observe(String name) {
                trace.append(name).append(':').append(result[0]).append(',').append(base[0]).append(';');
                if (calls++ == throwAt) throw new IllegalStateException("operation-stop");
            }
        }
        var machine = new Machine();
        try {
            if (target == null) {
                for (BigInteger e = source.exponent(); e.signum() != 0; e = e.shiftRight(1)) machine.step(e.testBit(0));
            } else for (var run : target.runs()) for (int i = 0; i < run.repetitions(); i++) machine.step(run.multiply());
            return machine.trace + "=" + machine.result[0] + "," + machine.base[0];
        } catch (IllegalStateException failure) { return machine.trace + failure.getMessage(); }
    }

    private static List<Region> conditionalSources() {
        var reduction = new ArrayReduction("image-channel-statistics", OrderedScalarReduction.Scalar.INT32, 2,
            List.of(OrderedScalarReduction.Axis.TERM, OrderedScalarReduction.Axis.BLOCK), 7, 20);
        var borrower = new ScratchReuse.Borrower(List.of(ScratchReuse.Access.read(1), ScratchReuse.Access.write(1),
            ScratchReuse.Access.write(0), ScratchReuse.Access.read(0)));
        var scratch = new FreshScratchCalls("codec-workspace", 64, List.of(borrower, borrower, borrower));
        var effects = new EffectSequence("parsed-record-with-audit", new EffectPreservingReuse.Program(List.of(
            new EffectPreservingReuse.Snapshot("a", "record-version-1"), new EffectPreservingReuse.Effect("audit-1", List.of("a")),
            new EffectPreservingReuse.Compute("parsed-1", "parse", List.of("a")),
            new EffectPreservingReuse.Snapshot("b", "record-version-1"), new EffectPreservingReuse.Effect("audit-2", List.of("b")),
            new EffectPreservingReuse.Compute("parsed-2", "parse", List.of("b")))), 4);
        var concat = new ConcatConsumption("wire-frame", new ByteSequenceSegments.Input(List.of(
            new ByteSequenceSegments.Segment("header-v1", 16, 0, 8),
            new ByteSequenceSegments.Segment("header-v1", 16, 8, 8),
            new ByteSequenceSegments.Segment("payload-v1", 32, 0, 32))));
        return List.of(reduction, scratch, effects, concat);
    }

    @Test void allConditionalFamiliesAreDiscoveredButOpenPremisesNeverConfirm() {
        for (Region source : conditionalSources()) {
            var pending = run(input(source, List.of()));
            assertFalse(pending.isConfirmed()); assertTrue(pending.selectedCandidate().isEmpty());
            assertTrue(pending.canonicalEvidence().contains("OPEN_CALLER_OBLIGATIONS"));
            assertTrue(pending.evidence().domainEvidence().properties().get("analysis").contains("originalCost"));
            var accepted = run(input(source, assumptions(source)));
            var certificate = assertInstanceOf(ProgramPlanDiscoveryDomain.Certificate.class, accepted.selectedCertificate().orElseThrow());
            assertEquals(Admission.CALLER_CONTRACT, certificate.admission());
            assertFalse(certificate.authorizesJavaRewrite());
            assertEquals("false", accepted.evidence().domainEvidence().properties().get("javaRewriteAuthorized"));
            assertTrue(certificate.alternative().targetCost().score(Weights.structural()).compareTo(
                certificate.alternative().originalCost().score(Weights.structural())) < 0);
        }
    }

    @Test void independentReplayRejectsChangedSchedulesResetsEffectsAndByteVersions() {
        var sources = new ArrayList<>(conditionalSources());
        sources.add(new BinaryPowerLoop("ordered-fold", BigInteger.valueOf(511), true));
        for (Region source : sources) {
            ProgramPlan original = input(source, source instanceof BinaryPowerLoop ? List.of() : assumptions(source));
            Alternative checked = selected(original).alternative();
            Target changed;
            if (checked.target() instanceof ScalarLocals) changed = new ScalarLocals(List.of(
                OrderedScalarReduction.Axis.TERM, OrderedScalarReduction.Axis.BLOCK));
            else if (checked.target() instanceof ScratchBuffer) changed = new ScratchBuffer(List.of());
            else if (checked.target() instanceof ReusedValues reused) {
                var events = new ArrayList<>(reused.body().events()); events.remove(1);
                changed = new ReusedValues(new EffectPreservingReuse.Program(events));
            } else if (checked.target() instanceof StreamedSegments stream) {
                var segments = new ArrayList<>(stream.input().segments());
                var first = segments.getFirst(); segments.set(0, new ByteSequenceSegments.Segment("changed-version",
                    first.capacity(), first.offset(), first.length()));
                changed = new StreamedSegments(new ByteSequenceSegments.Input(segments));
            } else changed = new PowerRuns(List.of());
            var forged = new Alternative(checked.region(), changed, checked.originalCost(), checked.targetCost(), checked.requirements(), checked.rule());
            assertFalse(ProgramPlanPlanner.verify(original, forged, LIMITS).accepted());
        }
    }

    @Test void aliasAndCallbackCounterexamplesAreNotAssumptionsAndSnapshotsIncludeStateVersions() {
        Region source = conditionalSources().get(1);
        var claims = new ArrayList<>(assumptions(source));
        claims.removeIf(c -> c.obligation() == Obligation.PRIVATE_NONESCAPING_STORAGE);
        claims.add(new Claim(source.id(), Obligation.PRIVATE_NONESCAPING_STORAGE, Assertion.VIOLATED, "output aliases scratch array"));
        var rejected = run(input(source, claims));
        assertFalse(rejected.isConfirmed()); assertFalse(rejected.counterexamples().isEmpty());
        var effects = (EffectSequence) conditionalSources().get(2);
        var events = new ArrayList<>(effects.body().events());
        events.set(3, new EffectPreservingReuse.Snapshot("b", "record-version-after-callback"));
        var mutated = new EffectSequence(effects.id(), new EffectPreservingReuse.Program(events), effects.resultCells());
        var changed = run(input(mutated, assumptions(mutated)));
        assertFalse(changed.isConfirmed()); assertTrue(changed.canonicalEvidence().contains("NO_REPEATED_VALUE"));
        Region concat = conditionalSources().get(3);
        var chunks = new ArrayList<>(assumptions(concat));
        chunks.removeIf(c -> c.obligation() == Obligation.CHUNK_INVARIANT_CONSUMER);
        chunks.add(new Claim(concat.id(), Obligation.CHUNK_INVARIANT_CONSUMER, Assertion.VIOLATED, "consumer adds a delimiter per chunk"));
        assertFalse(run(input(concat, chunks)).isConfirmed());
    }

    @Test void boundsCancellationAndSourceOnlySelectionRemainFailClosed() {
        Region source = new BinaryPowerLoop("large-public-loop", BigInteger.ONE.shiftLeft(1023).subtract(BigInteger.ONE), true);
        for (var limits : List.of(new IterationLimits(1, 30_000, 10_000), new IterationLimits(200_000, 1, 10_000))) {
            var stopped = run(new ProgramPlan(List.of(source), List.of(), Weights.structural(), limits));
            assertFalse(stopped.isConfirmed()); assertTrue(stopped.canonicalEvidence().contains("LIMIT"));
        }
        try {
            Thread.currentThread().interrupt();
            var stopped = run(input(source, List.of()));
            assertFalse(stopped.isConfirmed()); assertTrue(stopped.canonicalEvidence().contains("CANCELLED"));
        } finally { Thread.interrupted(); }
        var pricey = new ProgramPlan(List.of(source), List.of(), new Weights(0, 0, 0, 0, 0, 0, 0), LIMITS);
        assertFalse(run(pricey).isConfirmed());
        String encoded = ProgramPlanJson.encode(input(source, List.of()));
        assertEquals(input(source, List.of()), ProgramPlanJson.decode(encoded));
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.decode(encoded + "{}"));
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.decode("null"));
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.decode(encoded.replace("binary-power-loop", "java.lang.Runtime")));
        assertTrue(DiscoveryDomainCatalog.load(getClass().getClassLoader(), Set.of()).registrations().isEmpty());
        var candidate = selected(input(new BinaryPowerLoop("counter-budget", BigInteger.valueOf(511), true), List.of()));
        var attempts = new ProgramPlanDiscoveryDomain().counterexampleGenerator().search(candidate, 0);
        assertEquals(0, attempts.attempts());
        assertEquals(de.regelsuche.discovery.domain.DiscoveryDomain.CounterexampleStatus.INCONCLUSIVE, attempts.status());
        var oversized = new FreshScratchCalls("oversized-accesses", 2, List.of(new ScratchReuse.Borrower(
            java.util.Collections.nCopies(MAX_ITEMS + 1, ScratchReuse.Access.write(0)))));
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.encode(input(oversized, List.of())));
    }

    @Test void exactStructuralRankingDoesNotCollapseLargeScoresOrHideTheOriginal() {
        var source = new ProgramPlan(List.of(new BinaryPowerLoop("smaller", BigInteger.valueOf(511), true),
            new BinaryPowerLoop("larger", BigInteger.valueOf(65535), true)), List.of(),
            new Weights(0, 1_000_000, 0, 0, 0, 0, 0), LIMITS);
        assertEquals(1, selected(source).alternative().region());
        assertTrue(run(source).evidence().domainEvidence().properties().get("analysis").contains("originals"));
    }

    @Test void aStopAfterProposalConstructionCannotResumeWithUnpaidSorting() {
        var source = new ProgramPlan(List.of(new BinaryPowerLoop("first", BigInteger.ZERO, true),
            new BinaryPowerLoop("second", BigInteger.ZERO, true)), List.of(), Weights.structural(), LIMITS);
        String report = run(source).evidence().domainEvidence().properties().get("analysis");
        var matcher = java.util.regex.Pattern.compile("\"work\":(\\d+)").matcher(report);
        assertTrue(matcher.find());
        long fullGenerationWork = Long.parseLong(matcher.group(1));
        var limited = new ProgramPlan(source.regions(), List.of(), source.weights(),
            new IterationLimits(fullGenerationWork - 1, LIMITS.maximumTerms(), LIMITS.timeoutMillis()));
        var stopped = run(limited);
        assertFalse(stopped.isConfirmed());
        String partial = stopped.evidence().domainEvidence().properties().get("analysis");
        assertTrue(partial.contains("power-runs"));
        assertTrue(partial.contains("WORK_LIMIT"));
    }

    @Test void scalarAndScratchTargetsAgreeWithIndependentArrayExecutions() {
        assertScalarTargetsAgreeWithIndependentArrayExecutions();
        assertScratchTargetsAgreeWithIndependentArrayExecutions();
    }

    private static void assertScalarTargetsAgreeWithIndependentArrayExecutions() {
        for (var scalar : OrderedScalarReduction.Scalar.values()) for (int terms : new int[]{0, 1, 7}) {
            var source = new ArrayReduction("weighted-pixel-fold", scalar, 2,
                List.of(OrderedScalarReduction.Axis.TERM, OrderedScalarReduction.Axis.BLOCK), terms, 20);
            var target = assertInstanceOf(ScalarLocals.class, selected(input(source, assumptions(source))).alternative().target());
            assertEquals(List.of(OrderedScalarReduction.Axis.BLOCK, OrderedScalarReduction.Axis.TERM), target.order());
            long[] original = new long[source.blocks() * source.lanes()], changed = new long[original.length];
            for (int term = 0; term < source.terms(); term++) for (int block = 0; block < source.blocks(); block++)
                for (int lane = 0; lane < source.lanes(); lane++) {
                    int cell = block * source.lanes() + lane;
                    original[cell] = update(original[cell], cell, term, scalar);
                }
            for (int block = 0; block < source.blocks(); block++) {
                long first = 0, second = 0;
                for (int term = 0; term < source.terms(); term++) {
                    first = update(first, 2 * block, term, scalar);
                    second = update(second, 2 * block + 1, term, scalar);
                }
                changed[2 * block] = first; changed[2 * block + 1] = second;
            }
            assertArrayEquals(original, changed);
        }
    }

    private static void assertScratchTargetsAgreeWithIndependentArrayExecutions() {
        var source = (FreshScratchCalls) conditionalSources().get(1);
        var target = assertInstanceOf(ScratchBuffer.class, selected(input(source, assumptions(source))).alternative().target());
        assertEquals(List.of(1), target.resetCells());
        var freshObservations = new ArrayList<Integer>(); var sharedObservations = new ArrayList<Integer>();
        int[] shared = new int[source.cells()];
        for (int invocation = 0; invocation < source.invocations().size(); invocation++) {
            int[] fresh = new int[source.cells()];
            for (int cell : target.resetCells()) shared[cell] = 0;
            for (var access : source.invocations().get(invocation).accesses()) for (int cell : access.cells()) {
                if (access.write()) { fresh[cell] = invocation * 37 + cell + 1; shared[cell] = fresh[cell]; }
                else { freshObservations.add(fresh[cell]); sharedObservations.add(shared[cell]); }
            }
        }
        assertEquals(freshObservations, sharedObservations);
    }
    private static long update(long value, int cell, int term, OrderedScalarReduction.Scalar scalar) {
        long result = value * 6364136223846793005L + cell * 17L - term * 97L + Long.MAX_VALUE;
        return scalar == OrderedScalarReduction.Scalar.INT32 ? (int) result : result;
    }

    @Test void segmentedAndEffectfulConsumerModelsRetainWholeObservations() {
        var concat = (ConcatConsumption) conditionalSources().get(3);
        var streamed = assertInstanceOf(StreamedSegments.class, selected(input(concat, assumptions(concat))).alternative().target());
        Map<String, byte[]> bytes = Map.of("header-v1", new byte[16], "payload-v1", new byte[32]);
        for (byte[] values : bytes.values()) for (int i = 0; i < values.length; i++) values[i] = (byte) (i * 13 + 19);
        var materialized = new java.io.ByteArrayOutputStream();
        for (var segment : concat.input().segments()) materialized.write(bytes.get(segment.version()), segment.offset(), segment.length());
        int original = 7, changed = 7;
        for (byte value : materialized.toByteArray()) original = 31 * original + value;
        for (var segment : streamed.input().segments()) for (int i = 0; i < segment.length(); i++)
            changed = 31 * changed + bytes.get(segment.version())[segment.offset() + i];
        assertEquals(original, changed);
        var effects = (EffectSequence) conditionalSources().get(2);
        var reused = assertInstanceOf(ReusedValues.class, selected(input(effects, assumptions(effects))).alternative().target());
        for (int throwAt = -1; throwAt < 2; throwAt++) assertEquals(effectObservation(effects.body(), throwAt),
            effectObservation(reused.body(), throwAt));
    }
    private static String effectObservation(EffectPreservingReuse.Program body, int throwAt) {
        var values = new java.util.LinkedHashMap<String, int[]>();
        var observations = new StringBuilder(); int callbacks = 0;
        for (var event : body.events()) {
            if (event instanceof EffectPreservingReuse.Snapshot snapshot) values.put(snapshot.output(), new int[]{17, 91});
            else if (event instanceof EffectPreservingReuse.Compute compute)
                values.put(compute.output(), new int[]{Arrays.hashCode(values.get(compute.arguments().getFirst()))});
            else if (event instanceof EffectPreservingReuse.Copy copy) values.put(copy.output(), values.get(copy.previous()).clone());
            else if (event instanceof EffectPreservingReuse.Effect effect) {
                observations.append(effect.occurrence()).append(Arrays.toString(values.get(effect.arguments().getFirst())));
                if (callbacks++ == throwAt) return observations + ":callback-threw";
            }
        }
        assertNotSame(values.get("parsed-1"), values.get("parsed-2"));
        return observations + Arrays.toString(values.get("parsed-1")) + Arrays.toString(values.get("parsed-2"));
    }
}
