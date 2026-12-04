package de.regelsuche.math.algorithms.approximation;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class PolynomialApproximationBudgetTest {
    private static final int SIZE = 256;
    private static final IterationLimits GENEROUS = new IterationLimits(1_000_000, 20_000, 30_000);

    @Test void equalPolynomialReplayReservesTheUntrimmedDifferenceBeforeAllocation() {
        var source = source();
        var certificate = new PolynomialApproximationSearch.Certificate(source(), coefficients(),
            new PolynomialApproximationSearch.EqualPolynomial(),
            new PolynomialApproximationSearch.Cost(SIZE - 1, 2L * SIZE - 1, SIZE - 1));
        assertTrue(PolynomialApproximationVerifier.verify(source, certificate, GENEROUS, () -> false).valid());
        // All three retained input lists fit; the temporary difference and snapshots do not.
        var bounded = new IterationLimits(1_000_000, 3 * SIZE + 88, 30_000);
        var replay = PolynomialApproximationVerifier.verify(source, certificate, bounded, () -> false);
        assertFalse(replay.valid());
        assertEquals("TERM_LIMIT", replay.reason());
        assertTrue(PolynomialApproximationVerifier.prepare(source, certificate, bounded, () -> false).plan().isEmpty());
    }

    @Test void fixedMatrixReplayIncludesTheLiveResidualCoefficients() {
        var source = source();
        var one = List.of(List.of(ExactRational.ONE));
        var certificate = new PolynomialApproximationSearch.Certificate(source(),
            new PolynomialApproximationSearch.Polynomial(List.of(ExactRational.ZERO)),
            new PolynomialApproximationSearch.FixedMatrix(one, one, List.of(ExactRational.ZERO)),
            new PolynomialApproximationSearch.Cost(0, 1, 0));
        assertTrue(PolynomialApproximationVerifier.verify(source, certificate, GENEROUS, () -> false).valid());
        // At A=0 the residual value is one, while its coefficient list still has SIZE entries.
        var replay = PolynomialApproximationVerifier.verify(source, certificate,
            new IterationLimits(1_000_000, 2 * SIZE + 118, 30_000), () -> false);
        assertFalse(replay.valid());
        assertEquals("TERM_LIMIT", replay.reason());
    }

    @Test void searchStopsBeforeConstructingAnUnbudgetedDifference() {
        var space = new PolynomialApproximationSearch.SearchSpace(0, List.of(), false, false, 0);
        var source = source();
        var accepted = PolynomialApproximationSearch.search(source, space, 1, GENEROUS, () -> false);
        assertEquals(PolynomialApproximationSearch.Status.SEARCH_COMPLETE, accepted.status());
        var stopped = PolynomialApproximationSearch.search(source, space, 1,
            new IterationLimits(1_000_000, 2 * SIZE + 128, 30_000), () -> false);
        assertEquals(PolynomialApproximationSearch.Status.UNAVAILABLE, stopped.status());
        assertEquals("TERM_LIMIT", stopped.reason());
        assertTrue(stopped.certificate().isEmpty());
        assertTrue(stopped.work() <= 2L * SIZE + 8, "The SIZE subtractions must not run before reserving their storage");
    }

    private static PolynomialApproximationSearch.Problem source() {
        return new PolynomialApproximationSearch.Problem(
            PolynomialApproximationSearch.MatrixBox.fixed(List.of(List.of(ExactRational.ZERO))),
            coefficients(), ExactRational.ONE);
    }

    private static PolynomialApproximationSearch.Polynomial coefficients() {
        return new PolynomialApproximationSearch.Polynomial(new ArrayList<>(Collections.nCopies(SIZE, ExactRational.ONE)));
    }
}
