package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.util.Optional;

/**
 * Allocate a fraction of graph time and generation work to a first pass over
 * shared coordinates. Unused time and work return to ordinary enumeration.
 * A share of 100 selects only the structural pass, zero disables it.
 */
public record StructurePlan(SubtermPrior prior, int percent, Optional<PairPrior> depth, boolean linked,
                            boolean scalarIndex) {
    public StructurePlan(SubtermPrior prior, int percent, Optional<PairPrior> depth, boolean linked) {
        this(prior, percent, depth, linked, false);
    }

    /**
     * Index short expressions at a single training coordinate before allocating
     * their full vectors. A hit is only a proposal and must pass forward replay.
     */
    public StructurePlan withScalarIndex(PairPrior pairs) {
        return new StructurePlan(prior, percent, Optional.of(pairs), false, true);
    }

    public StructurePlan(SubtermPrior prior, int percent, Optional<PairPrior> depth) {
        this(prior, percent, depth, false);
    }

    /**
     * Check both children of a prospective binary root together. Materialize
     * only matches. The time guard is chosen separately in GraphContinuation.
     */
    public StructurePlan withLinkedBranches(PairPrior pairs) {
        return new StructurePlan(prior, percent, Optional.of(pairs), true);
    }

    public StructurePlan(SubtermPrior prior, int percent) {
        this(prior, percent, Optional.empty());
    }

    /** Activate reserved depth rounds. An untrained pair prior gives neutral pair scores. */
    public StructurePlan withDepth(PairPrior pairs) {
        return new StructurePlan(prior, percent, Optional.of(pairs));
    }

    public StructurePlan {
        Objects.requireNonNull(prior);
        Objects.requireNonNull(depth);
        if (linked && scalarIndex) throw new IllegalArgumentException("choose a single branch strategy");
        if ((linked || scalarIndex) && depth.isEmpty()) throw new IllegalArgumentException("missing pair prior");
        if (percent < 0 || percent > 100) throw new IllegalArgumentException("structure percent");
    }

    public static StructurePlan disabled() { return new StructurePlan(SubtermPrior.empty(), 0); }
}
