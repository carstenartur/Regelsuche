package de.regelsuche.math.algorithms.combinatorics;

import java.math.BigInteger;
import java.util.Arrays;

/** Exact counts of integer partitions. */
public final class IntegerPartitions {
    private IntegerPartitions() {}

    /** Counts unordered sums of positive odd parts, including the empty partition of zero. */
    public static BigInteger countIntoOddParts(int total) {
        if (total < 0) throw new IllegalArgumentException("partition total must be nonnegative");
        var counts = new BigInteger[Math.addExact(total, 1)];
        // Using only the part 1 gives exactly one partition of every total.
        Arrays.fill(counts, BigInteger.ONE);
        for (int part = 3; part <= total; part += 2) {
            for (int sum = part; sum <= total; sum++) {
                counts[sum] = counts[sum].add(counts[sum - part]);
            }
        }
        return counts[total];
    }
}
