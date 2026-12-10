package de.regelsuche.math.algorithms.planning;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Bounded initialization proof for sequential uses of one private, zero-created scratch array. */
public final class ScratchReuse {
    private ScratchReuse() {}

    /** A write is definite; a read lists every possibly read cell at this point. */
    public record Access(boolean write, List<Integer> cells) {
        public Access { cells = List.copyOf(cells); }
        public static Access read(int cell) { return new Access(false, List.of(cell)); }
        public static Access write(int cell) { return new Access(true, List.of(cell)); }
    }

    /** One complete borrower; all paths must be conservatively represented by the source consumer. */
    public record Borrower(List<Access> accesses) {
        public Borrower { accesses = List.copyOf(accesses); }
    }

    /** Reset cells at every borrow entry. Initial allocation itself initializes every cell to zero. */
    public record Plan(int cells, List<Integer> resetCells) {
        public Plan { resetCells = List.copyOf(resetCells); }
    }

    /** Only the independent verifier can construct this receipt. Java ownership is a separate premise. */
    public static final class Verified {
        private final Plan plan;
        private final List<Borrower> borrowers;
        private Verified(Plan plan, List<Borrower> borrowers) { this.plan = plan; this.borrowers = borrowers; }
        public Plan plan() { return plan; }
        public List<Borrower> borrowers() { return borrowers; }
    }

    public record Result(Optional<Verified> verified, String reason, long work) {}

    /**
     * Find the cells whose original initial zero can be observed before an overwrite.
     * An untouched cell needs no reset because every preceding borrower preserves its zero.
     * Borrowers must never overlap, retain the array, or observe its reference identity.
     */
    public static Result search(int cells, List<Borrower> borrowers, IterationLimits limits,
            BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            var source = prepare(cells, borrowers, work);
            BitSet mutable = written(cells, source, work);
            var resets = new BitSet(cells);
            for (var borrower : source) {
                var initialized = new BitSet(cells);
                initialized.set(0, cells);
                initialized.andNot(mutable);
                for (var access : borrower.accesses()) {
                    for (int cell : access.cells()) {
                        work.charge(1);
                        if (access.write()) initialized.set(cell);
                        else if (!initialized.get(cell)) resets.set(cell);
                    }
                }
            }
            var selected = new ArrayList<Integer>();
            for (int cell = resets.nextSetBit(0); cell >= 0; cell = resets.nextSetBit(cell + 1)) {
                work.charge(1);
                selected.add(cell);
            }
            var plan = new Plan(cells, selected);
            var checked = verify(plan, source, work.remainingLimits(), cancellation);
            work.chargeCompleted(checked.work());
            return new Result(checked.verified(), checked.reason(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    /** Independently replay the chosen reset schedule against the complete access source. */
    public static Result verify(Plan plan, List<Borrower> borrowers, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(plan);
        var work = new CertificateWork(limits, cancellation);
        try {
            var source = prepare(plan.cells(), borrowers, work);
            BitSet mutable = written(plan.cells(), source, work);
            var reset = new BitSet(plan.cells());
            for (int cell : plan.resetCells()) {
                work.charge(1);
                if (cell < 0 || cell >= plan.cells() || reset.get(cell))
                    return new Result(Optional.empty(), "INVALID_RESET", work.used());
                reset.set(cell);
            }
            for (var borrower : source) {
                var initialized = new BitSet(plan.cells());
                initialized.set(0, plan.cells());
                initialized.andNot(mutable);
                initialized.or(reset);
                for (var access : borrower.accesses()) {
                    for (int cell : access.cells()) {
                        work.charge(1);
                        if (access.write()) initialized.set(cell);
                        else if (!initialized.get(cell))
                            return new Result(Optional.empty(), "STALE_SCRATCH_READ", work.used());
                    }
                }
            }
            return new Result(Optional.of(new Verified(plan, source)), "VERIFIED", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static List<Borrower> prepare(int cells, List<Borrower> borrowers, CertificateWork work) {
        if (cells < 1) throw new IllegalArgumentException("INVALID_SCRATCH_SIZE");
        work.cells(4L * cells + borrowers.size());
        work.charge(1);
        long retained = 4L * cells + borrowers.size();
        for (var borrower : borrowers) {
            work.charge(1);
            for (var access : borrower.accesses()) {
                work.cells(retained += 1L + access.cells().size());
                for (int cell : access.cells()) {
                    work.charge(1);
                    if (cell < 0 || cell >= cells) throw new IllegalArgumentException("SCRATCH_ACCESS_RANGE");
                }
            }
        }
        return List.copyOf(borrowers);
    }

    private static BitSet written(int cells, List<Borrower> borrowers, CertificateWork work) {
        var result = new BitSet(cells);
        for (var borrower : borrowers) for (var access : borrower.accesses()) {
            work.charge(1);
            if (access.write()) for (int cell : access.cells()) {
                work.charge(1);
                result.set(cell);
            }
        }
        return result;
    }
}
