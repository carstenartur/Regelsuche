package de.regelsuche.sdk.discovery;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;
import static java.math.BigInteger.valueOf;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Limits;
import de.regelsuche.math.algorithms.sequence.RationalRecurrences;
import de.regelsuche.math.algorithms.sequence.RationalRecurrences.Sample;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RationalRecurrenceDiscoveryTest {
    private static final Limits LAGUERRE_LIMITS = new Limits(2, 2, 1, 100_000_000L, 32_768);
    private static final Limits CONSTANT = new Limits(1, 0, 0, 100_000L, 256);

    @Test
    void infersTheUnscaledLaguerreRecurrenceFromExactFractionsAndPredictsFreshParameters() {
        var samples = List.of(-3, -1, 0, 2, 4).stream()
                .map(x -> new Sample(valueOf(x), 0, prefix(x, 12))).toList();
        var result = RegelsucheDiscovery.discoverRationalPolynomialRecurrence(samples, LAGUERRE_LIMITS);
        var model = result.model().orElseThrow();
        assertEquals(2, model.order());
        assertEquals(1, model.indexDegree());
        assertEquals(1, model.parameterDegree());
        // Ascending lag, then n and x monomials within each lag: (n+1), (x-2n-3), (n+2).
        assertEquals(List.of(ONE, ZERO, ONE, ZERO, valueOf(-3), ONE, valueOf(-2), ZERO,
                valueOf(2), ZERO, ONE, ZERO), model.coefficients());
        int known = 0;
        for (var sample : samples) {
            known += verifyRollout(model, sample.parameter().intValueExact(), sample.terms());
        }
        int transfer = 0;
        for (int x : List.of(-4, 1, 3)) transfer += verifyRollout(model, x, prefix(x, 2));
        assertEquals(55, known);
        assertEquals(63, transfer);
        System.out.printf("Rational Laguerre work=%d index=%d/55 newParameters=%d/63%n", result.work(), known, transfer);
    }

    @Test
    void rejectsAnAlteredReservedTermAndEnforcesOneWorkBudgetIncludingFractionClearing() {
        var halving = new Sample(ZERO, 7, List.of(fraction(2, 3), fraction(1, 3), fraction(1, 6), fraction(1, 12)));
        var result = RegelsucheDiscovery.discoverRationalPolynomialRecurrence(List.of(halving), CONSTANT);
        assertEquals(PolynomialRecurrences.Status.FOUND, result.status());
        var exactBudget = new Limits(1, 0, 0, result.work(), 256);
        assertEquals(PolynomialRecurrences.Status.FOUND,
                RegelsucheDiscovery.discoverRationalPolynomialRecurrence(List.of(halving), exactBudget).status());
        var shortBudget = new Limits(1, 0, 0, result.work() - 1, 256);
        assertEquals(PolynomialRecurrences.Status.LIMIT_REACHED,
                RegelsucheDiscovery.discoverRationalPolynomialRecurrence(List.of(halving), shortBudget).status());
        var corrupted = new Sample(ZERO, 7, List.of(fraction(2, 3), fraction(1, 3), fraction(1, 6), fraction(1, 13)));
        assertEquals(PolynomialRecurrences.Status.NO_MATCH,
                RegelsucheDiscovery.discoverRationalPolynomialRecurrence(List.of(corrupted), CONSTANT).status());
    }

    @Test
    void detectsOversizedIndividualTermsWindowDenominatorsAndRationalResultDenominators() {
        var small = new Limits(1, 0, 0, 100_000L, 6);
        for (var prefix : List.of(List.of(fraction(65, 1)), List.of(fraction(1, 65)),
                List.of(fraction(1, 17), fraction(1, 19), fraction(1, 23)))) {
            assertEquals(PolynomialRecurrences.Status.LIMIT_REACHED, RegelsucheDiscovery
                    .discoverRationalPolynomialRecurrence(List.of(new Sample(ZERO, 0, prefix)), small).status());
        }
        var integers = new PolynomialRecurrences.Sample(ZERO, 0, List.of(valueOf(8), valueOf(4), valueOf(2), ONE));
        var model = RegelsucheDiscovery.discoverPolynomialRecurrence(List.of(integers), small).model().orElseThrow();
        assertEquals(RationalRecurrences.PredictionStatus.LIMIT_REACHED,
                model.predictRational(0, ZERO, List.of(fraction(1, 61))).status());
        assertEquals(fraction(-1, 61), model.predictRational(0, ZERO, List.of(fraction(-2, 61))).value().orElseThrow());
        assertEquals(ExactRational.ZERO, model.predictRational(0, ZERO, List.of(ExactRational.ZERO)).value().orElseThrow());
        assertEquals(PolynomialRecurrences.PredictionStatus.NON_INTEGRAL, model.predict(0, ZERO, List.of(ONE)).status());
    }

    @Test
    void largeSeriesDenominatorDoesNotPenalizeSmallLocalWindows() {
        var reciprocals = IntStream.rangeClosed(2, 64).mapToObj(n -> fraction(1, n)).toList();
        var wholeSeriesDenominator = ONE;
        for (var term : reciprocals) {
            var d = term.denominator();
            wholeSeriesDenominator = wholeSeriesDenominator.divide(wholeSeriesDenominator.gcd(d)).multiply(d);
        }
        assertTrue(wholeSeriesDenominator.bitLength() > 52);
        var model = RegelsucheDiscovery.discoverRationalPolynomialRecurrence(List.of(new Sample(ZERO, 2, reciprocals)),
                new Limits(1, 1, 0, 1_000_000L, 52)).model().orElseThrow();
        assertEquals(fraction(1, 65), model.predictRational(64, ZERO, List.of(fraction(1, 64))).value().orElseThrow());
    }

    @Test
    void permitsNegativeIndicesAndReportsSingularLagCoefficientsAndInvalidWindows() {
        var series = IntStream.rangeClosed(-16, -4).mapToObj(n -> fraction(n - 3, 7)).toList();
        var model = RegelsucheDiscovery.discoverRationalPolynomialRecurrence(List.of(new Sample(ZERO, -16, series)),
                new Limits(1, 1, 0, 1_000_000L, 1024)).model().orElseThrow();
        assertEquals(fraction(3, 4), model.predictRational(5, ZERO, List.of(fraction(1, 2))).value().orElseThrow());
        assertEquals(RationalRecurrences.PredictionStatus.SINGULAR,
                model.predictRational(3, ZERO, List.of(ExactRational.ZERO)).status());
        assertThrows(IllegalArgumentException.class, () -> model.predictRational(0, ZERO, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> model.predictRational(Integer.MAX_VALUE, ZERO, List.of(ExactRational.ONE)));
    }

    private static int verifyRollout(PolynomialRecurrences.Model model, int x, List<ExactRational> initial) {
        var values = new ArrayList<>(initial);
        while (values.size() <= 22) {
            int next = values.size();
            int from = next - model.order();
            var forecast = model.predictRational(from, valueOf(x), values.subList(from, next)).value().orElseThrow();
            assertEquals(laguerre(next, x), forecast);
            values.add(forecast);
        }
        return values.size() - initial.size();
    }

    private static ExactRational fraction(long top, long bottom) {
        return new ExactRational(valueOf(top), valueOf(bottom));
    }

    private static List<ExactRational> prefix(int x, int count) {
        return IntStream.range(0, count).mapToObj(n -> laguerre(n, x)).toList();
    }

    /** Independent finite sum for L_n(x), DLMF 18.5.12 at alpha=0. */
    private static ExactRational laguerre(int n, int x) {
        var sum = ExactRational.ZERO;
        var binomial = ONE;
        var factorial = ONE;
        for (int j = 0; j <= n; j++) {
            sum = sum.add(new ExactRational(binomial.multiply(valueOf(-x).pow(j)), factorial));
            binomial = binomial.multiply(valueOf(n - j)).divide(valueOf(j + 1L));
            factorial = factorial.multiply(valueOf(j + 1L));
        }
        return sum;
    }
}
