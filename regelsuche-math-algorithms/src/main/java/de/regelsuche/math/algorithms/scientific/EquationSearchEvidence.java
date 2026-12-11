package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Immutable invocation evidence alongside the unchanged public search and diagnostics records. */
public record EquationSearchEvidence(List<Stage> stages, EquationSearchDiagnostics.Termination termination,
        long elapsedNanos, List<EquationGenerationEvidence> generations, Optional<Work> optionalWork,
        Optional<String> configuration) {
    /** Each validation count is inseparably associated with its original diagnostics stage. */
    public record Stage(EquationSearchDiagnostics.Stage diagnostics, long validationPredictions) {
        public Stage {
            Objects.requireNonNull(diagnostics, "diagnostics");
            if (validationPredictions < 0) throw new IllegalArgumentException("negative validation predictions");
        }
    }

    /** Unlike units stay separate; the assignment contains both fitting and generation grants. */
    public record Work(EquationCandidateWorkBudget assigned, int candidates, long fittingEvaluations,
                       long generationEvaluations) {
        public Work {
            Objects.requireNonNull(assigned, "assigned");
            if (candidates < 0 || candidates > assigned.fitting().maxCandidates() || fittingEvaluations < 0
                    || fittingEvaluations > assigned.fitting().maxEvaluations() || generationEvaluations < 0
                    || generationEvaluations > assigned.maxGenerationEvaluations()) {
                throw new IllegalArgumentException("optional work exceeds its assigned allowance");
            }
        }
    }

    public EquationSearchEvidence {
        stages = List.copyOf(stages);
        generations = List.copyOf(generations);
        Objects.requireNonNull(termination, "termination");
        Objects.requireNonNull(optionalWork, "optionalWork");
        Objects.requireNonNull(configuration, "configuration");
        if (elapsedNanos < 0) throw new IllegalArgumentException("elapsedNanos must be nonnegative");
        configuration.ifPresent(value -> {
            if (value.isBlank() || value.length() > 16_384) throw new IllegalArgumentException("invalid configuration");
        });
    }

    public EquationSearchDiagnostics diagnostics() {
        return new EquationSearchDiagnostics(stages.stream().map(Stage::diagnostics).toList(), termination, elapsedNanos);
    }

    public static EquationSearchEvidence empty() {
        return new EquationSearchEvidence(List.of(), EquationSearchDiagnostics.Termination.COMPLETED, 0,
                List.of(), Optional.empty(), Optional.empty());
    }

    public EquationSearchEvidence withConfiguration(String canonicalConfiguration) {
        return new EquationSearchEvidence(stages, termination, elapsedNanos, generations, optionalWork,
                Optional.of(canonicalConfiguration));
    }
}
