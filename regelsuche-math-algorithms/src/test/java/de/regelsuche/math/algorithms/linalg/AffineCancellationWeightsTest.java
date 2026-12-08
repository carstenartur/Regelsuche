package de.regelsuche.math.algorithms.linalg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.equivalence.Monomial;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AffineCancellationWeightsTest {
    private static final Polynomial X = Polynomial.variable("x");
    private static final Polynomial Y = Polynomial.variable("y");

    @Test
    void recoversPrimitiveWeightsWithExactFractionsAndIgnoresTheConstantCoordinate() {
        var first = X.multiply(Rational.of(2)).add(Polynomial.constant(Rational.of(7)));
        var second = Y.multiply(Rational.of(3));
        var third = X.add(Y).multiply(Rational.of(-1).divide(Rational.of(2)));
        assertEquals(List.of(3, 2, 12), AffineCancellationWeights.find(List.of(first, second, third)).orElseThrow());
        assertEquals(List.of(12, 3, 2), AffineCancellationWeights.find(List.of(third, first, second)).orElseThrow());
    }

    @Test
    void requiresOnePositiveDirectionUsingEveryColumn() {
        for (var forms : List.of(List.of(X, Y), List.of(X, X), List.of(X, X.multiply(Rational.NEGATIVE_ONE), Y),
                List.of(X, X.multiply(Rational.NEGATIVE_ONE), X), List.of(Polynomial.zero(), Polynomial.zero()))) {
            assertTrue(AffineCancellationWeights.find(forms).isEmpty());
        }
    }

    @Test
    void boundsBothTheInputAndThePrimitiveWeights() {
        assertTrue(AffineCancellationWeights.find(List.of(X, X.pow(2))).isEmpty());
        var largeMonomial = new Monomial(Map.of("a", Integer.MAX_VALUE, "b", 1));
        var nonlinear = X.add(Polynomial.term(largeMonomial, Rational.ONE));
        assertTrue(AffineCancellationWeights.find(List.of(nonlinear, X.multiply(Rational.NEGATIVE_ONE))).isEmpty());
        assertTrue(AffineCancellationWeights.find(Collections.nCopies(9, X)).isEmpty());
        assertTrue(AffineCancellationWeights.find(List.of(X, X.multiply(Rational.of(-1_000_000)))).isEmpty());
        var boundary = X.multiply(Rational.of(-999_999));
        assertEquals(List.of(999_999, 1), AffineCancellationWeights.find(List.of(X, boundary)).orElseThrow());
        var high = X.multiply(Rational.of(1009));
        var other = Y.multiply(Rational.of(1013));
        var last = X.add(Y).multiply(Rational.NEGATIVE_ONE);
        // All input coefficients are small; the last weight in the primitive ray is 1009 * 1013.
        assertTrue(AffineCancellationWeights.find(List.of(high, other, last)).isEmpty());
    }
}
