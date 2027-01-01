package de.regelsuche.math.algorithms.scientific;

import java.lang.management.ManagementFactory;
import java.util.function.Supplier;

/**
 * Cooperative allocation allowance for synchronous search. Counts bytes allocated by this thread
 * including reclaimed objects. Heap occupancy is JVM-wide. A process heap cap remains the hard limit.
 */
public final class SearchResources {
    public record Usage(long cpuNanos, long allocatedBytes, long heapBytes, long byteLimit) {}
    private static final ScopedValue<SearchResources> ACTIVE = ScopedValue.newInstance();
    private static final com.sun.management.ThreadMXBean THREAD =
            ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean bean ? bean : null;
    private static final com.sun.management.OperatingSystemMXBean OS =
            ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean bean ? bean : null;
    static {
        EquationSearchDeadline.registerAllocationProbe(SearchResources::exhausted);
    }

    private final long limit;
    private final long start = allocated();
    private final long cpu = cpuTime();

    private SearchResources(long bytes) {
        if (bytes < 0) throw new IllegalArgumentException("Negative allocation allowance");
        if (bytes != Long.MAX_VALUE && start < 0) throw new IllegalStateException("Thread allocation meter unavailable");
        limit = bytes;
    }

    private static long allocated() {
        return THREAD != null && THREAD.isThreadAllocatedMemoryEnabled() ? THREAD.getCurrentThreadAllocatedBytes() : -1;
    }

    private static long cpuTime() { return OS == null ? -1 : OS.getProcessCpuTime(); }

    public static <T> T within(long bytes, Supplier<T> action) {
        var meter = new SearchResources(Math.min(bytes,remaining()));
        return ScopedValue.where(ACTIVE,meter).call(action::get);
    }

    static long remaining() {
        if (!ACTIVE.isBound() || ACTIVE.get().limit == Long.MAX_VALUE) return Long.MAX_VALUE;
        var meter = ACTIVE.get();
        return Math.max(0,meter.limit - (allocated()-meter.start));
    }

    static boolean exhausted() { return remaining() == 0; }

    static boolean fits(long bytes) {
        var vm = Runtime.getRuntime();
        return bytes >= 0 && bytes <= remaining() && bytes <= vm.maxMemory() - (vm.totalMemory()-vm.freeMemory());
    }

    static Usage usage() {
        var vm = Runtime.getRuntime();
        var meter = ACTIVE.isBound() ? ACTIVE.get() : null;
        long bytes = allocated(), nanos = cpuTime();
        return new Usage(nanos < 0 || meter == null ? -1 : nanos-meter.cpu,
                bytes < 0 || meter == null ? -1 : bytes-meter.start,vm.totalMemory()-vm.freeMemory(),
                meter == null ? Long.MAX_VALUE : meter.limit);
    }
}
