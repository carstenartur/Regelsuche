package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Optional, caller-supplied proposals over the typed measurement language. A provider receives
 * only fitting observations and fitting-only seeds. It must respect the supplied remaining
 * budget, avoid external evaluation labels and return finite, bounded portable trees. The
 * core checks every consumed proposal and fits it before the ordinary independent holdouts.
 * Arbitrary callback work is cooperative: this interface is not a process or time sandbox.
 */
public interface EquationCandidateProvider {
    String id();
    List<ScientificFormula> propose(EquationCandidateContext context);

    /**
     * A provider for one scalar graph. All entry points delegate to the same
     * generation routine with the caller's grant and deadline, when supplied.
     */
    interface SingleSeries extends EquationCandidateProvider {
        @Override default boolean requiresSingleSeries() { return true; }
        @Override default List<ScientificFormula> propose(EquationCandidateContext context) {
            return generate(context).proposals();
        }
        @Override default Generation generate(EquationCandidateContext context) {
            return generate(context, context.budget().maxEvaluations());
        }
        @Override default Generation generate(EquationCandidateContext context, long assignedGeneration) {
            return generate(context, assignedGeneration, EquationSearchDeadline.unlimited());
        }
        @Override Generation generate(EquationCandidateContext context, long assignedGeneration,
                                      EquationSearchDeadline deadline);
    }

    /** A single invocation's proposals and evidence; legacy callbacks explicitly have no generation accounting. */
    record Generation(List<ScientificFormula> proposals, Optional<EquationGenerationEvidence> evidence) {
        public Generation {
            proposals = List.copyOf(proposals);
            Objects.requireNonNull(evidence, "evidence");
        }
    }

    /**
     * The common pipeline retains this returned evidence, never a provider's mutable last-call accessor.
     * The shared ledger accepts only {@link EquationCandidateWorkBudget#GENERATION_UNIT}; unrelated resource
     * units must not be relabelled as these operations. Legacy callbacks remain explicitly unmetered.
     */
    default Generation generate(EquationCandidateContext context) {
        return new Generation(propose(context), Optional.empty());
    }

    /** Explicit generation grant, separate from the unchanged fitting context's budget. */
    default Generation generate(EquationCandidateContext context, long assignedGeneration) {
        return generate(context);
    }

    /**
     * Shares the invocation's existing runtime allowance with cooperative generators.
     * Legacy callbacks keep their implementation and may overrun while already executing.
     * A consumer must not reset or replace this allowance with a fresh timeout.
     */
    default Generation generate(EquationCandidateContext context, long assignedGeneration,
                                EquationSearchDeadline deadline) {
        Objects.requireNonNull(deadline, "deadline");
        return deadline.stopRequested() ? new Generation(List.of(), Optional.empty())
                : generate(context, assignedGeneration);
    }

    /**
     * Whether this provider interprets its rows as one scalar graph. Grouped entry points
     * reject such providers before invocation because the context does not carry series IDs.
     * Callers using the ungrouped entry point are responsible for supplying one graph.
     */
    default boolean requiresSingleSeries() { return false; }

    /** Called for an attempted common fit while runtime remains, before holdout validation. */
    default void observe(EquationCandidateFeedback feedback) {}

    /** The same invocation allowance also covers cooperative feedback processing. */
    default void observe(EquationCandidateFeedback feedback, EquationSearchDeadline deadline) {
        if (!Objects.requireNonNull(deadline, "deadline").stopRequested()) observe(feedback);
    }
}
