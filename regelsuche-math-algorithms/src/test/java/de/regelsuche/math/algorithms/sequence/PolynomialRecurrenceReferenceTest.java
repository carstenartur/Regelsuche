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
}
