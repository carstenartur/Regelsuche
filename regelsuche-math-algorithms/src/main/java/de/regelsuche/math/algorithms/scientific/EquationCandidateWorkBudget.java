package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;

/** Additive independent generation allowance around the unchanged common-fitting budget. */
public record EquationCandidateWorkBudget(EquationCandidateBudget fitting, long maxGenerationEvaluations) {
    public static final String GENERATION_UNIT = "formula-nodes-and-scalar-transforms/v1";

    public EquationCandidateWorkBudget {
        Objects.requireNonNull(fitting, "fitting");
        if (maxGenerationEvaluations < 0 || maxGenerationEvaluations > 1_000_000_000_000L) {
            throw new IllegalArgumentException("invalid maxGenerationEvaluations");
        }
    }

    /** Legacy provider calls receive an independent generation allowance equal to their fitting ceiling. */
    public static EquationCandidateWorkBudget from(EquationCandidateBudget fitting) {
        return new EquationCandidateWorkBudget(fitting, fitting.maxEvaluations());
    }

    public EquationCandidateWorkBudget withAllocation(EquationCandidateBudget.Allocation allocation) {
        return new EquationCandidateWorkBudget(fitting.withAllocation(allocation), maxGenerationEvaluations);
    }
}
