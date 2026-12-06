package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SparseLagRootTest {
    @Test void requiresExactlyOneSignedIntegerIncludingSingularCases() {
        assertEquals(Optional.empty(), root(1, 0, -4));
        assertEquals(Optional.empty(), root(1, 0, 2));
        assertEquals(Optional.empty(), root(1, 0, -2));
        assertEquals(Optional.empty(), root(0, 0, 0));
        assertEquals(Optional.empty(), root(0, 0, 4));
        assertEquals(Optional.empty(), root(0, 2, 3));
        assertEquals(Optional.of(BigInteger.valueOf(-2)), root(1, 4, 4));
        assertEquals(Optional.of(BigInteger.valueOf(2)), root(2, -5, 2));
        assertEquals(Optional.of(BigInteger.valueOf(-3)), root(0, 2, 6));
    }

    private static Optional<BigInteger> root(long a, long b, long c) {
        return SparseLagRecurrences.uniqueRoot(BigInteger.valueOf(a), BigInteger.valueOf(b), BigInteger.valueOf(c),
                new GeneratorBudget(SequenceGenerators.Limits.standard()));
    }
}
