package de.regelsuche.math.algorithms.sampling;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter.Factor;
import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter.Problem;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler.Law;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler.Weighting;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ConditionalCountSamplerTest {
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 200_000, 20_000);

    @Test void ranksPartitionTheWholeWeightedAndUniformSpaces() {
        var sources = List.of(
            new Law(new Problem(0, List.of(), Map.of()), Weighting.UNIFORM_FEASIBLE),
            new Law(new Problem(3, List.of(factor(List.of(0, 1), 1, 1, 1, 0),
                factor(List.of(1, 2), 1, 1, 1, 0)), Map.of()), Weighting.UNIFORM_FEASIBLE),
            new Law(new Problem(3, List.of(factor(List.of(0, 2), 2, 0, 3, 1)), Map.of(1, true)),
                Weighting.INTEGER_PRODUCT));
        for (var law : sources) {
            BigInteger offset = BigInteger.ZERO;
            for (var assignment : all(law.problem().variableCount())) {
                BigInteger mass = weight(law.problem(), assignment);
                if (mass.signum() == 0) continue;
                var ranked = ConditionalCountSampler.rank(law, assignment, 32, LIMITS, () -> false);
                assertEquals(ConditionalCountSampler.Status.VERIFIED, ranked.status(), ranked.reason());
                var interval = ranked.certificate().orElseThrow();
                assertEquals(offset, interval.firstRank());
                assertEquals(mass, interval.mass());
                for (BigInteger rank = offset; rank.compareTo(offset.add(mass)) < 0; rank = rank.add(BigInteger.ONE)) {
                    var result = ConditionalCountSampler.unrank(law, rank, 32, LIMITS, () -> false);
                    var certificate = result.certificate().orElseThrow();
                    assertEquals(assignment, certificate.assignment());
                    assertEquals(offset, certificate.firstRank());
                    assertEquals(mass, certificate.mass());
                    assertTrue(ConditionalCountVerifier.verify(law, certificate, LIMITS, () -> false).valid());
                }
                offset = offset.add(mass);
            }
            assertEquals(ConditionalCountSampler.Status.INVALID,
                ConditionalCountSampler.unrank(law, offset, 32, LIMITS, () -> false).status());
        }
    }

    @Test void randomRanksUseRejectionAndChargeEveryBit() {
        var law = new Law(new Problem(2, List.of(factor(List.of(0, 1), 1, 1, 1, 0)), Map.of()),
            Weighting.UNIFORM_FEASIBLE);
        boolean[] bits = {true, true, true, false}; // 3 is rejected, 2 is accepted.
        var cursor = new AtomicInteger();
        var result = ConditionalCountSampler.sample(law, () -> bits[cursor.getAndIncrement()], 16, LIMITS, () -> false);
        assertEquals(4, result.randomBits());
        assertEquals(4, cursor.get());
        var certificate = result.certificate().orElseThrow();
        assertEquals(BigInteger.TWO, certificate.rank());
        assertEquals(List.of(BigInteger.valueOf(3), BigInteger.TWO), certificate.draw().orElseThrow().attempts());
        assertTrue(ConditionalCountVerifier.verify(law, certificate, LIMITS, () -> false).valid());
    }

    @Test void emptySourceAndResourceStopsDoNotProduceSamples() {
        var empty = new Law(new Problem(1, List.of(factor(List.of(0), 0, 0)), Map.of()), Weighting.UNIFORM_FEASIBLE);
        assertEquals(ConditionalCountSampler.Status.EMPTY,
            ConditionalCountSampler.sample(empty, () -> fail("No bits for an empty law"), 16, LIMITS, () -> false).status());
        var law = new Law(new Problem(3, List.of(), Map.of()), Weighting.UNIFORM_FEASIBLE);
        assertEquals("CANDIDATE_LIMIT", ConditionalCountSampler.unrank(law, BigInteger.ZERO, 1, LIMITS, () -> false).reason());
        assertEquals("CANCELLED", ConditionalCountSampler.unrank(law, BigInteger.ZERO, 16, LIMITS, () -> true).reason());
        assertEquals("TERM_LIMIT", ConditionalCountSampler.unrank(law, BigInteger.ZERO, 16,
            new IterationLimits(10_000, 1, 20_000), () -> false).reason());
        assertEquals("WORK_LIMIT", ConditionalCountSampler.unrank(law, BigInteger.ZERO, 16,
            new IterationLimits(1, 200_000, 20_000), () -> false).reason());
    }

    @Test void sourceAndIntervalMutationsAreRejected() {
        var law = new Law(new Problem(2, List.of(), Map.of()), Weighting.UNIFORM_FEASIBLE);
        var certificate = ConditionalCountSampler.unrank(law, BigInteger.ONE, 16, LIMITS, () -> false).certificate().orElseThrow();
        var changed = new Law(new Problem(2, List.of(), Map.of(0, true)), Weighting.UNIFORM_FEASIBLE);
        assertFalse(ConditionalCountVerifier.verify(changed, certificate, LIMITS, () -> false).valid());
        var forged = new ConditionalCountSampler.Certificate(law, certificate.rank(), certificate.assignment(),
            certificate.firstRank().add(BigInteger.ONE), certificate.mass(), certificate.total(), certificate.branches(), certificate.draw());
        assertFalse(ConditionalCountVerifier.verify(law, forged, LIMITS, () -> false).valid());
        var nonuniform = new Law(new Problem(1, List.of(factor(List.of(0), 1, 2)), Map.of()), Weighting.UNIFORM_FEASIBLE);
        assertEquals(ConditionalCountSampler.Status.INVALID,
            ConditionalCountSampler.unrank(nonuniform, BigInteger.ZERO, 16, LIMITS, () -> false).status());
    }

    @Test void independentEnumerationChecksEveryPartitionOnUnseenFactorSystems() {
        var random = new Random(7391);
        for (int trial = 0; trial < 18; trial++) {
            var factors = new ArrayList<Factor>();
            for (int edge = 0; edge < 3; edge++) {
                var values = new ArrayList<BigInteger>();
                for (int row = 0; row < 4; row++) values.add(BigInteger.valueOf(random.nextInt(3)));
                factors.add(new Factor(List.of(edge, edge + 1), values));
            }
            var law = new Law(new Problem(4, factors, trial % 2 == 0 ? Map.of(2, false) : Map.of()), Weighting.INTEGER_PRODUCT);
            var oracle = all(4);
            var total = oracle.stream().map(a -> weight(law.problem(), a)).reduce(BigInteger.ZERO, BigInteger::add);
            for (BigInteger rank = BigInteger.ZERO; rank.compareTo(total) < 0; rank = rank.add(BigInteger.ONE)) {
                var result = ConditionalCountSampler.unrank(law, rank, 16, LIMITS, () -> false);
                assertEquals(ConditionalCountSampler.Status.VERIFIED, result.status(), result.reason());
                var sample = result.certificate().orElseThrow();
                assertEquals(total, sample.total().total());
                for (var branch : sample.branches()) {
                    for (var child : List.of(branch.whenFalse(), branch.whenTrue())) {
                        var mass = oracle.stream().map(a -> weight(child.source(), a)).reduce(BigInteger.ZERO, BigInteger::add);
                        assertEquals(mass, child.total());
                    }
                }
            }
        }
    }

    @Test void oversizedIntegersTimeoutAndCancellationDuringEntropyRemainOpen() {
        var huge = BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS);
        var weighted = new Law(new Problem(1, List.of(new Factor(List.of(0), List.of(huge, BigInteger.ONE))), Map.of()), Weighting.INTEGER_PRODUCT);
        assertEquals("RUNTIME_BIT_LIMIT", ConditionalCountSampler.unrank(weighted, BigInteger.ZERO, 8, LIMITS, () -> false).reason());
        var law = new Law(new Problem(2, List.of(factor(List.of(0, 1), 1, 1, 1, 0)), Map.of()), Weighting.UNIFORM_FEASIBLE);
        var cancelled = new AtomicBoolean();
        var result = ConditionalCountSampler.sample(law, () -> { cancelled.set(true); return false; }, 8, LIMITS, cancelled::get);
        assertEquals("CANCELLED", result.reason());
        assertEquals(1, result.randomBits());
        assertTrue(result.certificate().isEmpty());
        var rejected = ConditionalCountSampler.sample(law, () -> true, 8, new IterationLimits(10_000, 200_000, 20_000), () -> false);
        assertEquals("WORK_LIMIT", rejected.reason());
        assertTrue(rejected.randomBits() > 0);
        assertTrue(rejected.certificate().isEmpty());
        var timed = ConditionalCountSampler.unrank(law, BigInteger.ZERO, 8, new IterationLimits(100_000, 200_000, 1), () -> {
            java.util.concurrent.locks.LockSupport.parkNanos(5_000_000); return false;
        });
        assertEquals("TIME_LIMIT", timed.reason());
    }

    @Test void forgedDrawAndChildCountsCannotAuthorizeAnAssignment() {
        var law = new Law(new Problem(2, List.of(), Map.of()), Weighting.UNIFORM_FEASIBLE);
        var certificate = ConditionalCountSampler.unrank(law, BigInteger.ZERO, 8, LIMITS, () -> false).certificate().orElseThrow();
        var badDraw = new ConditionalCountSampler.Certificate(law, certificate.rank(), certificate.assignment(), certificate.firstRank(),
            certificate.mass(), certificate.total(), certificate.branches(), Optional.of(new ConditionalCountSampler.RankDraw(2, List.of(BigInteger.ONE))));
        assertFalse(ConditionalCountVerifier.verify(law, badDraw, LIMITS, () -> false).valid());
        var branches = new ArrayList<>(certificate.branches());
        var first = branches.getFirst();
        branches.set(0, new ConditionalCountSampler.Branch(0, first.whenTrue(), first.whenFalse()));
        var swapped = new ConditionalCountSampler.Certificate(law, certificate.rank(), certificate.assignment(), certificate.firstRank(),
            certificate.mass(), certificate.total(), branches, Optional.empty());
        assertFalse(ConditionalCountVerifier.verify(law, swapped, LIMITS, () -> false).valid());
        assertEquals(ConditionalCountVerifier.Status.UNAVAILABLE,
            ConditionalCountVerifier.verify(law, certificate, LIMITS, () -> true).status());
    }

    static Factor factor(List<Integer> scope, int... values) {
        return new Factor(scope, java.util.Arrays.stream(values).mapToObj(BigInteger::valueOf).toList());
    }

    static List<List<Boolean>> all(int n) {
        var result = new ArrayList<List<Boolean>>();
        for (int mask = 0; mask < (1 << n); mask++) {
            var assignment = new ArrayList<Boolean>();
            for (int bit = n - 1; bit >= 0; bit--) assignment.add((mask & (1 << bit)) != 0);
            result.add(List.copyOf(assignment));
        }
        return result;
    }

    static BigInteger weight(Problem problem, List<Boolean> assignment) {
        for (var fixed : problem.fixed().entrySet())
            if (!assignment.get(fixed.getKey()).equals(fixed.getValue())) return BigInteger.ZERO;
        BigInteger result = BigInteger.ONE;
        for (var factor : problem.factors()) {
            int row = 0;
            for (int k = 0; k < factor.variables().size(); k++)
                if (assignment.get(factor.variables().get(k))) row |= 1 << k;
            result = result.multiply(factor.values().get(row));
        }
        return result;
    }
}
