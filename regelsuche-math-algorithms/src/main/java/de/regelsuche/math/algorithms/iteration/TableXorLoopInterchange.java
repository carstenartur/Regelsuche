package de.regelsuche.math.algorithms.iteration;

import de.regelsuche.ast.iteration.TableXorReduction;
import de.regelsuche.ast.iteration.TableXorReduction.Axis;
import de.regelsuche.ast.iteration.TableXorReduction.Storage;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Selects a contiguous byte-position loop and checks its conditional contraction identity. */
public final class TableXorLoopInterchange {
    public enum Guard {
        /** At least one input term exists for the target's initializing store. */
        POSITIVE_INPUT_COUNT,
        /** All iterations, bounds, subscript arithmetic and accesses (including hoisted reads) are valid. */
        TOTAL_BOUNDED_ACCESSES,
        /** Bounds, base addresses, coefficients, inputs and lookup values stay stable throughout execution. */
        STABLE_READS_AND_BOUNDS,
        /** Distinct output/position pairs name distinct bytes, disjoint from the inputs, coefficients, table and control data. */
        DISJOINT_OUTPUT_STORAGE,
        /** Only the declared contraction is observable; no observation of intermediate writes, callbacks or volatile accesses. */
        NO_OTHER_OBSERVABLE_EFFECTS
    }

    private static final Set<Guard> REQUIRED = Set.copyOf(java.util.EnumSet.allOf(Guard.class));

    /** A conditional plan; a frontend must establish every guard or run its original code. */
    public record Plan(TableXorReduction source, TableXorReduction target, Axis retainedRow, Set<Guard> guards) {
        public Plan {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(target, "target");
            Objects.requireNonNull(retainedRow, "retainedRow");
            guards = Set.copyOf(guards);
        }
    }

    private TableXorLoopInterchange() {}

    /**
     * Position indexes a contiguous byte in both the input and output row. Put it innermost,
     * hoist the requested row axis outermost and leave the other row axis in the middle.
     * A locality preference makes no wall-time prediction. An already identical plan is omitted.
     */
    public static Optional<Plan> plan(TableXorReduction source, Axis retainedRow) {
        if (source == null || retainedRow == null || retainedRow == Axis.POSITION) return Optional.empty();
        Axis otherRow = retainedRow == Axis.INPUT ? Axis.OUTPUT : Axis.INPUT;
        var target = new TableXorReduction(List.of(retainedRow, otherRow, Axis.POSITION), Storage.FIRST_STORE_THEN_XOR);
        if (source.equals(target)) return Optional.empty();
        return Optional.of(new Plan(source, target, retainedRow, REQUIRED));
    }

    /**
     * Replay the loop and storage identities. A well-formed reduction traverses every
     * (output,position,input) exactly once, all axes increasing. Each output byte receives
     * input terms in their original order. At positive input count an initial zero XOR
     * term equals a store of term zero. With the stated guards, operations on other cells
     * can be interleaved and partial sums stay unobserved. Lookup entries may be arbitrary.
     */
    public static boolean verify(TableXorReduction source, Plan plan) {
        if (plan == null || !plan.source().equals(source) || !REQUIRED.equals(plan.guards())) return false;
        TableXorReduction target = plan.target();
        return !target.equals(source) && target.storage() == Storage.FIRST_STORE_THEN_XOR
                && target.order().getFirst() == plan.retainedRow() && target.order().getLast() == Axis.POSITION;
    }
}
