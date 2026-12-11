package de.regelsuche.math.algorithms.scientific;

/** Deterministic reservations for provider-owned work, separate from common AST evaluations. */
final class ModulationWork {
    enum Stop { COMPLETED, DISABLED, ROW_LIMIT, INVALID_GRAPH, WORK_LIMIT, CANCELLED }
    private final long limit;
    private long used;
    int systems;
    int refinements;
    int iterations;
    int windows;
    int proposalsRejected;
    private Stop stop = Stop.COMPLETED;

    ModulationWork(long limit) { this.limit = limit; }
    long used() { return used; }
    Stop stop() { return stop; }

    void reserve(long units) {
        if (Thread.currentThread().isInterrupted()) halt(Stop.CANCELLED);
        if (units < 0 || units > limit - used) halt(Stop.WORK_LIMIT);
        used += units;
    }

    void system(int rows, int columns) {
        reserve(rows * (8L * columns * columns + 8L * columns + 8));
        systems++;
    }

    void halt(Stop reason) { stop = reason; throw new Stopped(); }

    static final class Stopped extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private Stopped() { super(null, null, false, false); }
    }
}
