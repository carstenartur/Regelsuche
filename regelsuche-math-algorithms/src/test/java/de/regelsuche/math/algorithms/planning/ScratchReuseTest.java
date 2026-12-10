package de.regelsuche.math.algorithms.planning;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScratchReuseTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000, 10_000, 10_000);

    @Test void agreesWithIndependentRepeatedExecutionForEverySmallTraceAndResetSet() {
        for (int encoded = 0; encoded < 4096; encoded++) {
            int value = encoded;
            var accesses = new ArrayList<ScratchReuse.Access>();
            for (int i = 0; i < 6; i++, value >>>= 2)
                accesses.add(new ScratchReuse.Access((value & 2) != 0, List.of(value & 1)));
            var borrower = new ScratchReuse.Borrower(accesses);
            for (int mask = 0; mask < 4; mask++) {
                var reset = new ArrayList<Integer>();
                for (int i = 0; i < 2; i++) if ((mask & (1 << i)) != 0) reset.add(i);
                var plan = new ScratchReuse.Plan(2, reset);
                int[] reused = new int[2];
                var first = execute(borrower, reused);
                reset.forEach(i -> reused[i] = 0);
                boolean same = first.equals(execute(borrower, reused));
                assertEquals(same, ScratchReuse.verify(plan, List.of(borrower), LIMITS, () -> false).verified().isPresent());
            }
        }
    }

    @Test void preservesUntouchedZeroAndRejectsCrossBorrowerStaleValues() {
        var first = new ScratchReuse.Borrower(List.of(ScratchReuse.Access.read(0), ScratchReuse.Access.write(1)));
        var second = new ScratchReuse.Borrower(List.of(ScratchReuse.Access.read(1)));
        var source = List.of(first, second);
        var found = ScratchReuse.search(2, source, LIMITS, () -> false).verified().orElseThrow();
        assertEquals(List.of(1), found.plan().resetCells());
        assertEquals("STALE_SCRATCH_READ", ScratchReuse.verify(new ScratchReuse.Plan(2, List.of()), source,
            LIMITS, () -> false).reason());
        assertEquals("INVALID_RESET", ScratchReuse.verify(new ScratchReuse.Plan(2, List.of(1, 1)), source,
            LIMITS, () -> false).reason());
    }

    @Test void hqcShapedTableHasNoResetAndAnOmittedWriteFails() {
        var trace = new ArrayList<ScratchReuse.Access>();
        trace.add(ScratchReuse.Access.write(1));
        for (int i = 2; i < 16; i += 2) {
            trace.add(ScratchReuse.Access.read(i >>> 1));
            trace.add(ScratchReuse.Access.write(i));
            trace.add(ScratchReuse.Access.read(i));
            trace.add(ScratchReuse.Access.write(i + 1));
        }
        for (int i = 0; i < 16; i++) trace.add(ScratchReuse.Access.read(i));
        var original = List.of(new ScratchReuse.Borrower(trace));
        assertEquals(List.of(), ScratchReuse.search(16, original, LIMITS, () -> false)
            .verified().orElseThrow().plan().resetCells());
        trace.remove(0);
        var changed = new ArrayList<>(trace);
        changed.add(ScratchReuse.Access.write(1));
        assertEquals("STALE_SCRATCH_READ", ScratchReuse.verify(new ScratchReuse.Plan(16, List.of()),
            List.of(new ScratchReuse.Borrower(changed)), LIMITS, () -> false).reason());
    }

    @Test void boundsWorkCellsCancellationAndInterruptWithoutProof() {
        var trace = List.of(new ScratchReuse.Borrower(List.of(ScratchReuse.Access.read(0))));
        assertEquals("WORK_LIMIT", ScratchReuse.search(1, trace, new IterationLimits(1, 20, 10_000), () -> false).reason());
        assertEquals("TERM_LIMIT", ScratchReuse.search(16, trace, new IterationLimits(100, 4, 10_000), () -> false).reason());
        assertEquals("CANCELLED", ScratchReuse.search(1, trace, LIMITS, () -> true).reason());
        Thread.currentThread().interrupt();
        try {
            assertEquals("CANCELLED", ScratchReuse.search(1, trace, LIMITS, () -> false).reason());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
        assertThrows(IllegalArgumentException.class, () -> ScratchReuse.search(1,
            List.of(new ScratchReuse.Borrower(List.of(ScratchReuse.Access.read(1)))), LIMITS, () -> false));
    }

    private static List<Integer> execute(ScratchReuse.Borrower borrower, int[] array) {
        var observed = new ArrayList<Integer>();
        for (var access : borrower.accesses()) for (int cell : access.cells()) {
            if (access.write()) array[cell] = 1;
            else observed.add(array[cell]);
        }
        return observed;
    }
}
