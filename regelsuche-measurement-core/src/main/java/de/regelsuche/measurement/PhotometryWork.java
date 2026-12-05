package de.regelsuche.measurement;

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Per-call arithmetic and memory budget shared by the design and its exact inverse checks. */
final class PhotometryWork {
    private final CalibratedLightPlans.Limits limits;
    private final BooleanSupplier cancelled;
    private final long start = System.nanoTime();
    private final long timeout;
    private long used;

    PhotometryWork(CalibratedLightPlans.Limits limits, BooleanSupplier cancelled) {
        this.limits = Objects.requireNonNull(limits);
        this.cancelled = Objects.requireNonNull(cancelled);
        timeout = TimeUnit.MILLISECONDS.toNanos(limits.timeoutMillis());
    }
    void charge(long count) {
        if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) throw new Stop("CANCELLED");
        if (System.nanoTime() - start >= timeout) throw new Stop("TIME_LIMIT");
        if (count > limits.maximumWork() - used) throw new Stop("WORK_LIMIT");
        used += count;
    }
    void cells(long count) {
        charge(0);
        if (count > Math.min(1_000_000, limits.maximumTerms())) throw new Stop("TERM_LIMIT");
    }
    Fraction check(Fraction value) {
        int bits = Math.max(value.numerator().abs().bitLength(), value.denominator().bitLength());
        if (bits > 65_536) throw new Stop("RUNTIME_BIT_LIMIT");
        charge(1L + bits / Long.SIZE);
        return value;
    }
    Fraction add(Fraction a, Fraction b) { charge(1); check(a); check(b); return check(a.add(b)); }
    Fraction sub(Fraction a, Fraction b) { charge(1); check(a); check(b); return check(a.subtract(b)); }
    Fraction mul(Fraction a, Fraction b) { charge(1); check(a); check(b); return check(a.multiply(b)); }
    Fraction div(Fraction a, Fraction b) { charge(1); check(a); check(b); return check(a.divide(b)); }
    long used() { return used; }

    static final class Stop extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Stop(String reason) { super(reason, null, false, false); }
    }
}
