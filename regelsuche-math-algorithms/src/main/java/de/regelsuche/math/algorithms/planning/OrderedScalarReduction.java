package de.regelsuche.math.algorithms.planning;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Conditional elimination of a private zero-initialized array of ordered integer accumulators. */
public final class OrderedScalarReduction {
    public enum Scalar { INT32, INT64 }
    public enum Axis { TERM, BLOCK }
    public enum Storage { PRIVATE_ARRAY, BLOCK_LOCALS }
    public enum Guard {
        /** Every bound, index, input read and finalizer is total on the chosen fast path. */
        TOTAL_BOUNDED_ACCESSES,
        /** Input values, row references and bounds stay unchanged throughout this invocation. */
        STABLE_INPUTS_AND_BOUNDS,
        /** Output cells are disjoint from all inputs and exclusively accessed by this invocation. */
        EXCLUSIVE_DISJOINT_OUTPUT,
        /** No callback, volatile access, visible intermediate state or private-array identity escapes. */
        NO_OTHER_OBSERVABLE_EFFECTS,
        /** Removing the private allocation does not change any observation of allocation failure. */
        ALLOCATION_FAILURES_UNOBSERVABLE
    }
    private static final Set<Guard> REQUIRED = Set.copyOf(EnumSet.allOf(Guard.class));

    /** Each block holds independent lanes; each lane starts at zero and folds terms in increasing order. */
    public record Reduction(Scalar scalar, int lanes, List<Axis> order, Storage storage) {
        public Reduction {
            Objects.requireNonNull(scalar);
            Objects.requireNonNull(storage);
            order = List.copyOf(order);
            if (lanes < 1 || lanes > 8 || order.size() != 2 || !Set.copyOf(order).equals(Set.of(Axis.values())))
                throw new IllegalArgumentException("INVALID_ORDERED_REDUCTION");
        }
    }

    public record Plan(Reduction source, Reduction target, Set<Guard> guards) {
        public Plan {
            Objects.requireNonNull(source);
            Objects.requireNonNull(target);
            guards = Set.copyOf(guards);
        }
    }

    public record Result(Optional<Verified> verified, String reason, long work) { }

    /** A certificate of the conditional schedule identity, never evidence that caller guards hold. */
    public static final class Verified {
        private final Plan plan;
        private Verified(Plan plan) { this.plan = plan; }
        public Plan plan() { return plan; }
        public Set<Guard> callerObligations() { return REQUIRED; }
    }

    private OrderedScalarReduction() { }

    public static Result search(Reduction source, IterationLimits limits, BooleanSupplier cancellation) {
        var target = new Reduction(source.scalar(), source.lanes(), List.of(Axis.BLOCK, Axis.TERM), Storage.BLOCK_LOCALS);
        return verify(source, new Plan(source, target, REQUIRED), limits, cancellation);
    }

    /**
     * Replay the schedule independently of the proposer. For each (block,lane), both schedules
     * start at zero and apply the very same Java-width integer updates for terms 0..n-1.
     * No reassociation or numeric widening is permitted. Empty term sets keep zero. All finalizers
     * see the same scalar once, and the guards permit interleaving work on distinct cells.
     */
    public static Result verify(Reduction source, Plan plan, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(1);
            work.cells(16);
            if (plan == null || !source.equals(plan.source()) || !REQUIRED.equals(plan.guards()))
                return rejected(work);
            Reduction target = plan.target();
            work.charge(4L + source.lanes());
            if (source.storage() != Storage.PRIVATE_ARRAY || !source.order().equals(List.of(Axis.TERM, Axis.BLOCK))
                    || target.storage() != Storage.BLOCK_LOCALS || !target.order().equals(List.of(Axis.BLOCK, Axis.TERM))
                    || source.scalar() != target.scalar() || source.lanes() != target.lanes()) return rejected(work);
            return new Result(Optional.of(new Verified(plan)), "CONDITIONAL_ORDERED_SCALAR_REDUCTION", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static Result rejected(CertificateWork work) {
        return new Result(Optional.empty(), "ORDERED_REDUCTION_PLAN_DIFFERS", work.used());
    }
}
