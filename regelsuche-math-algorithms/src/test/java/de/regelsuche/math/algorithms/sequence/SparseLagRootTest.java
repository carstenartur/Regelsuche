package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.Random;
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

    @Test void residuesMatchExactReductionAcrossSignedLongAndMagnitudeBoundaries() {
        var prime = BigInteger.valueOf(65_521);
        var boundary = BigInteger.ONE.shiftLeft(63);
        var random = new Random(41027);
        for (var center : List.of(BigInteger.ZERO, prime, prime.shiftLeft(45), boundary, boundary.shiftLeft(1))) {
            for (int delta = -2; delta <= 2; delta++) {
                var value = center.add(BigInteger.valueOf(delta));
                assertEquals(value.mod(prime).intValueExact(), SparseLagRecurrences.residue(value));
                assertEquals(value.negate().mod(prime).intValueExact(), SparseLagRecurrences.residue(value.negate()));
            }
        }
        for (int bits : new int[]{1, 31, 32, 62, 63, 64, 65, 256, 4096}) {
            for (int i = 0; i < 64; i++) {
                var value = new BigInteger(bits, random);
                if ((i & 1) == 0) value = value.negate();
                assertEquals(value.mod(prime).intValueExact(), SparseLagRecurrences.residue(value));
            }
        }
    }

    private static Optional<BigInteger> root(long a, long b, long c) {
        return SparseLagRecurrences.uniqueRoot(BigInteger.valueOf(a), BigInteger.valueOf(b), BigInteger.valueOf(c),
                new GeneratorBudget(SequenceGenerators.Limits.standard()));
    }
}
