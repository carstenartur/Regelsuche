package de.regelsuche.math.algorithms.reactions;

import static de.regelsuche.scalar.ExactRational.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.*;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;

class MassActionRealizationTest {
    private static final IterationLimits LIMIT = new IterationLimits(20_000_000, 100_000, 30_000);
    private static final BooleanSupplier RUN = () -> false;
    private static final Box CONSTANT = new Box(List.of(), List.of());

    private static Complex complex(Integer... entries) { return new Complex(List.of(entries)); }
    private static List<ExactRational> values(long... entries) {
        return Arrays.stream(entries).mapToObj(ExactRational::integer).toList();
    }
    private static Reaction reaction(int from, int to, long constant, long... slopes) {
        return new Reaction(new Edge(from, to), new AffineRate(integer(constant), values(slopes)));
    }
    private static MassActionNetwork example() {
        return new MassActionNetwork(List.of(complex(2, 0), complex(1, 1), complex(0, 2)),
            new Box(values(1, 3, 1), values(2, 4, 2)),
            List.of(reaction(0, 1, 0, 1, 0, 0), reaction(1, 0, 0, 0, 1, 0), reaction(1, 2, 0, 0, 0, 1)));
    }
    private static String verify(MassActionNetwork source, Evidence witness) {
        return MassActionVerifier.verify(source, witness, LIMIT, RUN).reason();
    }

    @Test void discoversReversiblePairWithCoefficientwiseCancellation() {
        var source = example();
        var result = MassActionRealization.discover(source, 2, 22, LIMIT, RUN);
        var evidence = result.evidence().orElseThrow(() -> new AssertionError(result.reason()));
        // The coefficient of AB in dA/dt is a-b, in dB/dt it is b-a.
        assertEquals(List.of(reaction(0, 1, 0, 1, 0, 0), reaction(1, 0, 0, 0, 1, -1)), evidence.realization());
        assertEquals(ONE, evidence.margin());
        assertEquals("VERIFIED", verify(source, evidence));
    }

    @Test void heldOutDirectedThreeCycleNeedsIndirectReturnPaths() {
        var cycle = List.of(reaction(0, 1, 2), reaction(1, 2, 3), reaction(2, 0, 5));
        var source = new MassActionNetwork(List.of(complex(1,0,0), complex(0,1,0), complex(0,0,1)), CONSTANT, cycle);
        var result = MassActionRealization.discover(source, 3, 42, LIMIT, RUN);
        assertEquals(cycle, result.evidence().orElseThrow().realization());
    }

    @Test void zeroFieldAndExtraListedComplex() {
        var source = new MassActionNetwork(List.of(complex(0), complex(1)), CONSTANT, List.of());
        var result = MassActionRealization.discover(source, 0, 1, LIMIT, RUN);
        assertEquals(List.of(), result.evidence().orElseThrow().realization());
    }

    @Test void alteredWitnessDomainAndRates() {
        var source = example();
        var realized = List.of(reaction(0,1,0,1,0,0), reaction(1,0,0,0,1,-1));
        var witness = new Evidence(source, realized, ONE);
        var changed = new MassActionNetwork(source.complexes(), new Box(values(1,2,1), values(2,4,2)), source.reactions());
        assertEquals("SOURCE_MISMATCH", verify(changed, witness));
        assertEquals("RATE_MARGIN", verify(changed, new Evidence(changed, realized, ONE)));
        var differentRates = new MassActionNetwork(source.complexes(), source.box(), List.of(source.reactions().getFirst()));
        assertEquals("SOURCE_MISMATCH", verify(differentRates, witness));
        assertEquals("RATE_MARGIN", verify(source, new Evidence(source, realized, integer(2))));
        assertEquals("FIELD_MISMATCH", verify(source, new Evidence(source,
            List.of(realized.getFirst(), reaction(1,0,1,0,1,-1)), ONE)));
    }

