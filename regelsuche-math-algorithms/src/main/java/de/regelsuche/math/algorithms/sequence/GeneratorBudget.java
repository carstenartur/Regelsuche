package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;

/** Bounds counted arithmetic, state table entries and the length of individual allocated buffers. */
final class GeneratorBudget {
    static final int MAX_BUFFER = 65_536;
    private final SequenceGenerators.Limits limits;
    private long used;

    GeneratorBudget(SequenceGenerators.Limits limits) { this.limits = limits; }
    long used() { return used; }
    int maximumBits() { return limits.maximumBits(); }

    void spend(long count) {
        if (count < 0 || count > limits.maximumWork() - used) throw new LimitReached();
        used += count;
    }

    void buffer(long entries) {
        if (entries < 0 || entries > MAX_BUFFER) throw new LimitReached();
        spend(entries);
    }

    BigInteger check(BigInteger value) {
        spend(1);
        if (value.abs().bitLength() > limits.maximumBits()) throw new LimitReached();
        return value;
    }

    static final class LimitReached extends RuntimeException {
        private static final long serialVersionUID = 1;
        LimitReached() { super(null, null, false, false); }
    }
}
