package de.regelsuche.math.algorithms.sequence;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.*;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PolynomialRecurrencesTest {
    private static final Limits LINEAR = new Limits(1, 1, 0, 1_000_000L, 1024);

    @Test
    void identifiesAnIndexLawWithNegativeStartingIndexAndKeepsSingularForecastsDistinct() {
        var terms = new ArrayList<BigInteger>();
        for (int n = -16; n <= -4; n++) terms.add(BigInteger.valueOf(n - 3L));
        Model model = discover(List.of(new Sample(ZERO, -16, terms)), LINEAR);
        // Normalized: (2-n) a_n + (n-3) a_(n+1) = 0.
        assertEquals(List.of(BigInteger.TWO, ONE.negate(), BigInteger.valueOf(-3), ONE), model.coefficients());
        assertEquals(BigInteger.valueOf(9), model.next(11, ZERO, List.of(BigInteger.valueOf(8))).orElseThrow());
        assertEquals(PredictionStatus.SINGULAR, model.predict(3, ZERO, List.of(ZERO)).status());
        assertEquals(PredictionStatus.NON_INTEGRAL, model.predict(5, ZERO, List.of(ONE)).status());
        assertThrows(IllegalArgumentException.class, () -> model.next(1, ZERO, List.of()));
        assertThrows(IllegalArgumentException.class, () -> model.next(Integer.MAX_VALUE, ZERO, List.of(ONE)));
        assertThrows(UnsupportedOperationException.class, () -> model.coefficients().set(0, ZERO));
    }

    @Test
    void separatesPerSeriesInitialConditionsAndGeneralizesToANewSignedParameter() {
        var samples = new ArrayList<Sample>();
        for (int x : new int[]{-3, -1, 2, 4}) {
            var terms = new ArrayList<>(List.of(BigInteger.valueOf(9L + x), BigInteger.valueOf(2L - x)));
            for (int n = 0; n < 16; n++) {
                terms.add(terms.get(n + 1).multiply(BigInteger.valueOf(x)).subtract(terms.get(n)));
            }
            samples.add(new Sample(BigInteger.valueOf(x), 7, terms));
        }
        var model = discover(samples, new Limits(2, 1, 1, 10_000_000L, 2048));
        assertEquals(0, model.indexDegree());
        assertEquals(1, model.parameterDegree());
        assertEquals(ONE, model.coefficient(0, 0, 0));
        assertEquals(ONE.negate(), model.coefficient(1, 0, 1));
        assertEquals(ONE, model.coefficient(2, 0, 0));
        assertEquals(ZERO, model.coefficient(10, 10, 10));
        assertEquals(BigInteger.valueOf(19), model.next(25, BigInteger.valueOf(5), List.of(ONE, BigInteger.valueOf(4))).orElseThrow());
    }

    @Test
    void requiresAnIdentifyingNullspaceAndChecksTheReservedEndOfEachSeries() {
        var options = new Limits(1, 0, 0, 500_000L, 256);
        assertEquals(Status.NO_MATCH, PolynomialRecurrences.discover(List.of(new Sample(ZERO, 0, List.of(ONE, BigInteger.TWO))), options).status());
        assertEquals(Status.NO_MATCH, PolynomialRecurrences.discover(List.of(new Sample(ZERO, 0,
                List.of(ONE, BigInteger.TWO, BigInteger.valueOf(4), BigInteger.valueOf(9)))), options).status());
        assertEquals(Status.NO_MATCH, PolynomialRecurrences.discover(List.of(new Sample(ZERO, 0,
                List.of(ZERO, ZERO, ZERO, ZERO))), options).status());
    }

    @Test
    void respectsArithmeticBitAndWorkBudgetsIncludingTheValidation() {
        var samples = List.of(new Sample(ZERO, 0, List.of(ONE, BigInteger.TWO, BigInteger.valueOf(4), BigInteger.valueOf(8))));
        var fit = PolynomialRecurrences.discover(samples, new Limits(1, 0, 0, 10000, 256));
        assertEquals(Status.FOUND, fit.status());
        assertEquals(Status.FOUND, PolynomialRecurrences.discover(samples, new Limits(1, 0, 0, fit.work(), 256)).status());
        assertEquals(Status.LIMIT_REACHED, PolynomialRecurrences.discover(samples, new Limits(1, 0, 0, fit.work() - 1, 256)).status());
        assertEquals(Status.LIMIT_REACHED, PolynomialRecurrences.discover(samples, new Limits(1, 0, 0, 0, 256)).status());
        assertEquals(Status.LIMIT_REACHED, PolynomialRecurrences.discover(samples, new Limits(1, 0, 0, 10000, 3)).status());
        assertEquals(PredictionStatus.LIMIT_REACHED, fit.model().orElseThrow().predict(0, ZERO, List.of(ONE.shiftLeft(257))).status());
        assertThrows(IllegalArgumentException.class, () -> new Limits(512, 10, 10, Long.MAX_VALUE, 256));
        assertThrows(IllegalArgumentException.class, () -> new Sample(ZERO, Integer.MAX_VALUE, List.of(ONE, ONE)));
    }

    private static Model discover(List<Sample> samples, Limits limits) {
        var result = PolynomialRecurrences.discover(samples, limits);
        assertEquals(Status.FOUND, result.status());
        return result.model().orElseThrow();
    }
}
