package de.regelsuche.math.algorithms.information;

import de.regelsuche.math.algorithms.information.FiniteInformation.Source;
import de.regelsuche.math.algorithms.information.FiniteInformation.Evidence;
import de.regelsuche.math.algorithms.information.FiniteInformation.Interval;
import de.regelsuche.math.algorithms.information.FiniteInformation.Observation;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Request;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Certificate;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Status;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InformationSynthesisTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000_000, 100_000, 60_000);

    static ExactRational q(long numerator, long denominator) {
        return new ExactRational(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator));
    }

    static Source noisyBits(boolean latent) {
        var channel = IntStream.range(0, 8).mapToObj(x -> IntStream.range(0, 8).mapToObj(y -> {
            int different = Integer.bitCount(x ^ y);
            return q(9, 10).pow(3 - different).multiply(q(1, 10).pow(different));
        }).toList()).toList();
        var probabilities = latent ? IntStream.range(0, 8).mapToObj(x ->
            channel.get(0).get(x).add(channel.get(7).get(x)).multiply(q(1, 2))).toList()
            : Collections.nCopies(8, q(1, 8));
        return new Source(probabilities, channel);
    }

    static Source asymmetric() {
        return new Source(List.of(q(1, 2), q(1, 3), q(1, 6)), List.of(
            List.of(q(4, 5), q(1, 5), q(0, 1)),
            List.of(q(1, 10), q(3, 5), q(3, 10)),
            List.of(q(1, 4), q(0, 1), q(3, 4))));
    }

    @Test void synthesizesOverEveryTruthTableModuloComplement() {
        var request = new Request(noisyBits(false), 8, q(1, 100000));
        var result = InformationSynthesis.search(request, 128, LIMITS, () -> false);
        assertEquals(Status.COMPLETE, result.status(), result::reason);
        var certificate = result.certificate().orElseThrow();
        assertEquals(128, certificate.candidates().size());
        assertTrue(certificate.classComplete());
        assertTrue(certificate.epsilonOptimal());
        assertFalse(certificate.strictlyBestModuloComplement());
        assertTrue(certificate.optimum().lower().compareTo(q(53100, 100000)) >= 0);
        assertTrue(certificate.optimum().upper().compareTo(q(53101, 100000)) <= 0);
        assertTrue(InformationSynthesisVerifier.verify(request, certificate, LIMITS, () -> false).valid());
        compareEveryTruthTableWithIndependentReference(request.source(), certificate);
    }

    @Test void latentSourceAndAsymmetricChannelAreSynthesizedFromTheSuppliedLaw() {
        for (var source : List.of(noisyBits(true), asymmetric())) {
            var request = new Request(source, 8, q(1, 100000));
            var result = InformationSynthesis.search(request, 128, LIMITS, () -> false);
            assertEquals(Status.COMPLETE, result.status(), result::reason);
            var certificate = result.certificate().orElseThrow();
            assertTrue(certificate.epsilonOptimal());
            assertTrue(certificate.strictlyBestModuloComplement());
            compareEveryTruthTableWithIndependentReference(source, certificate);
            if (source.probabilities().size() == 8) {
                assertTrue(certificate.optimum().lower().compareTo(q(70868, 100000)) >= 0);
                assertTrue(certificate.optimum().upper().compareTo(q(70869, 100000)) <= 0);
            }
        }
    }

    /** Independent exhaustive reference: all 2^n tables, including both complements, with direct double logs. */
    private static void compareEveryTruthTableWithIndependentReference(Source source, Certificate certificate) {
        int size = source.probabilities().size();
        double maximum = Double.NEGATIVE_INFINITY;
        double chosen = referenceInformation(source, certificate.best().observation());
        for (int mask = 0; mask < 1 << size; mask++) {
            int code = mask;
            var observation = new Observation(IntStream.range(0, size).mapToObj(index -> (code & 1 << index) != 0).toList());
            double value = referenceInformation(source, observation);
            maximum = Math.max(maximum, value);
            int canonical = (mask & 1) == 0 ? mask : mask ^ ((1 << size) - 1);
            var interval = certificate.candidates().get(canonical >>> 1).bits();
            assertTrue(asDouble(interval.lower()) <= value + 1e-12);
            assertTrue(asDouble(interval.upper()) >= value - 1e-12);
        }
        assertEquals(maximum, chosen, 1e-12);
        assertTrue(asDouble(certificate.optimum().lower()) <= maximum + 1e-12);
        assertTrue(asDouble(certificate.optimum().upper()) >= maximum - 1e-12);
    }

    private static double referenceInformation(Source source, Observation observation) {
        int width = source.channel().getFirst().size();
        var joint = new double[width][2];
        var rows = new double[2];
        var columns = new double[width];
        for (int y = 0; y < width; y++) {
            for (int x = 0; x < source.probabilities().size(); x++) {
                int bit = observation.values().get(x) ? 1 : 0;
                double mass = asDouble(source.probabilities().get(x)) * asDouble(source.channel().get(x).get(y));
                joint[y][bit] += mass;
                columns[y] += mass;
                rows[bit] += mass;
            }
        }
        double information = 0;
        for (int y = 0; y < width; y++) {
            for (int bit = 0; bit < 2; bit++) {
                double mass = joint[y][bit];
                if (mass > 0) information += mass * StrictMath.log(mass / rows[bit] / columns[y]) / StrictMath.log(2);
            }
        }
        return information;
    }

    private static double asDouble(ExactRational value) {
        return new java.math.BigDecimal(value.numerator()).divide(new java.math.BigDecimal(value.denominator()),
            java.math.MathContext.DECIMAL64).doubleValue();
    }

    @Test void candidatePrefixIsIncompleteAndUsesTheFullClassUpperBound() {
        var request = new Request(asymmetric(), 8, q(1, 100000));
        var result = InformationSynthesis.search(request, 2, LIMITS, () -> false);
        assertEquals(Status.INCOMPLETE, result.status());
        assertEquals("CANDIDATE_LIMIT", result.reason());
        var certificate = result.certificate().orElseThrow();
        assertEquals(2, certificate.candidates().size());
        assertFalse(certificate.classComplete());
        assertFalse(certificate.strictlyBestModuloComplement());
        assertFalse(certificate.epsilonOptimal());
        assertEquals(ExactRational.ONE, certificate.optimum().upper());
        assertTrue(InformationSynthesisVerifier.verify(request, certificate, LIMITS, () -> false).valid());
        var forged = new Certificate(request, certificate.candidates(), certificate.bestIndex(),
            certificate.optimum(), true, certificate.epsilonOptimal(), false);
        assertFalse(InformationSynthesisVerifier.verify(request, forged, LIMITS, () -> false).valid());
    }

    @Test void universalOneBitBoundCanProveOptimalityBeforeClassCompletion() {
        var zero = ExactRational.ZERO;
        var one = ExactRational.ONE;
        var source = new Source(List.of(q(1, 2), q(1, 2), zero),
            List.of(List.of(one, zero), List.of(zero, one), List.of(one, zero)));
        var request = new Request(source, 1, zero);
        var result = InformationSynthesis.search(request, 2, LIMITS, () -> false);
        assertEquals(Status.INCOMPLETE, result.status());
        var certificate = result.certificate().orElseThrow();
        assertFalse(certificate.classComplete());
        assertTrue(certificate.epsilonOptimal());
        assertEquals(new Interval(one, one), certificate.optimum());
        assertFalse(certificate.strictlyBestModuloComplement());
    }

    @Test void unresolvedIntervalsDoNotProveAStrictWinnerOrAnArbitrarilySmallEpsilon() {
        var one = ExactRational.ONE;
        var zero = ExactRational.ZERO;
        var source = new Source(List.of(q(33, 100), q(34, 100), q(33, 100)), List.of(
            List.of(one, zero, zero), List.of(zero, one, zero), List.of(zero, zero, one)));
        var coarse = InformationSynthesis.search(new Request(source, 1, q(1, 100000)), 4, LIMITS, () -> false);
        assertEquals(Status.COMPLETE, coarse.status());
        assertFalse(coarse.certificate().orElseThrow().epsilonOptimal());
        assertFalse(coarse.certificate().orElseThrow().strictlyBestModuloComplement());
        var finer = InformationSynthesis.search(new Request(source, 8, q(1, 100000)), 4, LIMITS, () -> false);
        assertTrue(finer.certificate().orElseThrow().epsilonOptimal());
        assertTrue(finer.certificate().orElseThrow().strictlyBestModuloComplement());
        compareEveryTruthTableWithIndependentReference(source, finer.certificate().orElseThrow());
    }

    @Test void singletonAndIndependentChannelsHaveExactZeroOptima() {
        for (var probabilities : List.of(List.of(ExactRational.ONE), List.of(q(1, 4), q(3, 4)))) {
            var source = new Source(probabilities, Collections.nCopies(probabilities.size(), List.of(ExactRational.ONE)));
            var result = InformationSynthesis.search(new Request(source, 1, ExactRational.ZERO), 2, LIMITS, () -> false);
            assertEquals(Status.COMPLETE, result.status());
            assertEquals(new Interval(ExactRational.ZERO, ExactRational.ZERO), result.certificate().orElseThrow().optimum());
            assertTrue(result.certificate().orElseThrow().epsilonOptimal());
            assertEquals(probabilities.size() == 1, result.certificate().orElseThrow().strictlyBestModuloComplement());
        }
    }

    @Test void sourcePrecisionEpsilonAndCandidateCertificateMutationsAreRejected() {
        var request = new Request(asymmetric(), 8, q(1, 100000));
        var certificate = InformationSynthesis.search(request, 4, LIMITS, () -> false).certificate().orElseThrow();
        var changed = new Source(request.source().probabilities().reversed(), request.source().channel());
        for (var rebound : List.of(new Request(changed, 8, request.epsilon()),
                new Request(request.source(), 7, request.epsilon()), new Request(request.source(), 8, ExactRational.ZERO))) {
            assertFalse(InformationSynthesisVerifier.verify(rebound, certificate, LIMITS, () -> false).valid());
        }
        var first = certificate.candidates().get(1);
        var changedObservation = new Observation(List.of(false, false, true));
        var altered = new Evidence(first.source(), changedObservation, first.terms(), first.joint(), first.bits());
        var candidates = new ArrayList<>(certificate.candidates());
        candidates.set(1, altered);
        assertFalse(verify(request, copy(certificate, candidates, certificate.bestIndex(), certificate.optimum())));
        candidates.set(1, new Evidence(first.source(), first.observation(), first.terms(),
            first.joint().reversed(), first.bits()));
        assertFalse(verify(request, copy(certificate, candidates, certificate.bestIndex(), certificate.optimum())));
        candidates.set(1, new Evidence(first.source(), first.observation(), first.terms(),
            first.joint(), new Interval(ExactRational.ZERO, ExactRational.ZERO)));
        assertFalse(verify(request, copy(certificate, candidates, certificate.bestIndex(), certificate.optimum())));
        assertFalse(verify(request, copy(certificate, certificate.candidates().reversed(), certificate.bestIndex(), certificate.optimum())));
        assertFalse(verify(request, copy(certificate, certificate.candidates(), 0, certificate.optimum())));
        assertFalse(verify(request, copy(certificate, certificate.candidates(), certificate.bestIndex(),
            new Interval(ExactRational.ZERO, ExactRational.ONE))));
        assertFalse(InformationSynthesisVerifier.verify(request, null, LIMITS, () -> false).valid());
    }

    private static Certificate copy(Certificate original, List<Evidence> candidates, int best, Interval interval) {
        return new Certificate(original.source(), candidates, best, interval, original.classComplete(),
            original.epsilonOptimal(), original.strictlyBestModuloComplement());
    }

    private static boolean verify(Request request, Certificate certificate) {
        return InformationSynthesisVerifier.verify(request, certificate, LIMITS, () -> false).valid();
    }

    @Test void sourcesAndCandidateListsAreSnapshots() {
        var probabilities = new ArrayList<>(asymmetric().probabilities());
        var first = new ArrayList<>(asymmetric().channel().getFirst());
        var channel = new ArrayList<>(asymmetric().channel());
        channel.set(0, first);
        var source = new Source(probabilities, channel);
        first.clear(); probabilities.clear(); channel.clear();
        var request = new Request(source, 8, q(1, 100000));
        var certificate = InformationSynthesis.search(request, 4, LIMITS, () -> false).certificate().orElseThrow();
        var candidates = new ArrayList<>(certificate.candidates());
        var copied = copy(certificate, candidates, certificate.bestIndex(), certificate.optimum());
        candidates.clear();
        assertEquals(4, copied.candidates().size());
        assertTrue(verify(request, copied));
        assertThrows(UnsupportedOperationException.class, () -> copied.candidates().clear());
    }

    @Test void workCellsBitsDeadlineAndCancellationDoNotBecomeCompleteness() {
        var request = new Request(asymmetric(), 8, q(1, 100000));
        assertEquals("WORK_LIMIT", InformationSynthesis.search(request, 4, LIMITS.withMaximumWork(1), () -> false).reason());
        assertEquals("TERM_LIMIT", InformationSynthesis.search(request, 4,
            new IterationLimits(100_000_000, 10, 30_000), () -> false).reason());
        assertEquals("CANCELLED", InformationSynthesis.search(request, 4, LIMITS, () -> true).reason());
        var timed = InformationSynthesis.search(request, 4, new IterationLimits(100_000_000, 100_000, 1),
            () -> { java.util.concurrent.locks.LockSupport.parkNanos(5_000_000); return false; });
        assertEquals("TIME_LIMIT", timed.reason());
        var tiny = new ExactRational(BigInteger.ONE, BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS));
        var source = new Source(List.of(tiny, ExactRational.ONE.subtract(tiny)),
            Collections.nCopies(2, List.of(ExactRational.ONE)));
        var tooBig = InformationSynthesis.search(new Request(source, 8, ExactRational.ZERO), 2, LIMITS, () -> false);
        assertEquals("RUNTIME_BIT_LIMIT", tooBig.reason());
        assertTrue(tooBig.certificate().isEmpty());
    }

    @Test void allNestedAnalysisAndVerificationWorkIsPaidBeforeLateCancellation() {
        var request = new Request(asymmetric(), 8, q(1, 100000));
        var callbacks = new AtomicInteger();
        var full = InformationSynthesis.search(request, 4, LIMITS, () -> { callbacks.incrementAndGet(); return false; });
        var proof = full.certificate().orElseThrow();
        long standalone = InformationSynthesisVerifier.verify(request, proof, LIMITS, () -> false).work();
        long candidateWork = 0;
        for (var candidate : proof.candidates()) {
            candidateWork += FiniteInformation.analyze(request.source(), candidate.observation(),
                request.logarithmTerms(), LIMITS, () -> false).work();
        }
        assertTrue(full.work() >= candidateWork + standalone);
        var stopped = InformationSynthesis.search(request, 4, LIMITS.withMaximumWork(full.work() - 1), () -> false);
        assertEquals("WORK_LIMIT", stopped.reason());
        assertTrue(stopped.certificate().isEmpty());
        var late = new AtomicInteger();
        var cancelled = InformationSynthesis.search(request, 4, LIMITS, () -> late.incrementAndGet() >= callbacks.get() - 1);
        assertEquals("CANCELLED", cancelled.reason());
        assertTrue(cancelled.work() >= full.work() - 5);
        assertTrue(cancelled.certificate().isEmpty());
    }

    @Test void verifierAlsoReservesEverySuppliedRetainedCandidate() {
        var request = new Request(asymmetric(), 8, q(1, 100000));
        var proof = InformationSynthesis.search(request, 4, LIMITS, () -> false).certificate().orElseThrow();
        var candidates = Collections.nCopies(1000, proof.candidates().getFirst());
        var invalid = copy(proof, candidates, proof.bestIndex(), proof.optimum());
        var result = InformationSynthesisVerifier.verify(request, invalid,
            new IterationLimits(100_000_000, 100, 30_000), () -> false);
        assertEquals(InformationSynthesisVerifier.Status.UNAVAILABLE, result.status());
        assertEquals("TERM_LIMIT", result.reason());
        assertThrows(IllegalArgumentException.class,
            () -> new Request(asymmetric(), 0, ExactRational.ZERO));
        assertThrows(IllegalArgumentException.class,
            () -> new Request(asymmetric(), 1, ExactRational.ONE.negate()));
    }

    @Test void workLimitStopsUntrustedShapeTraversalBeforeScanningAllRowsOrCandidates() {
        var source = new Source(List.of(ExactRational.ONE), List.of(List.of(ExactRational.ONE)));
        var request = new Request(source, 1, ExactRational.ZERO);
        var zero = new Interval(ExactRational.ZERO, ExactRational.ZERO);
        var observation = new Observation(List.of(false));
        var manyRows = new Evidence(source, observation, 1,
            Collections.nCopies(20_000, List.<ExactRational>of()), zero);
        var emptyJoint = new Evidence(source, observation, 1, List.of(), zero);
        var proofs = List.of(
            new Certificate(request, List.of(manyRows), 0, zero, true, true, true),
            new Certificate(request, Collections.nCopies(20_000, emptyJoint), 0, zero, true, true, true));
        for (var proof : proofs) {
            var callbacks = new AtomicInteger();
            var result = InformationSynthesisVerifier.verify(request, proof,
                new IterationLimits(1, 1_000_000, 30_000), () -> { callbacks.incrementAndGet(); return false; });
            assertEquals(InformationSynthesisVerifier.Status.UNAVAILABLE, result.status());
            assertEquals("WORK_LIMIT", result.reason());
            assertEquals(1, result.work());
            assertTrue(callbacks.get() <= 16,
                () -> "A one-unit budget traversed the supplied shape: " + callbacks.get() + " checkpoints");
        }
    }
}
