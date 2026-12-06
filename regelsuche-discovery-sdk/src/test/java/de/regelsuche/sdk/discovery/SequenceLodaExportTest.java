package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SequenceLodaExportTest {
    @Test void excludesRelationsSingularInsideTheObservedPrefix() {
        var terms = IntStream.range(0, 25).mapToObj(i -> i < 11 ? BigInteger.ONE
                : i < 19 ? BigInteger.ZERO : BigInteger.ONE.negate()).toList();
        var result = SequenceDiscovery.discover(0, terms, new PolynomialRecurrences.Limits(2, 2, 0, 100000000, 4096),
                SequenceGenerators.Limits.standard());
        assertTrue(result.recurrence().model().isPresent());
        assertTrue(result.lodaProgram().isEmpty());
    }
}
