package de.regelsuche.math.algorithms.reactions;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.reactions.ChemicalJumpProcess.Reaction;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.ObservationClass;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Outcome;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Request;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Certificate;
import de.regelsuche.math.algorithms.reactions.JumpObservationSearch.Witness;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JumpObservationSearchTest {
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 100_000, 30_000);

    static Reaction reaction(int[] reactants, int[] products, long rate) {
        return new Reaction(Monomial.of(reactants), Monomial.of(products), ExactRational.integer(rate));
    }

    static Request driftPair(List<String> species, int degree) {
        var forward = reaction(new int[]{2, 0}, new int[]{1, 1}, 1);
        var left = new ChemicalJumpProcess(species, List.of(forward,
            reaction(new int[]{1, 1}, new int[]{2, 0}, 3),
            reaction(new int[]{1, 1}, new int[]{0, 2}, 1)));
        var right = new ChemicalJumpProcess(species, List.of(forward,
            reaction(new int[]{1, 1}, new int[]{2, 0}, 2)));
        return new Request(left, right, new ObservationClass(degree));
    }

    @Test void synthesizesQuadraticObservableAfterEqualDrifts() {
        var linear = JumpObservationSearch.search(driftPair(List.of("A", "B"), 1), 10, LIMITS, () -> false);
        assertEquals(Outcome.EQUAL_THROUGH_DEGREE, linear.outcome(), linear::reason);
        var request = driftPair(List.of("A", "B"), 2);
        var result = JumpObservationSearch.search(request, 10, LIMITS, () -> false);
        assertEquals(Outcome.SEPARATING_OBSERVABLE, result.outcome(), result::reason);
        var certificate = result.certificate().orElseThrow();
        var witness = certificate.witness().orElseThrow();
        assertEquals(4, result.candidates());
        assertEquals(2, witness.observable().totalDegree());
        assertEquals(List.of(BigInteger.ONE, BigInteger.ONE), witness.population());
        assertEquals(ExactRational.integer(8), witness.leftValue());
        assertEquals(ExactRational.integer(6), witness.rightValue());
        assertNotEquals(witness.leftValue(), witness.rightValue());
        assertTrue(JumpObservationVerifier.verify(request, certificate, LIMITS, () -> false).valid());
    }

    @Test void speciesRenamingDoesNotChooseTheObservableOrChangeTheProof() {
        var original = JumpObservationSearch.search(driftPair(List.of("A", "B"), 2), 10, LIMITS, () -> false);
        var renamed = JumpObservationSearch.search(driftPair(List.of("substrate", "product"), 2), 10, LIMITS, () -> false);
        assertEquals(original.certificate().orElseThrow().witness(), renamed.certificate().orElseThrow().witness());
        assertFalse(JumpObservationVerifier.verify(driftPair(List.of("substrate", "product"), 2),
            original.certificate().orElseThrow(), LIMITS, () -> false).valid());
    }

    @Test void independentBirthFamilySeparatesAtAFeasibleBoundaryState() {
        var unitBirths = new ChemicalJumpProcess(List.of("population"),
            List.of(reaction(new int[]{0}, new int[]{1}, 2)));
        var pairBirths = new ChemicalJumpProcess(List.of("population"),
            List.of(reaction(new int[]{0}, new int[]{2}, 1)));
        var linear = new Request(unitBirths, pairBirths, new ObservationClass(1));
        assertEquals(Outcome.EQUAL_THROUGH_DEGREE, JumpObservationSearch.search(linear, 3, LIMITS, () -> false).outcome());
        var quadratic = new Request(unitBirths, pairBirths, new ObservationClass(2));
        var result = JumpObservationSearch.search(quadratic, 3, LIMITS, () -> false);
        var witness = result.certificate().orElseThrow().witness().orElseThrow();
        assertEquals(Monomial.of(2), witness.observable());
        assertEquals(List.of(BigInteger.ZERO), witness.population());
        assertEquals(ExactRational.integer(2), witness.leftValue());
        assertEquals(ExactRational.integer(4), witness.rightValue());
    }

    @Test void fallingFactorialsDisableConsumptionBelowTheReactantBoundary() {
        var consumption = new ChemicalJumpProcess(List.of("X"), List.of(reaction(new int[]{2}, new int[]{1}, 1)));
        var empty = new ChemicalJumpProcess(List.of("X"), List.of());
        var request = new Request(consumption, empty, new ObservationClass(1));
        var result = JumpObservationSearch.search(request, 2, LIMITS, () -> false);
        var certificate = result.certificate().orElseThrow();
        var witness = certificate.witness().orElseThrow();
        assertEquals(List.of(BigInteger.TWO), witness.population());
        assertEquals(ExactRational.integer(-2), witness.leftValue());
        for (long population : List.of(0L, 1L)) {
            var falseWitness = new Witness(Monomial.of(1), List.of(BigInteger.valueOf(population)),
                ExactRational.ZERO, ExactRational.ZERO);
            assertEquals("NO_SEPARATION", JumpObservationVerifier.verify(request,
                new Certificate(request, Outcome.SEPARATING_OBSERVABLE, Optional.of(falseWitness)), LIMITS, () -> false).reason());
        }
    }

    @Test void identicalGeneratorsCanHaveDifferentReactionListsAndVanishingRates() {
        var a = new ChemicalJumpProcess(List.of("A", "B", "C"), List.of(
            reaction(new int[]{1, 0, 0}, new int[]{0, 1, 0}, 2),
            reaction(new int[]{0, 1, 0}, new int[]{0, 0, 1}, 3)));
        var b = new ChemicalJumpProcess(a.species(), List.of(
            reaction(new int[]{1, 0, 0}, new int[]{0, 1, 0}, 1),
            reaction(new int[]{1, 0, 0}, new int[]{0, 1, 0}, 1),
            reaction(new int[]{0, 1, 0}, new int[]{0, 0, 1}, 3),
            reaction(new int[]{0, 0, 1}, new int[]{0, 0, 1}, 5),
            reaction(new int[]{Integer.MAX_VALUE, Integer.MAX_VALUE, 0}, new int[]{0, 0, 0}, 0)));
        for (var right : List.of(a, b)) {
            var request = new Request(a, right, new ObservationClass(3));
            var result = JumpObservationSearch.search(request, 20, LIMITS, () -> false);
            assertEquals(Outcome.EQUAL_THROUGH_DEGREE, result.outcome(), result::reason);
            assertEquals(20, result.candidates());
            assertTrue(result.certificate().orElseThrow().witness().isEmpty());
            assertTrue(JumpObservationVerifier.verify(request, result.certificate().orElseThrow(), LIMITS, () -> false).valid());
        }
    }

    @Test void degreeAndCandidateStopsHaveDifferentMathematicalMeanings() {
        var pair = driftPair(List.of("A", "B"), 2);
        var constant = new Request(pair.left(), pair.right(), new ObservationClass(0));
        var result = JumpObservationSearch.search(constant, 1, LIMITS, () -> false);
        assertEquals(Outcome.EQUAL_THROUGH_DEGREE, result.outcome());
        assertEquals(1, result.candidates());
        var stopped = JumpObservationSearch.search(pair, 3, LIMITS, () -> false);
        assertEquals(Outcome.INCOMPLETE, stopped.outcome());
        assertEquals("CANDIDATE_LIMIT", stopped.reason());
        assertTrue(stopped.certificate().isEmpty());
        var invented = new Certificate(pair, Outcome.EQUAL_THROUGH_DEGREE, Optional.empty());
        assertEquals("GENERATORS_DIFFER_IN_CLASS", JumpObservationVerifier.verify(pair, invented, LIMITS, () -> false).reason());
        assertFalse(JumpObservationVerifier.verify(pair,
            new Certificate(pair, Outcome.INCOMPLETE, Optional.empty()), LIMITS, () -> false).valid());
    }

    @Test void verifierRejectsSourceClassObservablePopulationAndValueMutations() {
        var request = driftPair(List.of("A", "B"), 2);
        var certificate = JumpObservationSearch.search(request, 10, LIMITS, () -> false).certificate().orElseThrow();
        var original = certificate.witness().orElseThrow();
        var changed = new Request(request.right(), request.left(), request.observations());
        assertEquals("SOURCE_OR_CLASS_MISMATCH", JumpObservationVerifier.verify(changed, certificate, LIMITS, () -> false).reason());
        assertEquals("SOURCE_OR_CLASS_MISMATCH", JumpObservationVerifier.verify(
            new Request(request.left(), request.right(), new ObservationClass(3)), certificate, LIMITS, () -> false).reason());
        var mutations = List.of(
            new Witness(Monomial.of(1, 0), original.population(), original.leftValue(), original.rightValue()),
            new Witness(Monomial.of(3, 0), original.population(), original.leftValue(), original.rightValue()),
            new Witness(original.observable(), List.of(BigInteger.ONE.negate(), BigInteger.ONE), original.leftValue(), original.rightValue()),
            new Witness(original.observable(), List.of(BigInteger.ZERO, BigInteger.ZERO), original.leftValue(), original.rightValue()),
            new Witness(original.observable(), original.population(), ExactRational.ZERO, original.rightValue()));
        for (var mutation : mutations) {
            assertFalse(JumpObservationVerifier.verify(request,
                new Certificate(request, Outcome.SEPARATING_OBSERVABLE, Optional.of(mutation)), LIMITS, () -> false).valid());
        }
        assertFalse(JumpObservationVerifier.verify(request, null, LIMITS, () -> false).valid());
    }

    @Test void mutableInputsAndWitnessPopulationsAreSnapshots() {
        var species = new ArrayList<>(List.of("X"));
        var powers = new ArrayList<>(List.of(1));
        var reaction = new Reaction(new Monomial(powers), Monomial.of(0), ExactRational.ONE);
        var reactions = new ArrayList<>(List.of(reaction));
        var source = new ChemicalJumpProcess(species, reactions);
        species.clear(); powers.set(0, 10); reactions.clear();
        assertEquals(List.of("X"), source.species());
        assertEquals(Monomial.of(1), source.reactions().getFirst().reactants());
        var population = new ArrayList<>(List.of(BigInteger.ONE));
        var witness = new Witness(Monomial.of(1), population, ExactRational.ONE.negate(), ExactRational.ZERO);
        population.clear();
        assertEquals(List.of(BigInteger.ONE), witness.population());
        assertThrows(UnsupportedOperationException.class, () -> witness.population().clear());
    }

    @Test void workCellsBitsDeadlineAndCancellationRemainIncomplete() {
        var request = driftPair(List.of("A", "B"), 2);
        assertEquals("WORK_LIMIT", JumpObservationSearch.search(request, 10, LIMITS.withMaximumWork(1), () -> false).reason());
        assertEquals("TERM_LIMIT", JumpObservationSearch.search(request, 10,
            new IterationLimits(20_000_000, 10, 30_000), () -> false).reason());
        assertEquals("CANCELLED", JumpObservationSearch.search(request, 10, LIMITS, () -> true).reason());
        var timed = JumpObservationSearch.search(request, 10, new IterationLimits(20_000_000, 100_000, 1),
            () -> { java.util.concurrent.locks.LockSupport.parkNanos(5_000_000); return false; });
        assertEquals("TIME_LIMIT", timed.reason());
        var huge = ExactRational.integer(BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS));
        var tooBig = new ChemicalJumpProcess(List.of("X"), List.of(new Reaction(Monomial.of(0), Monomial.of(1), huge)));
        var bitStop = JumpObservationSearch.search(new Request(tooBig, tooBig, new ObservationClass(1)), 3, LIMITS, () -> false);
        assertEquals("RUNTIME_BIT_LIMIT", bitStop.reason());
        assertTrue(bitStop.certificate().isEmpty());
    }

    @Test void independentVerifierWorkAndLateCancellationAreChargedToTheSearch() {
        var request = driftPair(List.of("A", "B"), 2);
        var callbacks = new AtomicInteger();
        var full = JumpObservationSearch.search(request, 10, LIMITS, () -> { callbacks.incrementAndGet(); return false; });
        long independent = JumpObservationVerifier.verify(request, full.certificate().orElseThrow(), LIMITS, () -> false).work();
        assertTrue(full.work() > independent);
        var stopped = JumpObservationSearch.search(request, 10, LIMITS.withMaximumWork(full.work() - 1), () -> false);
        assertEquals("WORK_LIMIT", stopped.reason());
        assertTrue(stopped.certificate().isEmpty());
        var late = new AtomicInteger();
        var cancelled = JumpObservationSearch.search(request, 10, LIMITS, () -> late.incrementAndGet() >= callbacks.get() - 1);
        assertEquals("CANCELLED", cancelled.reason());
        assertTrue(cancelled.work() >= full.work() - 5);
        assertTrue(cancelled.certificate().isEmpty());
    }

    @Test void malformedModelInputsAreRejected() {
        assertThrows(IllegalArgumentException.class,
            () -> new ChemicalJumpProcess(List.of("X", "X"), List.of()));
        assertThrows(IllegalArgumentException.class,
            () -> new Reaction(Monomial.of(1), Monomial.of(0), ExactRational.ONE.negate()));
        assertThrows(IllegalArgumentException.class,
            () -> new Reaction(Monomial.of(1), Monomial.of(0, 1), ExactRational.ONE));
        assertThrows(IllegalArgumentException.class, () -> new ObservationClass(-1));
        assertThrows(IllegalArgumentException.class,
            () -> JumpObservationSearch.search(driftPair(List.of("A", "B"), 2), 0, LIMITS, () -> false));
    }
}
