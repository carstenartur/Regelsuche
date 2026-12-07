package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.discovery.domain.LinearRecurrenceSequenceDomain;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import de.regelsuche.math.algorithms.sequence.SequenceMeasurementPlanner;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class SequenceMeasurementWorkflowTest {
    private static final PolynomialRecurrences.Limits REC = new PolynomialRecurrences.Limits(2, 2, 0, 100000000, 4096);
    private static final SequenceGenerators.Limits GEN = SequenceGenerators.Limits.standard().withRadixValues();

    @Test void domainPlansFromObservationsAndLeavesFrozenHoldoutOutOfForecast() {
        var state = new LinearRecurrenceSequenceDomain.SequenceState(LongStream.rangeClosed(1, 14).boxed().toList(),
                List.of(999L), 2, 1, Optional.empty());
        var result = new LinearRecurrenceSequenceDomain().planMeasurement(state, 1, REC, GEN,
                List.of(new SequenceMeasurementPlanner.Query(0, 14, 1)), new SequenceMeasurementPlanner.Limits(1, 64, 1, 100));
        assertEquals(SequenceDiscovery.Decision.RECURRENCE, result.forecast().decision());
        assertEquals(List.of(BigInteger.valueOf(15)), result.forecast().values());
        assertEquals(result.portfolio().lodaProgram(), result.portfolio().lodaProgramForForecast(1));
        assertTrue(result.portfolio().lodaProgramForForecast(1).isPresent());
        assertEquals(SequenceMeasurementPlanner.Status.LIMIT_REACHED, result.measurement().status());
    }

    @Test void radixForecastBindsItsExporterWhileAnUnaffordableRolloutStaysMissing() {
        var prefix = LongStream.rangeClosed(1, 25).mapToObj(n -> BigInteger.valueOf(
                7 - 3L * Long.toString(n).chars().map(c -> (c - '0') * (c - '0')).sum())).toList();
        var result = SequenceMeasurementWorkflow.plan(1, prefix, 1, REC, GEN,
                List.of(new SequenceMeasurementPlanner.Query(0, 26, 1)), new SequenceMeasurementPlanner.Limits(1, 1, 10, 4096));
        assertEquals(SequenceDiscovery.Decision.RADIX_VALUE, result.forecast().decision());
        assertEquals(List.of(BigInteger.valueOf(-113)), result.forecast().values());
        assertTrue(result.portfolio().lodaProgramForForecast(1).isPresent());
        assertEquals(SequenceMeasurementPlanner.QueryStatus.MISSING_PREDICTION,
                result.measurement().evaluated().getFirst().status());
        assertTrue(result.measurement().selected().isEmpty());
    }

    @Test void directForecastOperationsRejectInvalidLengthsAndUnrepresentableIndices() {
        var prefix = java.util.Collections.nCopies(14, BigInteger.ONE);
        var fit = SequenceDiscovery.discover(0, prefix, REC, GEN);
        assertTrue(fit.recurrence().model().isPresent());
        var failed = new SequenceDiscovery.Alternative("INTERLEAVED", "", "LIMIT_REACHED", List.of());
        for (int count : List.of(0, 4097, Integer.MAX_VALUE)) {
            assertThrows(IllegalArgumentException.class, () -> fit.forecast(count));
            assertThrows(IllegalArgumentException.class, () -> SequenceDiscovery.recurrenceForecast(
                    0, prefix, fit.recurrence(), count));
            assertThrows(IllegalArgumentException.class, () -> SequenceDiscovery.Result.chooseGenerators(List.of(failed), count));
        }
        int lastStart = Integer.MAX_VALUE - prefix.size();
        assertEquals(List.of(BigInteger.ONE), SequenceDiscovery.recurrenceForecast(
                lastStart, prefix, fit.recurrence(), 1).values());
        assertThrows(IllegalArgumentException.class, () -> SequenceDiscovery.recurrenceForecast(
                lastStart, prefix, fit.recurrence(), 2));
    }

    @Test void incompletePredictionsAbstainAndConflictPrecedesRadixFallback() {
        var a = new SequenceDiscovery.Alternative("INTERLEAVED", "", "VALUE", List.of(BigInteger.ONE));
        var b = new SequenceDiscovery.Alternative("DIGIT_AUTOMATON", "", "VALUE", List.of(BigInteger.TWO));
        var radix = new SequenceDiscovery.Alternative("RADIX_VALUE", "", "VALUE", List.of(BigInteger.TEN));
        assertEquals(SequenceDiscovery.Decision.AMBIGUOUS,
                SequenceDiscovery.Result.chooseGenerators(List.of(a, b, radix), 1).decision());
        assertEquals(SequenceDiscovery.Decision.NO_FORECAST,
                SequenceDiscovery.Result.chooseGenerators(List.of(a, radix), 2).decision());
        assertEquals(SequenceDiscovery.Decision.RADIX_VALUE,
                SequenceDiscovery.Result.chooseGenerators(List.of(radix), 1).decision());
    }
}