    @Test void graphSpanAndMalformedWitnessAreChecked() {
        var nodes = List.of(complex(0), complex(1), complex(2));
        var paths = List.of(reaction(0,1,1), reaction(1,2,1));
        var irreversible = new MassActionNetwork(nodes, CONSTANT, paths);
        assertEquals("NO_RETURN_PATH", verify(irreversible, new Evidence(irreversible, paths, ONE)));
        // At source complex 1 the two displacement vectors cancel. The original span is still R.
        var cancel = new MassActionNetwork(nodes, CONSTANT, List.of(reaction(1,0,1), reaction(1,2,1)));
        assertEquals("STOICHIOMETRIC_SPAN", verify(cancel, new Evidence(cancel, List.of(), ONE)));
        assertEquals("WITNESS_SHAPE", verify(cancel, new Evidence(cancel, List.of(reaction(1,0,1,2)), ONE)));
        assertThrows(IllegalArgumentException.class,
            () -> new MassActionNetwork(List.of(complex(0),complex(1,1)), CONSTANT, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Box(values(2), values(1)));
    }

    @Test void sourceMayHaveBoundaryZerosAndIdenticallyZeroEdgesDoNotEnlargeItsSpan() {
        var nodes = List.of(complex(0,0), complex(1,0), complex(0,1));
        var box = new Box(values(0), values(1));
        // Two parallel rates t and 1-t have a constant sum, including at the endpoints.
        var source = new MassActionNetwork(nodes, box, List.of(reaction(0,1,0,1), reaction(0,1,1,-1),
            reaction(1,0,1,0), reaction(0,2,0,0)));
        var result = MassActionRealization.discover(source, 2, 22, LIMIT, RUN);
        var witness = result.evidence().orElseThrow();
        assertEquals(List.of(reaction(0,1,1,0), reaction(1,0,1,0)), witness.realization());
        var negative = new MassActionNetwork(nodes, box, List.of(reaction(0,1,0,-1)));
        assertEquals("SOURCE_RATE", verify(negative, new Evidence(negative, List.of(), ONE)));
    }

    @Test void fixedSupportCanSynthesizeTwoUnknownCompetingRatesAtOneMonomial() {
        var half = new ExactRational(BigInteger.ONE, BigInteger.TWO);
        var outward = new Reaction(new Edge(0,1), new AffineRate(half, values(0)));
        var source = new MassActionNetwork(List.of(complex(0), complex(1), complex(2)),
            new Box(values(-2), values(1)), List.of(outward, reaction(1,2,3,1), reaction(2,1,2,0)));
        var supports = List.of(List.of(new Edge(0,1), new Edge(1,0), new Edge(1,2), new Edge(2,1)));
        var result = MassActionRealization.search(source, supports, LIMIT, RUN);
        var proof = result.evidence().orElseThrow();
        assertEquals(half, proof.margin());
        assertEquals(outward, proof.realization().getFirst());
        var left = proof.realization().get(1).rate();
        var right = proof.realization().get(2).rate();
        assertEquals(integer(3), right.constant().subtract(left.constant()));
        assertEquals(ONE, right.slopes().getFirst().subtract(left.slopes().getFirst()));
        for (var rate : List.of(left, right)) for (var endpoint : values(-2,1))
            assertTrue(rate.constant().add(rate.slopes().getFirst().multiply(endpoint)).compareTo(half) >= 0);
        var stopped = MassActionRealization.search(source, supports, LIMIT.withMaximumWork(result.work()-1), RUN);
        assertEquals("WORK_LIMIT", stopped.reason());
        assertTrue(stopped.evidence().isEmpty());
    }

    @Test void accidentalAgreementAtDegenerateBoxDoesNotProveCoefficientIdentity() {
        var rates = List.of(reaction(0,1,1,0), reaction(1,0,1,0));
        var source = new MassActionNetwork(List.of(complex(0), complex(1)), new Box(values(1), values(1)), rates);
        var changed = new Evidence(source, List.of(reaction(0,1,0,1), rates.getLast()), ONE);
        assertEquals("FIELD_MISMATCH", verify(source, changed));
    }

    @Test void oversizedMalformedWitnessExceedsCellsBeforeShapeClassification() {
        var source = new MassActionNetwork(List.of(complex(0), complex(1)), CONSTANT, List.of());
        var huge = new AffineRate(ONE, Collections.nCopies(100_000, ZERO));
        var witness = new Evidence(source, List.of(new Reaction(new Edge(0, 1), huge)), ONE);
        var capped = new IterationLimits(20_000_000, 32, 30_000);
        var stopped = MassActionVerifier.verify(source, witness, capped, RUN);
        assertEquals(Status.UNAVAILABLE, stopped.status());
        assertEquals("TERM_LIMIT", stopped.reason());
        var small = new Evidence(source, List.of(reaction(0, 1, 1, 0)), ONE);
        assertEquals("WITNESS_SHAPE", MassActionVerifier.verify(source, small, capped, RUN).reason());
    }

    @Test void verifiesAndDiscoversEmptyRealizationWithManySpecies() {
        var zero = new Complex(Collections.nCopies(710, 0));
        var source = new MassActionNetwork(List.of(zero), CONSTANT, List.of());
        var proof = new Evidence(source, List.of(), ONE);
        var limits = new IterationLimits(20_000_000, 1_000_000, 30_000);
        assertTrue(MassActionVerifier.verify(source, proof, limits, RUN).valid());
        assertEquals(proof, MassActionRealization.discover(source, 0, 1, limits, RUN).evidence().orElseThrow());
    }

    @Test void timeoutAndCancellationDuringWorkYieldNoCertificate() {
        var src = example();
        var expired = MassActionRealization.discover(src, 2, 22, new IterationLimits(20_000_000, 100_000, 1),
            () -> {
                long start = System.nanoTime();
                while (System.nanoTime() - start < 3_000_000L) Thread.onSpinWait();
                return false;
            });
        assertEquals("TIME_LIMIT", expired.reason());
        assertTrue(expired.evidence().isEmpty());
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var cancelled = MassActionRealization.discover(src, 2, 22, LIMIT, () -> calls.incrementAndGet() >= 300);
        assertEquals("CANCELLED", cancelled.reason());
        assertTrue(cancelled.work() > 0);
        assertTrue(cancelled.evidence().isEmpty());
    }

    @Test void fixedSupportPolicySurvivesOuterAndInnerMutationInTheCancellationCallback() {
        var source = new MassActionNetwork(List.of(complex(0), complex(1)), CONSTANT,
            List.of(reaction(0, 1, 1), reaction(1, 0, 1)));
        for (boolean mutateInner : List.of(true, false)) {
            var forward = new Edge(0, 1);
            var backward = new Edge(1, 0);
            var entries = new ArrayList<>(List.of(forward));
            var observed = new java.util.concurrent.atomic.AtomicBoolean();
            var first = new java.util.AbstractList<Edge>() {
                @Override public int size() { return entries.size(); }
                @Override public Edge get(int index) { observed.set(true); return entries.get(index); }
            };
            var supports = new ArrayList<List<Edge>>(List.of(first, List.of()));
            var changed = new java.util.concurrent.atomic.AtomicBoolean();
            var result = MassActionRealization.search(source, supports, LIMIT, () -> {
                if (observed.get() && changed.compareAndSet(false, true)) {
                    if (mutateInner) entries.add(backward);
                    else supports.set(1, List.of(forward, backward));
                }
                return false;
            });
            assertTrue(changed.get());
            assertEquals("SUPPORT_POLICY_EXHAUSTED", result.reason());
            assertTrue(result.evidence().isEmpty());
        }
    }

    @Test void insufficientSnapshotSpaceAvoidsReadingRawEdges() {
        var source = new MassActionNetwork(List.of(complex(0), complex(1)), CONSTANT, List.of());
        var edges = new java.util.AbstractList<Edge>() {
            @Override public int size() { return 64; }
            @Override public Edge get(int index) { throw new AssertionError("read before reservation"); }
        };
        var limits = new IterationLimits(20_000_000, 245, 30_000);
        assertEquals("TERM_LIMIT", MassActionRealization.search(source, List.of(edges), limits, RUN).reason());
    }

    @Test void complexPoolAndFixedSupportsAreValidated() {
        var source = example();
        var e = new Edge(0, 1);
        assertThrows(IllegalArgumentException.class, () -> new Complex(List.of(0, -1)));
        assertThrows(IllegalArgumentException.class,
            () -> new MassActionNetwork(List.of(complex(1), complex(1)), CONSTANT, List.of()));
        assertThrows(IllegalArgumentException.class,
            () -> MassActionRealization.search(source, List.of(List.of(e,e)), LIMIT, RUN));
        assertThrows(IllegalArgumentException.class,
            () -> MassActionRealization.search(source, List.of(List.of(new Edge(0,3))), LIMIT, RUN));
    }

    @Test void supportAndResourceBoundsNeverProveImpossibility() {
        var src = example();
        assertEquals("SUPPORT_LIMIT", MassActionRealization.discover(src, 2, 1, LIMIT, RUN).reason());
        assertEquals("SUPPORT_POLICY_EXHAUSTED", MassActionRealization.discover(src, 1, 22, LIMIT, RUN).reason());
        assertEquals("CANCELLED", MassActionRealization.discover(src, 2, 22, LIMIT, () -> true).reason());
        assertEquals("WORK_LIMIT", MassActionRealization.discover(src, 2, 22, LIMIT.withMaximumWork(1), RUN).reason());
        assertEquals("TERM_LIMIT", MassActionRealization.discover(src, 2, 22, new IterationLimits(10_000, 5, 5000), RUN).reason());
        var over = integer(BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS));
        var proof = new Evidence(src, List.of(), over);
        assertEquals("RUNTIME_BIT_LIMIT", verify(src, proof));
    }
}
