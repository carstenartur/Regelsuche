package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SequencePortfolioTest {
    private static final PolynomialRecurrences.Limits REC = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
    private static final SequenceGenerators.Limits GEN = new SequenceGenerators.Limits(2_000_000, 4096, 4);

    @Test
    void learnsDigitRuleAndKeepsAllAlternativeReports() {
        var terms = IntStream.range(0, 20).mapToObj(n -> BigInteger.valueOf(Integer.bitCount(n) % 2)).toList();
        var fit = RegelsucheDiscovery.discoverSequenceLaws(0, terms.subList(0, 14), REC, GEN);
        var result = fit.forecast(6);
        assertEquals(SequenceDiscovery.Decision.GENERATOR_AGREEMENT, result.decision());
        assertEquals(terms.subList(14, 20), result.values());
        var reportedFamilies = result.alternatives().stream()
                .map(SequenceDiscovery.Alternative::family)
                .collect(Collectors.toSet());
        assertEquals(Set.of("POLYNOMIAL", "DIGIT_AUTOMATON", "EULER_PRODUCT", "DIVISOR_FILTER", "INTERLEAVED", "DELAYED_LINEAR"),
                reportedFamilies);
        assertEquals(result, fit.forecast(6));
    }

    @Test
    void respectsOriginalRecurrenceAndShowsGeneratorLimits() {
        var terms = IntStream.rangeClosed(1, 14).mapToObj(BigInteger::valueOf).toList();
        var fit = RegelsucheDiscovery.discoverSequenceLaws(1, terms, REC, new SequenceGenerators.Limits(1, 128, 4)
                .withStepDifferenceProducts().withSparseImplicitRecurrences().withRadixValues().withPolynomialRelations());
        var result = fit.forecast(6);
        assertEquals(SequenceDiscovery.Decision.RECURRENCE, result.decision());
        assertEquals(IntStream.rangeClosed(15, 20).mapToObj(BigInteger::valueOf).toList(), result.values());
        var limitedFamilies = result.alternatives().stream()
                .filter(a -> SequenceGenerators.Status.LIMIT_REACHED.name().equals(a.status()))
                .map(a -> SequenceGenerators.Family.valueOf(a.family()))
                .collect(Collectors.toSet());
        assertEquals(EnumSet.allOf(SequenceGenerators.Family.class), limitedFamilies);
        assertThrows(IllegalArgumentException.class, () -> fit.forecast(0));
    }

    @Test
    void emptyInputHasNoForecast() {
        var result = RegelsucheDiscovery.discoverSequenceLaws(0, List.of(), REC, GEN).forecast(1);
        assertEquals(SequenceDiscovery.Decision.NO_FORECAST, result.decision());
        assertTrue(result.values().isEmpty());
    }
}
