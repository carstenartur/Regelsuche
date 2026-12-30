package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;

/**
 * Opt-in bounded search over acyclic expression graphs. Each node may refer to
 * any earlier node, including an intermediate used elsewhere in the result.
 * The prior is immutable and shared across calls. No training occurs in discovery.
 */
public record GraphPlan(int capacity, int featureWidth, GraphPrior prior, boolean neutralStart,
                        StructurePlan structure) {
    public GraphPlan(int capacity, int featureWidth, GraphPrior prior, boolean neutralStart) {
        this(capacity, featureWidth, prior, neutralStart, StructurePlan.disabled());
    }

    /** Give structure discovery an early, bounded share of the graph budget. */
    public GraphPlan withStructure(StructurePlan value) {
        return new GraphPlan(capacity, featureWidth, prior, neutralStart, value);
    }

    public GraphPlan(int capacity, int featureWidth, GraphPrior prior) {
        this(capacity, featureWidth, prior, false);
    }

    /**
     * Search once in a fixed order. Only if that produces no fitting proposal
     * may a trained order spend the remainder of the same work and time budgets.
     * Capacity bounds each node table, while work is cumulative across passes.
     */
    public GraphPlan withNeutralStart() { return new GraphPlan(capacity, featureWidth, prior, true, structure); }

    public GraphPlan {
        if (capacity < 0 || capacity > 32_768) throw new IllegalArgumentException("graph capacity");
        if (featureWidth < 0 || featureWidth > 128) throw new IllegalArgumentException("feature width");
        Objects.requireNonNull(prior);
        Objects.requireNonNull(structure);
    }

    /** Zero capacity leaves existing discovery unchanged. */
    public static GraphPlan disabled() { return new GraphPlan(0, 0, GraphPrior.empty()); }

    public static GraphPlan standard(GraphPrior prior) { return new GraphPlan(24_576, 24, prior); }
}
