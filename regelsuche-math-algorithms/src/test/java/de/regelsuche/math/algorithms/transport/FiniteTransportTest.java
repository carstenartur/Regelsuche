package de.regelsuche.math.algorithms.transport;

import static de.regelsuche.math.algorithms.transport.FiniteTransport.Status.INVALID;
import static de.regelsuche.math.algorithms.transport.FiniteTransport.Status.UNAVAILABLE;
import static de.regelsuche.math.algorithms.transport.FiniteTransport.Status.VERIFIED;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Certificate;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Problem;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Tuple;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class FiniteTransportTest {
    private static final IterationLimits LIMIT = new IterationLimits(4_000_000, 32_000, 10_000);
    private static final ExactRational HALF = ExactRational.parse("1/2");
    private static final ExactRational QUARTER = ExactRational.parse("1/4");
    private static final List<ExactRational> UNIFORM = List.of(HALF, HALF);

    private static Tuple tuple(long cost, Integer... atoms) {
        return new Tuple(List.of(atoms), ExactRational.integer(cost));
    }

    private static Problem parity() {
        var tuples = new ArrayList<Tuple>();
        for (int i = 0; i < 8; i++) {
            tuples.add(tuple(Integer.bitCount(i) % 2, i / 4, i / 2 % 2, i % 2));
        }
        return new Problem(List.of(UNIFORM, UNIFORM, UNIFORM), tuples);
    }

    private static Certificate solve(Problem p) {
        var result = FiniteTransport.search(p, LIMIT, () -> false);
        assertEquals(VERIFIED, result.status(), result.reason());
        return result.certificate().orElseThrow();
    }

    private static FiniteTransportVerifier.Verification check(Problem p, Certificate c) {
        return FiniteTransportVerifier.verify(p, c, LIMIT, () -> false);
    }

    @Test void verifiesUniqueStochasticEvenParityOptimumAndBestFiniteMaps() {
        var p = parity();
        var c = solve(p);
        // Solving the six uniform-marginal equations on the four even tuples gives 1/4 each.
        assertEquals(List.of(QUARTER, ZERO, ZERO, QUARTER, ZERO, QUARTER, QUARTER, ZERO), c.plan());
        assertEquals(ZERO, c.cost());
        assertTrue(check(p, c).valid());
        // Deterministic images of the two source atoms must be complementary in both outputs.
        var maps = FiniteTransportVerifier.compareDeterministic(p, c, LIMIT, () -> false);
        assertEquals(VERIFIED, maps.status());
        assertEquals(HALF, maps.minimumCost().orElseThrow());
        assertEquals(16, maps.assignmentsChecked());
    }

    @Test void splittingAnOptimalPlanDoesNotExcludeATiedOptimalMap() {
        var p = new Problem(List.of(UNIFORM, UNIFORM), List.of(tuple(0,0,0),tuple(0,0,1),tuple(0,1,0),tuple(0,1,1)));
        var z = List.of(ZERO, ZERO);
        var c = new Certificate(p, List.of(QUARTER,QUARTER,QUARTER,QUARTER), List.of(z,z), ZERO);
        assertTrue(check(p,c).valid());
        var maps = FiniteTransportVerifier.compareDeterministic(p,c,4,LIMIT,() -> false);
        assertEquals(ZERO, maps.minimumCost().orElseThrow());
        assertEquals(4, maps.assignmentsChecked());
        var incomplete = FiniteTransportVerifier.compareDeterministic(p,c,3,LIMIT,() -> false);
        assertEquals(UNAVAILABLE, incomplete.status());
        assertEquals("CANDIDATE_LIMIT", incomplete.reason());
        assertTrue(incomplete.minimumCost().isEmpty());
    }

    @Test void solvesSparseFourMarginalProblemWithAsymmetricAlphabetSizes() {
        var row = List.of(QUARTER, HALF, QUARTER);
        var p = new Problem(List.of(row, UNIFORM, List.of(ONE), List.of(HALF,QUARTER,QUARTER)),
            List.of(tuple(4,2,1,0,1),tuple(0,1,0,0,0),tuple(-3,0,1,0,2)));
        var c = solve(p);
        assertEquals(List.of(QUARTER,HALF,QUARTER), c.plan());
        assertEquals(QUARTER, c.cost());
        assertEquals(QUARTER, FiniteTransportVerifier.compareDeterministic(p,c,LIMIT,() -> false).minimumCost().orElseThrow());
    }

    @Test void comparesTwoByTwoOptimaWithIndependentEndpointOracle() {
        var masses = List.of(List.of(HALF, HALF), List.of(QUARTER, ONE.subtract(QUARTER)));
        for (int a = -2; a <= 2; a++) {
            for (int b = -2; b <= 2; b++) {
                var p = new Problem(masses, List.of(tuple(a,0,0), tuple(1,0,1), tuple(-1,1,0), tuple(b,1,1)));
                // For x00 = t in [0,1/4], the remaining cells are 1/2-t, 1/4-t, 1/4+t.
                var left = QUARTER.multiply(ExactRational.integer(b + 1));
                var right = QUARTER.multiply(ExactRational.integer(a + 1 + 2 * b));
                assertEquals(left.compareTo(right) < 0 ? left : right, solve(p).cost());
            }
        }
    }

    @Test void checksZeroMassForbiddenTuplesAndSignedCosts() {
        var p = new Problem(List.of(List.of(ZERO, ONE), List.of(ONE)),
            List.of(tuple(-3,1,0)));
        var c = solve(p);
        assertEquals(List.of(ONE), c.plan());
        assertEquals(ExactRational.integer(-3), c.cost());
        assertEquals(c.cost(), FiniteTransportVerifier.compareDeterministic(p, c, LIMIT, () -> false)
            .minimumCost().orElseThrow());
        var split = new Problem(List.of(List.of(ONE), UNIFORM), List.of(tuple(0,0,0), tuple(0,0,1)));
        var maps = FiniteTransportVerifier.compareDeterministic(split, solve(split), LIMIT, () -> false);
        assertTrue(maps.valid());
        assertTrue(maps.minimumCost().isEmpty());
        var impossible = new Problem(List.of(UNIFORM, UNIFORM), List.of(tuple(5,0,0)));
        assertTrue(FiniteTransport.search(impossible, LIMIT, () -> false).certificate().isEmpty());
        assertTrue(FiniteTransport.search(new Problem(List.of(UNIFORM), List.of()), LIMIT, () -> false)
            .certificate().isEmpty());
    }

    @Test void rejectsSourceChangeWrongPlanWrongPotentialsAndFalseObjective() {
        var p = new Problem(List.of(UNIFORM, UNIFORM), List.of(tuple(0,0,0), tuple(0,1,1), tuple(2,0,1)));
        var c = solve(p);
        assertTrue(check(new Problem(p.marginals(), p.tuples()), c).valid());
        var changed = new Problem(p.marginals(), List.of(tuple(0,0,0), tuple(0,1,1), tuple(3,0,1)));
        assertEquals(INVALID, check(changed, c).status());
        var differentTuple = new Problem(p.marginals(), List.of(tuple(0,0,0), tuple(0,1,1), tuple(2,1,0)));
        assertEquals(INVALID, check(differentTuple, c).status());
        assertEquals(INVALID, check(p, null).status());
        var removed = new Problem(p.marginals(), p.tuples().subList(0,2));
        assertEquals(INVALID, check(removed, c).status());
        var wrongMarginal = new Problem(List.of(List.of(ONE,ZERO), UNIFORM), p.tuples());
        assertEquals(INVALID, check(wrongMarginal, c).status());
        assertEquals(INVALID, check(p, new Certificate(p,List.of(ONE,ZERO,ZERO),c.potentials(),ZERO)).status());
        assertEquals(INVALID, check(p, new Certificate(p,List.of(ONE),c.potentials(),ZERO)).status());
        assertEquals(INVALID, check(p, new Certificate(p,c.plan(),List.of(List.of(ONE)),ZERO)).status());
        assertEquals(INVALID, check(p, new Certificate(p,c.plan(),c.potentials(),ONE)).status());
        // Tight on both used tuples, matching objective; violated only on the unused allowed tuple.
        var phi = List.of(List.of(ExactRational.integer(3),ZERO),List.of(ExactRational.integer(-3),ZERO));
        assertEquals(INVALID, check(p, new Certificate(p,c.plan(),phi,ZERO)).status());
        var negative = new Certificate(p,List.of(ONE,ONE,ExactRational.NEGATIVE_ONE),c.potentials(),ZERO);
        assertEquals(INVALID, check(p, negative).status());
        assertEquals(INVALID, FiniteTransportVerifier.compareDeterministic(p, negative, LIMIT, () -> false).status());
    }

    @Test void rejectsMalformedGeometryAndNonProbabilityMasses() {
        assertThrows(IllegalArgumentException.class, () -> new Problem(List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Problem(List.of(List.of()), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Problem(List.of(UNIFORM), List.of(tuple(0,0,1))));
        assertThrows(IllegalArgumentException.class, () -> new Problem(List.of(UNIFORM), List.of(tuple(0,2))));
        assertThrows(IllegalArgumentException.class, () -> new Problem(List.of(UNIFORM), List.of(tuple(0,-1))));
        assertThrows(IllegalArgumentException.class, () -> new Problem(List.of(UNIFORM), List.of(tuple(0,1),tuple(1,1))));
        for (var mass : List.of(List.of(HALF), List.of(ExactRational.NEGATIVE_ONE, ExactRational.integer(2)))) {
            var p = new Problem(List.of(mass), List.of(tuple(0,0)));
            assertEquals(INVALID, FiniteTransport.search(p, LIMIT, () -> false).status());
            assertEquals(INVALID, check(p, new Certificate(p, List.of(ONE), List.of(mass), ZERO)).status());
        }
    }

    @Test void snapshotsNestedSourcesAndEvidence() {
        var mass = new ArrayList<>(UNIFORM);
        var index = new ArrayList<>(List.of(1));
        var tuple = new Tuple(index, ZERO);
        var rows = new ArrayList<List<ExactRational>>(List.of(mass));
        var support = new ArrayList<>(List.of(tuple));
        var p = new Problem(rows, support);
        var c = new Certificate(p, mass, rows, ZERO);
        index.set(0,0);
        support.clear();
        mass.clear();
        rows.clear();
        assertEquals(List.of(UNIFORM), p.marginals());
        assertEquals(List.of(1), p.tuples().getFirst().atoms());
        assertEquals(List.of(UNIFORM), c.potentials());
        assertEquals(UNIFORM, c.plan());
    }

    @Test void interruptedAdvanceReportsEveryFullyCheckedAssignment() {
        var source = new Problem(List.of(List.of(ONE)), List.of(tuple(0,0)));
        var c = new Certificate(source, List.of(ONE), List.of(List.of(ZERO)), ZERO);
        var complete = FiniteTransportVerifier.compareDeterministic(source, c, LIMIT, () -> false);
        assertEquals(1, complete.assignmentsChecked());
        var cutoff = FiniteTransportVerifier.compareDeterministic(source, c,
            LIMIT.withMaximumWork(complete.work() - 1), () -> false);
        assertEquals("WORK_LIMIT", cutoff.reason());
        assertEquals(1, cutoff.assignmentsChecked());
        assertTrue(cutoff.minimumCost().isEmpty());
    }

    @Test void propagatesResourceLimitsAcrossReductionSolverVerificationAndEnumeration() {
        var p = parity();
        var c = solve(p);
        var solved = FiniteTransport.search(p, LIMIT, () -> false);
        var stopped = FiniteTransport.search(p, LIMIT.withMaximumWork(solved.work() - 1), () -> false);
        assertEquals(UNAVAILABLE, stopped.status());
        assertEquals("WORK_LIMIT", stopped.reason());
        assertTrue(stopped.certificate().isEmpty());
        var maps = FiniteTransportVerifier.compareDeterministic(p, c, LIMIT, () -> false);
        var partial = FiniteTransportVerifier.compareDeterministic(p, c, LIMIT.withMaximumWork(maps.work()-1), () -> false);
        assertEquals(UNAVAILABLE, partial.status());
        assertTrue(partial.minimumCost().isEmpty());
        assertEquals("TERM_LIMIT", FiniteTransport.search(p, new IterationLimits(4_000_000,128,1000), () -> false).reason());
        // The 404-cell LP fits alone, but needs another 57 cells for the retained transport source.
        assertEquals("TERM_LIMIT", FiniteTransport.search(p, new IterationLimits(4_000_000,440,1000), () -> false).reason());
        assertEquals(VERIFIED, FiniteTransport.search(p, new IterationLimits(4_000_000,500,5000), () -> false).status());
        var polls = new AtomicInteger();
        assertEquals("CANCELLED", FiniteTransport.search(p, LIMIT, () -> polls.incrementAndGet() > 200).reason());
        assertEquals("CANCELLED", FiniteTransportVerifier.verify(p, c, LIMIT, () -> true).reason());
        var huge = ExactRational.integer(BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS));
        var bad = new Problem(List.of(List.of(ONE)), List.of(new Tuple(List.of(0), huge)));
        assertEquals("RUNTIME_BIT_LIMIT", FiniteTransport.search(bad, LIMIT, () -> false).reason());
    }
}
