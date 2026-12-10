package de.regelsuche.sdk.optimization;

/** Shared deterministic checker accounting and cooperative interruption. */
final class VerificationWork {
    static final class Stopped extends RuntimeException {
        final boolean cancelled;
        Stopped(boolean cancelled) { super(cancelled ? "CANCELLED" : "OPTIMIZATION_BUDGET_EXCEEDED"); this.cancelled = cancelled; }
    }
    private final CancellationToken token;
    private final long maximum;
    private final long started = System.nanoTime();
    private final long timeoutNanos;
    private long work;
    VerificationWork(OptimizationRequest request, CancellationToken token) {
        this(request, token, request.budget().maximumWork());
    }
    VerificationWork(OptimizationRequest request, CancellationToken token, long remainingWork) {
        this.token = java.util.Objects.requireNonNull(token);
        if (remainingWork < 0) throw new IllegalArgumentException("NEGATIVE_REMAINING_WORK");
        maximum = Math.min(request.budget().maximumWork(), remainingWork);
        timeoutNanos = request.budget().timeoutMillis() > Long.MAX_VALUE / 1_000_000 ? Long.MAX_VALUE : request.budget().timeoutMillis() * 1_000_000;
    }
    void charge(long amount) {
        if (token.isCancelled() || Thread.currentThread().isInterrupted()) throw new Stopped(true);
        if (amount < 0 || amount > maximum - work || System.nanoTime() - started >= timeoutNanos) throw new Stopped(false);
        work += amount;
    }
    long used() { return work; }
    boolean cancelled() { return token.isCancelled() || Thread.currentThread().isInterrupted(); }
    boolean stopped() { return cancelled() || System.nanoTime() - started >= timeoutNanos; }
    /** A nested core operation borrows this ledger's remaining work and original deadline. */
    de.regelsuche.math.algorithms.iteration.IterationLimits remaining(int maximumTerms) {
        charge(0);
        if (work == maximum) throw new Stopped(false);
        long nanos = timeoutNanos - (System.nanoTime() - started);
        if (nanos <= 0) throw new Stopped(false);
        return new de.regelsuche.math.algorithms.iteration.IterationLimits(maximum - work, maximumTerms,
            Math.max(1, nanos / 1_000_000));
    }
    /** A completed external computation must remain debited even on exhaustion or cancellation. */
    void chargeCompleted(long amount) {
        if (amount < 0) throw new IllegalArgumentException("NEGATIVE_COMPLETED_WORK");
        work = amount > Long.MAX_VALUE - work ? Long.MAX_VALUE : work + amount;
        if (token.isCancelled() || Thread.currentThread().isInterrupted()) throw new Stopped(true);
        if (work > maximum || System.nanoTime() - started >= timeoutNanos) throw new Stopped(false);
    }
}
