package de.regelsuche.math.algorithms.combinatorics;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IntegerPartitionsTest {
    @Test void countsTheEmptyPartitionAndRetainsCountsBeyondLongRange() {
        assertEquals(BigInteger.ONE, IntegerPartitions.countIntoOddParts(0));
        assertEquals(new BigInteger("8635565795744155161506"), IntegerPartitions.countIntoOddParts(1000));
        assertThrows(IllegalArgumentException.class, () -> IntegerPartitions.countIntoOddParts(-1));
    }
}
