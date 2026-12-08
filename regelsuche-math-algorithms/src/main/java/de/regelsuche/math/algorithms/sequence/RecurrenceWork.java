package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;

/** Deterministic work counter. An arithmetic operation is charged per 64-bit limb of its largest operand. */
final class RecurrenceWork {
    private final long maximum;
    private final int bits;
    private final GeneratorBudget sharedBudget;
    private long used;

    RecurrenceWork(PolynomialRecurrences.Limits limits) {
        this(limits.maximumWork(), limits.maximumBits());
    }

    RecurrenceWork(long maximum, int maximumBits) {
        this.maximum = maximum;
        bits = maximumBits;
        sharedBudget = null;
    }

    RecurrenceWork(GeneratorBudget budget, int maximumBits) {
        maximum = Long.MAX_VALUE;
        bits = maximumBits;
        sharedBudget = budget;
    }

    long used() { return used; }

    void charge(long amount) {
        if (amount > maximum - used || Thread.currentThread().isInterrupted()) throw new LimitReached();
        if (sharedBudget != null) sharedBudget.spend(amount);
        used += amount;
    }

    BigInteger check(BigInteger value) {
        // For negative values BigInteger.bitLength omits the sign. The negative powers of two need one more bit.
        int length = value.bitLength();
        if (length > bits || (length == bits && value.signum() < 0 && value.getLowestSetBit() == bits)) {
            throw new LimitReached();
        }
        return value;
    }

    void operation(BigInteger a, BigInteger b) {
        charge(1L + (Math.max(a.bitLength(), b.bitLength()) >>> 6));
    }

    BigInteger multiply(BigInteger a, BigInteger b) {
        operation(a, b);
        if (a.signum() == 0 || b.signum() == 0) return BigInteger.ZERO;
        // At most two transient guard bits can be allocated before checking the exact signed product.
        if ((long) a.bitLength() + b.bitLength() - 1 > bits) throw new LimitReached();
        return check(a.multiply(b));
    }

    BigInteger add(BigInteger a, BigInteger b) {
        operation(a, b);
        return check(a.add(b));
    }

    BigInteger gcd(BigInteger a, BigInteger b) {
        operation(a, b);
        return check(a.gcd(b));
    }

    BigInteger divide(BigInteger a, BigInteger b) {
        operation(a, b);
        return a.divide(b);
    }

    BigInteger[] divideWithRemainder(BigInteger a, BigInteger b) {
        operation(a, b);
        return a.divideAndRemainder(b);
    }

    static final class LimitReached extends RuntimeException {
        private static final long serialVersionUID = 1L;
        LimitReached() { super(null, null, false, false); }
    }
}
