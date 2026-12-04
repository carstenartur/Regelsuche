package de.regelsuche.math.algorithms.approximation;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import org.junit.jupiter.api.Test;

class PolynomialApproximationSearchTest {
    private static final IterationLimits LIMITS = new IterationLimits(30_000_000, 200_000, 30_000);

    @Test void findsCheaperExactPlanForUnknownNonnormalMatrix() {
        var matrix = List.of(List.of(q(2), q(7)), List.of(q(0), q(2)));
        var source = new PolynomialApproximationSearch.Problem(
            PolynomialApproximationSearch.MatrixBox.fixed(matrix), polynomial(4, -4, 1), q(0));
        var grammar = new PolynomialApproximationSearch.SearchSpace(1, List.of(q(0), q(1), q(2)), true, true, 4);
        var result = PolynomialApproximationSearch.search(source, grammar, 100, LIMITS, () -> false);
        assertTrue(result.improved(), result.reason());
        assertEquals(0, result.certificate().orElseThrow().candidate().degree());
        var plan = PolynomialApproximationVerifier.prepare(source, result.certificate().orElseThrow(), LIMITS, () -> false)
            .plan().orElseThrow();
        assertEquals(List.of(q(0), q(0)), plan.apply(matrix, List.of(q(3), q(-2)), LIMITS, () -> false).value().orElseThrow());
    }

    @Test void wholeEntryBoxHasVerifiedErrorAndDirectPlanControl() {
        var box = new PolynomialApproximationSearch.MatrixBox(List.of(
            List.of(range(-1, 1, 10), range(1, 2, 10)),
            List.of(range(0, 0, 1), range(-1, 1, 10))));
        var source = new PolynomialApproximationSearch.Problem(box, polynomial(1, 1, 1), q(1));
        var grammar = new PolynomialApproximationSearch.SearchSpace(1, List.of(q(0), q(1)), true, true, 5);
        var result = PolynomialApproximationSearch.search(source, grammar, 100, LIMITS, () -> false);
        assertTrue(result.improved(), result.reason());
        assertTrue(PolynomialApproximationVerifier.verify(source, result.certificate().orElseThrow(), LIMITS, () -> false).valid());
        var exact = new PolynomialApproximationSearch.Problem(box, polynomial(1, 1, 1), q(0));
        assertFalse(PolynomialApproximationSearch.search(exact, grammar, 100, LIMITS, () -> false).improved());
    }

    private static ExactRational q(long value) { return ExactRational.integer(value); }
    private static PolynomialApproximationSearch.Polynomial polynomial(long... values) {
        return new PolynomialApproximationSearch.Polynomial(java.util.Arrays.stream(values).mapToObj(ExactRational::integer).toList());
    }
    private static PolynomialApproximationSearch.Interval range(long lower, long upper, long denominator) {
        return new PolynomialApproximationSearch.Interval(q(lower).divide(q(denominator)), q(upper).divide(q(denominator)));
    }
}
