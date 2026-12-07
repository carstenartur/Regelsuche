package de.regelsuche.math.algorithms.sequence;

import static java.math.BigInteger.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrenceReference.*;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PolynomialRecurrenceReferenceTest {
    @Test void replaysFromItsInitialConditionsAndBoundsWorkAcrossIndependentSamples() {
        var fib = new PolynomialRecurrenceReference(ZERO, ONE, List.of(
                new Term(0, 0, 0, -1), new Term(1, 0, 0, -1), new Term(2, 0, 0, 1)));
        var sample = new PolynomialRecurrences.Sample(ONE, 2, List.of(ONE, TWO));
        var rational = new RationalRecurrences.Sample(ONE, 2, List.of(ExactRational.ONE, ExactRational.integer(2)));
        assertEquals(Optional.of(valueOf(3)), fib.valueAt(4, rational, 5, 2));
        assertEquals(Optional.empty(), fib.valueAt(4, rational, 4, 2));
        assertEquals(Optional.empty(), fib.valueAt(4, rational, 5, 1));
        var checked = fib.check(List.of(sample), new PolynomialRecurrences.Limits(2, 0, 0, 5, 2));
        assertEquals(List.of(new Forecast(0, 4, valueOf(3))), checked.forecasts());
        var limited = fib.check(List.of(sample, sample), new PolynomialRecurrences.Limits(2, 0, 0, 9, 2));
        assertEquals(Status.LIMIT_REACHED, limited.status());
        assertEquals(2, limited.compared());
        assertTrue(limited.forecasts().isEmpty());
    }

    @Test void discardsEarlierForecastsAndCountsTheContradictingObservation() {
        var reference = new PolynomialRecurrenceReference(ONE, ONE, List.of());
        var empty = new PolynomialRecurrences.Sample(ONE, -1, List.of());
        var first = new PolynomialRecurrences.Sample(ONE, 0, List.of(ONE));
        var wrong = new PolynomialRecurrences.Sample(TWO, 0, List.of(ONE, ZERO));
        var limits = new PolynomialRecurrences.Limits(2, 0, 0, 5, 2);
        assertEquals(new Check(Status.CONSISTENT, 1, List.of(new Forecast(1, 1, ONE))),
                reference.check(List.of(empty, first), limits));
        assertEquals(new Check(Status.CONTRADICTED, 3, List.of()),
                reference.check(List.of(empty, first, wrong), limits));
    }

    @Test void countsAllObservationsBeforeAnUndefinedOrOversizedForecast() {
        var sample = new PolynomialRecurrences.Sample(ONE, 0, List.of(ONE, ONE));
        var limits = new PolynomialRecurrences.Limits(2, 0, 0, 3, 1);
        var nonintegral = new PolynomialRecurrenceReference(ONE, ONE, List.of(
                new Term(0, 0, 0, -1), new Term(2, 0, 0, 2)));
        var doubling = new PolynomialRecurrenceReference(ONE, ONE, List.of(
                new Term(1, 0, 0, -2), new Term(2, 0, 0, 1)));
        assertEquals(new Check(Status.OUTSIDE_DOMAIN, 2, List.of()), nonintegral.check(List.of(sample), limits));
        assertEquals(new Check(Status.LIMIT_REACHED, 2, List.of()), doubling.check(List.of(sample), limits));
    }
}
