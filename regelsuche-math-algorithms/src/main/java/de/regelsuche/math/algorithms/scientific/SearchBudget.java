package de.regelsuche.math.algorithms.scientific;

import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;

/** One allowance per invocation. A provider receives the same cooperative stop signal as the core.
 * Calling-thread time is suitable for synchronous single-threaded providers. Use PROCESS for
 * parallel providers in an isolated JVM. It charges every JVM thread, including unrelated work. */
public record SearchBudget(Optional<Duration> cpu, CpuScope scope, Optional<Duration> wall,
                           EquationCandidateWorkBudget work) {
    public enum CpuScope { CALLING_THREAD, PROCESS }

    public SearchBudget {
        cpu.ifPresent(SearchBudget::validate);
        wall.ifPresent(SearchBudget::validate);
        Objects.requireNonNull(work);
        Objects.requireNonNull(scope);
    }

    private static void validate(Duration value) {
        if (value.isNegative() || value.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalArgumentException("time budget must be between zero and one hour");
        }
    }

    private static final java.lang.management.ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    private LongSupplier cpuClock() {
        if (scope == CpuScope.PROCESS) {
            if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean bean
                    && bean.getProcessCpuTime() >= 0) return bean::getProcessCpuTime;
            throw new UnsupportedOperationException("process CPU clock unavailable");
        }
        var bean = THREADS;
        if (!bean.isCurrentThreadCpuTimeSupported() || !bean.isThreadCpuTimeEnabled() || Thread.currentThread().isVirtual()) {
            throw new UnsupportedOperationException("calling-thread CPU clock unavailable");
        }
        Thread owner = Thread.currentThread();
        return () -> {
            long value = Thread.currentThread() == owner ? bean.getCurrentThreadCpuTime() : bean.getThreadCpuTime(owner.threadId());
            if (value < 0) throw new IllegalStateException("calling-thread CPU clock stopped");
            return value;
        };
    }

    /** Start a shared cooperative deadline for a multi-stage search. */
    public EquationSearchDeadline start() {
        return start(null);
    }

    EquationSearchDeadline start(EquationSearchDeadline parent) {
        var time = wall.map(value -> new EquationSearchDeadline(value.toNanos(), System::nanoTime, parent))
                .orElseGet(() -> parent == null ? EquationSearchDeadline.unlimited() : parent);
        return cpu.map(value -> new EquationSearchDeadline(value.toNanos(), cpuClock(), time)).orElse(time);
    }
}
