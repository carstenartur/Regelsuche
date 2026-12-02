package de.regelsuche.math.algorithms.information;

import de.regelsuche.math.algorithms.information.FiniteInformation.*;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static org.junit.jupiter.api.Assertions.*;

class FiniteInformationTest {
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 10_000, 30_000);
    private static final Observation BIT = new Observation(List.of(false, true));
    private static final Source IDENTITY = new Source(List.of(q(1,2), q(1,2)),
        List.of(List.of(ONE, ZERO), List.of(ZERO, ONE)));

    private static ExactRational q(long n, long d) {
        return new ExactRational(BigInteger.valueOf(n), BigInteger.valueOf(d));
    }

    private static List<ExactRational> flips(int x) {
        return IntStream.range(0, 8).mapToObj(y -> {
            int differences = Integer.bitCount(x ^ y);
            return q(9,10).pow(3 - differences).multiply(q(1,10).pow(differences));
        }).toList();
    }

    @Test void coordinateAndMajorityReverseWithLatentSourceCorrelation() {
        var channel = IntStream.range(0, 8).mapToObj(FiniteInformationTest::flips).toList();
        var coordinate = new Observation(IntStream.range(0, 8).mapToObj(x -> (x & 1) != 0).toList());
        var majority = new Observation(IntStream.range(0, 8).mapToObj(x -> Integer.bitCount(x) >= 2).toList());
        var uniform = new Source(Collections.nCopies(8, q(1,8)), channel);
        var latent = new Source(IntStream.range(0, 8).mapToObj(x ->
            channel.get(0).get(x).add(channel.get(7).get(x)).multiply(q(1,2))).toList(), channel);
        var iid = FiniteInformation.compare(uniform, coordinate, majority, 8, LIMITS, () -> false);
        assertEquals(Order.LEFT_GREATER, iid.order(), iid::reason);
        inRange(iid.left().orElseThrow().bits(), 53100, 53101);
        inRange(iid.right().orElseThrow().bits(), 45724, 45725);
        var correlated = FiniteInformation.compare(latent, coordinate, majority, 8, LIMITS, () -> false);
        assertEquals(Order.RIGHT_GREATER, correlated.order(), correlated::reason);
        inRange(correlated.left().orElseThrow().bits(), 64704, 64705);
        inRange(correlated.right().orElseThrow().bits(), 70868, 70869);
    }

    private static void inRange(Interval interval, long min, long max) {
        assertTrue(interval.lower().compareTo(q(min,100000)) >= 0);
        assertTrue(interval.upper().compareTo(q(max,100000)) <= 0);
    }

    @Test void identityAndIndependentChannelGiveExactEndpointsEvenWithZeroMasses() {
        assertEquals(new Interval(ONE, ONE), analyze(IDENTITY, BIT).bits());
        var independent = new Source(List.of(q(1,4), ZERO, q(3,4)),
            Collections.nCopies(3, List.of(ONE, ZERO)));
        var bit = new Observation(List.of(false, true, true));
        var evidence = analyze(independent, bit);
        assertEquals(new Interval(ZERO, ZERO), evidence.bits());
        assertEquals(List.of(List.of(q(1,4), ZERO), List.of(q(3,4), ZERO)), evidence.joint());
        assertEquals(new Interval(ZERO, ZERO), analyze(IDENTITY, new Observation(List.of(true,true))).bits());
    }

    @Test void biasedNoiselessBitHasBinaryEntropy() {
        var biased = new Source(List.of(q(1,4), q(3,4)), IDENTITY.channel());
        inRange(analyze(biased, BIT).bits(), 81127, 81128);
    }

    @Test void overlapAndTouchingIntervalsRemainUndecided() {
        var result = FiniteInformation.compare(IDENTITY, BIT, new Observation(List.of(true,false)),
            1, LIMITS, () -> false);
        assertEquals(Order.UNDECIDED, result.order());
        var noisy = new Source(List.of(q(1,4), q(3,4)), IDENTITY.channel());
        assertEquals(Order.UNDECIDED, FiniteInformation.compare(noisy, BIT,
            new Observation(List.of(true,false)), 1, LIMITS, () -> false).order());
    }

    @Test void aGenuineDifferenceNeedsAdequatePrecision() {
        var source = new Source(List.of(q(33,100), q(34,100), q(33,100)), List.of(
            List.of(ONE, ZERO, ZERO), List.of(ZERO, ONE, ZERO), List.of(ZERO, ZERO, ONE)));
        var left = new Observation(List.of(true, false, false));
        var right = new Observation(List.of(false, true, false));
        assertEquals(Order.UNDECIDED, FiniteInformation.compare(source, left, right, 1, LIMITS, () -> false).order());
        assertEquals(Order.RIGHT_GREATER, FiniteInformation.compare(source, left, right, 2, LIMITS, () -> false).order());
    }

    @Test void logarithmRemainderContainsAnIndependentlyCertifiedEntropyBracket() {
        // H(1/3) = log2(3) - 2/3. The bit length of 3^n brackets n*log2(3)
        // between two consecutive integers without any approximation to a logarithm.
        var source = new Source(List.of(q(1,3), q(2,3)), IDENTITY.channel());
        int n = 16384;
        int k = BigInteger.valueOf(3).pow(n).bitLength() - 1;
        var oracleLower = q(k,n).subtract(q(2,3));
        var oracleUpper = q(k+1,n).subtract(q(2,3));
        var interval = FiniteInformation.analyze(source, BIT, 2, LIMITS, () -> false)
            .evidence().orElseThrow().bits();
        assertTrue(interval.lower().compareTo(oracleLower) <= 0);
        assertTrue(interval.upper().compareTo(oracleUpper) >= 0);
    }

    @Test void missingEvidenceIsInvalid() {
        assertEquals(FiniteInformationVerifier.Status.INVALID, verify(IDENTITY, BIT, null).status());
    }

    @Test void verifierRejectsTamperedWitnessAndReboundPriorChannelOrTable() {
        var evidence = analyze(IDENTITY, BIT);
        var flipped = new Observation(List.of(true, false));
        var changed = new Source(List.of(q(1,4), q(3,4)), IDENTITY.channel());
        var swapped = new Source(IDENTITY.probabilities(), List.of(List.of(ZERO, ONE), List.of(ONE, ZERO)));
        assertFalse(verify(changed, BIT, evidence).valid());
        assertFalse(verify(swapped, BIT, evidence).valid());
        assertFalse(verify(IDENTITY, flipped, evidence).valid());
        assertFalse(verify(IDENTITY, BIT, new Evidence(IDENTITY, BIT, evidence.terms(),
            evidence.joint().reversed(), evidence.bits())).valid());
        assertFalse(verify(IDENTITY, BIT, new Evidence(IDENTITY, BIT, evidence.terms(),
            evidence.joint(), new Interval(ZERO, ZERO))).valid());
        assertTrue(verify(new Source(new ArrayList<>(IDENTITY.probabilities()), IDENTITY.channel()),
            new Observation(BIT.values()), evidence).valid());
    }

    @Test void mutableInputsAreSnapshottedAtEachLevel() {
        var probabilities = new ArrayList<>(IDENTITY.probabilities());
        var row = new ArrayList<>(IDENTITY.channel().getFirst());
        var rows = new ArrayList<>(List.of(row, IDENTITY.channel().getLast()));
        var src = new Source(probabilities, rows);
        var bits = new ArrayList<>(BIT.values());
        var observation = new Observation(bits);
        row.set(0,ZERO); rows.clear(); probabilities.clear(); bits.clear();
        assertEquals(IDENTITY, src);
        assertEquals(BIT, observation);
        assertThrows(UnsupportedOperationException.class, () -> analyze(src, observation).joint().get(0).clear());
    }

    @Test void invalidDistributionsAndDimensionsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> analyze(
            new Source(List.of(ONE, ONE), IDENTITY.channel()), BIT));
        assertThrows(IllegalArgumentException.class, () -> analyze(
            new Source(IDENTITY.probabilities(), List.of(List.of(q(-1,2), q(3,2)), List.of(ONE, ZERO))), BIT));
        assertThrows(IllegalArgumentException.class, () -> analyze(
            new Source(IDENTITY.probabilities(), List.of(List.of(ONE, ONE), List.of(ONE, ZERO))), BIT));
        assertThrows(IllegalArgumentException.class, () -> analyze(
            new Source(IDENTITY.probabilities(), List.of(List.of(ONE), List.of(ONE, ZERO))), BIT));
        assertThrows(IllegalArgumentException.class, () -> analyze(IDENTITY, new Observation(List.of(true))));
    }

    @Test void budgetTimeBitAndCancellationStopsNeverYieldEvidence() {
        var valid = analyze(IDENTITY, BIT);
        var cheap = new IterationLimits(1, 1000, 1000);
        assertEquals("WORK_LIMIT", FiniteInformation.analyze(IDENTITY, BIT, 8, cheap, () -> false).reason());
        assertEquals("TERM_LIMIT", FiniteInformation.analyze(IDENTITY, BIT, 8,
            new IterationLimits(10000, 1, 1000), () -> false).reason());
        assertEquals("CANCELLED", FiniteInformation.compare(IDENTITY, BIT, BIT, 8, LIMITS, () -> true).reason());
        assertEquals(FiniteInformationVerifier.Status.UNAVAILABLE,
            FiniteInformationVerifier.verify(IDENTITY, BIT, valid, cheap, () -> false).status());
        var timed = FiniteInformation.analyze(IDENTITY, BIT, 8, new IterationLimits(10000, 1000, 1),
            () -> { java.util.concurrent.locks.LockSupport.parkNanos(5_000_000); return false; });
        assertEquals("TIME_LIMIT", timed.reason());
        var tiny = new ExactRational(BigInteger.ONE, BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS));
        var big = new Source(List.of(tiny, ONE.subtract(tiny)), IDENTITY.channel());
        var bigResult = FiniteInformation.analyze(big, BIT, 8, LIMITS, () -> false);
        assertEquals("RUNTIME_BIT_LIMIT", bigResult.reason());
        assertTrue(bigResult.evidence().isEmpty());
    }

    @Test void directCheckerReservesSimultaneousMarginalsAndLogarithmIntervals() {
        var source = new Source(List.of(ONE), List.of(List.of(ONE)));
        var observation = new Observation(List.of(false));
        var evidence = analyze(source, observation);
        // 10 source/observation/evidence slots, 4 working marginal/column slots,
        // and 8 interval endpoints for the summation and logarithm kernel.
        var small = new IterationLimits(LIMITS.maximumWork(), 21, LIMITS.timeoutMillis());
        assertEquals("TERM_LIMIT", FiniteInformationVerifier.verify(source, observation, evidence, small, () -> false).reason());
        var enough = new IterationLimits(LIMITS.maximumWork(), 22, LIMITS.timeoutMillis());
        assertTrue(FiniteInformationVerifier.verify(source, observation, evidence, enough, () -> false).valid());
    }

    @Test void comparisonSharesBudgetBetweenConstructionAndBothChecks() {
        var first = FiniteInformation.analyze(IDENTITY, BIT, 8, LIMITS, () -> false);
        assertTrue(first.evidence().isPresent());
        var incomplete = FiniteInformation.compare(IDENTITY, BIT, BIT, 8,
            LIMITS.withMaximumWork(first.work() + 1), () -> false);
        assertEquals(Order.UNAVAILABLE, incomplete.order());
        assertTrue(incomplete.left().isEmpty() && incomplete.right().isEmpty());
        var terms = new IterationLimits(LIMITS.maximumWork(), 35, LIMITS.timeoutMillis());
        assertTrue(FiniteInformation.analyze(IDENTITY, BIT, 8, terms, () -> false).evidence().isPresent());
        var retained = FiniteInformation.compare(IDENTITY, BIT, new Observation(List.of(true,false)),
            8, terms, () -> false);
        assertEquals("TERM_LIMIT", retained.reason());
    }

    private static Evidence analyze(Source source, Observation bit) {
        return FiniteInformation.analyze(source, bit, 8, LIMITS, () -> false).evidence().orElseThrow();
    }

    private static FiniteInformationVerifier.Verification verify(Source source, Observation bit, Evidence evidence) {
        return FiniteInformationVerifier.verify(source, bit, evidence, LIMITS, () -> false);
    }
}
