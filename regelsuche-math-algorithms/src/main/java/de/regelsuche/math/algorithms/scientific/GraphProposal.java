package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.util.Optional;

/** One proposal fixed before confirmation, with invocation-local graph diagnostics. */
public record GraphProposal(Optional<ScientificFormula> formula, int nodes, int duplicates,
                            int promoted, int joins, int sharedNodes, long generationWork,
                            boolean expired, int passes) {
    public GraphProposal {
        Objects.requireNonNull(formula);
        if (nodes < 0 || duplicates < 0 || promoted < 0 || joins < 0 || sharedNodes < 0
                || passes < 0 || passes > 3 || generationWork < 0 || (expired && formula.isPresent())) {
            throw new IllegalArgumentException("inconsistent graph proposal");
        }
    }

    static GraphProposal empty(boolean expired) {
        return new GraphProposal(Optional.empty(), 0, 0, 0, 0, 0, 0, expired, 0);
    }
}
