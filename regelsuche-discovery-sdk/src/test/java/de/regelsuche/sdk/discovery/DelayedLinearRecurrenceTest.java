package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DelayedLinearRecurrenceTest {
    private static final SequenceGenerators.Limits LIMITS = new SequenceGenerators.Limits(1_000_000, 4096, 5);
    private static final PolynomialRecurrences.Limits REC = new PolynomialRecurrences.Limits(2, 2, 0, 100_000, 4096);

    @Test
    void findsSignedLawsWithDifferentTransientsAndReportsAbsoluteOnset() {
        for (var coefficients : List.of(List.of(-2, 3, 1), List.of(0, -2, 4), List.of(2, 0, -3, 1))) {
            var terms = extend(List.of(21, -3, 5, 11, 7, 13), coefficients, 48);
            var result = RegelsucheDiscovery.discoverSequenceLaws(-19, terms.subList(0, 25), REC, LIMITS);
            var relation = result.delayedLinearRecurrence().orElseThrow();
            assertEquals(-13L, relation.firstPredictedIndex());
            assertEquals(coefficients.stream().map(BigInteger::valueOf).toList(), relation.coefficients());
            assertThrows(UnsupportedOperationException.class, () -> relation.coefficients().clear());
            assertEquals(SequenceDiscovery.Decision.DELAYED_LINEAR_RECURRENCE, result.forecast(23).decision());
            assertEquals(terms.subList(25, 48), result.forecast(23).values());
        }
    }

    @Test
    void zeroTailHasNoCoefficientsAndStartsAfterLastTransient() {
        var terms = extend(List.of(9, -4, 16), List.of(), 30);
        var result = RegelsucheDiscovery.discoverSequenceLaws(10, terms, REC, LIMITS);
        var relation = result.delayedLinearRecurrence().orElseThrow();
        assertEquals(13, relation.firstPredictedIndex());
        assertTrue(relation.coefficients().isEmpty());
        assertEquals(List.of(BigInteger.ZERO, BigInteger.ZERO), result.forecast(2).values());
    }

    @Test
    void protectsHeldOutTermsAndChecksIntegerValuesAgainstModularAliases() {
        var terms = extend(List.of(21, -3, 5, 11, 7, 13), List.of(-2, 3, 1), 25);
        for (int index : List.of(12, 20, 24)) {
            var changed = new ArrayList<>(terms);
            changed.set(index, changed.get(index).add(BigInteger.valueOf(1_000_000_007L)));
            assertTrue(RegelsucheDiscovery.discoverSequenceLaws(0, changed, REC, LIMITS)
                    .delayedLinearRecurrence().isEmpty());
        }
    }

    @Test
    void rejectsExcessiveCoefficientsComplexityAndForecastMagnitude() {
        var terms = extend(List.of(21, -3, 5, 11, 7, 13), List.of(-2, 3, 1), 25);
        for (var limits : List.of(new SequenceGenerators.Limits(100_000, 4096, 5, 5, 256),
                                  new SequenceGenerators.Limits(100_000, 4096, 5, 8, 2))) {
            assertTrue(RegelsucheDiscovery.discoverSequenceLaws(0, terms, REC, limits)
                    .delayedLinearRecurrence().isEmpty());
        }
        var attempt = SequenceGenerators.discover(0, terms, new SequenceGenerators.Limits(100_000, 64, 5))
                .attempts().stream().filter(a -> a.family() == SequenceGenerators.Family.DELAYED_LINEAR)
                .findFirst().orElseThrow();
        var forecast = attempt.models().getFirst().forecast(150);
        assertEquals(SequenceGenerators.Status.LIMIT_REACHED, forecast.status());
        assertTrue(forecast.values().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new SequenceGenerators.Limits(100, 32, 5, 257, 1));
    }

    @Test
    void coefficientEnvelopeCanBeRaisedWithoutChangingExistingPredictorPriority() {
        var terms = extend(List.of(-3, 8, 2), List.of(300), 27);
        var observed = terms.subList(0, 25);
        assertTrue(RegelsucheDiscovery.discoverSequenceLaws(0, observed, REC, LIMITS)
                .delayedLinearRecurrence().isEmpty());
        var fitted = RegelsucheDiscovery.discoverSequenceLaws(0, observed, REC,
                new SequenceGenerators.Limits(1_000_000, 4096, 5, 8, 300));
        assertEquals(List.of(BigInteger.valueOf(300)), fitted.delayedLinearRecurrence().orElseThrow().coefficients());
        assertEquals(terms.subList(25, 27), fitted.forecast(2).values());

        var progression = IntStream.range(0, 25).mapToObj(BigInteger::valueOf).toList();
        var preserved = RegelsucheDiscovery.discoverSequenceLaws(0, progression, REC, LIMITS);
        assertTrue(preserved.delayedLinearRecurrence().isPresent());
        assertEquals(SequenceDiscovery.Decision.RECURRENCE, preserved.forecast(5).decision());
    }

    @Test
    void transfersToGeneratedIntegerLawsAndRejectsLateCorruption() {
        var random = new Random(21090731);
        for (int i = 0; i < 96; i++) {
            int order = 1 + random.nextInt(4);
            int delay = random.nextInt(4);
            var weights = new ArrayList<Integer>();
            for (int lag = 0; lag < order - 1; lag++) weights.add(random.nextInt(7) - 3);
            weights.add((1 + random.nextInt(3)) * (random.nextBoolean() ? 1 : -1));
            var seeds = random.ints(order + delay, -13, 14).boxed().toList();
            var series = extend(seeds, weights, 60);
            int origin = random.nextInt(2001) - 1000;
            var fitted = SequenceGenerators.discover(origin, series.subList(0, 40), LIMITS);
            var attempt = fitted.attempts().stream().filter(a -> a.family() == SequenceGenerators.Family.DELAYED_LINEAR)
                    .findFirst().orElseThrow();
            assertEquals(series.subList(40, 60), attempt.models().getFirst().forecast(20).values(), "case " + i);
            var corrupted = new ArrayList<>(series.subList(0, 40));
            corrupted.set(38, corrupted.get(38).add(BigInteger.ONE));
            assertTrue(RegelsucheDiscovery.discoverSequenceLaws(origin, corrupted, REC, LIMITS)
                    .delayedLinearRecurrence().isEmpty(), "corruption in case " + i);
        }
    }

    @Test
    void shortTrainingRequiresExplicitSelectionAndStillReservesFiveValues() {
        var terms = extend(List.of(9, 3, 1), List.of(2, 1), 20);
        var partial = terms.subList(0, 15);
        assertTrue(RegelsucheDiscovery.discoverSequenceLaws(0, partial, REC, LIMITS)
                .delayedLinearRecurrence().isEmpty());
        var shortFit = RegelsucheDiscovery.discoverSequenceLaws(0, partial, REC, LIMITS.withMinimumLinearTrainingTerms(10));
        assertTrue(shortFit.delayedLinearRecurrence().isPresent());
        assertEquals(terms.subList(15, 20), shortFit.forecast(5).values());
        assertTrue(RegelsucheDiscovery.discoverSequenceLaws(0, terms.subList(0, 14), REC,
                LIMITS.withMinimumLinearTrainingTerms(10)).delayedLinearRecurrence().isEmpty());
    }

    @Test
    void indistinguishablePrefixesCannotRevealAFutureChangeOfLaw() {
        var terms = extend(List.of(21, -3, 5, 11, 7, 13), List.of(-2, 3, 1), 30);
        var result = RegelsucheDiscovery.discoverSequenceLaws(0, terms.subList(0, 25), REC, LIMITS);
        var divergent = new ArrayList<>(terms.subList(25, 30));
        divergent.set(0, divergent.getFirst().add(BigInteger.ONE));
        assertEquals(terms.subList(25, 30), result.forecast(5).values());
        assertNotEquals(divergent, result.forecast(5).values());
    }

    private static List<BigInteger> extend(List<Integer> initial, List<Integer> weights, int length) {
        var values = new ArrayList<>(initial.stream().map(BigInteger::valueOf).toList());
        while (values.size() < length) {
            BigInteger next = BigInteger.ZERO;
            for (int j = 0; j < weights.size(); j++) {
                next = next.add(values.get(values.size() - j - 1).multiply(BigInteger.valueOf(weights.get(j))));
            }
            values.add(next);
        }
        return values;
    }
}
