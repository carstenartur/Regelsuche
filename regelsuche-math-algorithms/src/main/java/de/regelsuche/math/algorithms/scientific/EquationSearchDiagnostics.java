package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable, training-only observations of search work. Counts describe executed stages;
 * they cannot determine whether a rejected expression was the unknown true equation.
 */
public record EquationSearchDiagnostics(List<Stage> stages, Termination termination, long elapsedNanos) {
    /** Why optional adaptive work ended; completion does not certify the selected equation. */
    public enum Termination { COMPLETED, SUFFICIENT_FIT, TIME_LIMIT, REFIT_LIMIT, CANCELLED,
        CANDIDATE_LIMIT, EVALUATION_LIMIT, GENERATION_LIMIT }

    /** Operational rejection causes, not claims about unknown external accuracy. */
    public enum Rejection { NONFINITE_SCREEN, SCREEN, PARAMETER_FIT, FIT_VALIDATION, VALIDATION, DUPLICATE,
        INVALID_FORMULA, PROVIDER_FAILURE }

    /**
     * Work in one generator and progressive level. Proposed structures, refit attempts and
     * accepted models are distinct units; rejection counters need not sum to proposed.
     */
    public record Stage(String generator, int level, long proposed, long refits, long accepted,
                        Map<Rejection, Long> rejections, long elapsedNanos, long evaluations) {
        /** Preserves existing instrumentation constructors; older stages do not count tree evaluations. */
        public Stage(String generator, int level, long proposed, long refits, long accepted,
                     Map<Rejection, Long> rejections, long elapsedNanos) {
            this(generator, level, proposed, refits, accepted, rejections, elapsedNanos, 0);
        }

        public Stage {
            Objects.requireNonNull(generator, "generator");
            if (generator.isBlank() || level < 0 || proposed < 0 || refits < 0 || accepted < 0 || elapsedNanos < 0 || evaluations < 0) {
                throw new IllegalArgumentException("stage identifiers and counters must be valid");
            }
            rejections = Map.copyOf(rejections);
            if (rejections.values().stream().anyMatch(count -> count < 0)) {
                throw new IllegalArgumentException("rejection counters must be nonnegative");
            }
        }
    }

    public EquationSearchDiagnostics {
        stages = List.copyOf(stages);
        Objects.requireNonNull(termination, "termination");
        if (elapsedNanos < 0) throw new IllegalArgumentException("elapsedNanos must be nonnegative");
    }

    public static EquationSearchDiagnostics empty() {
        return new EquationSearchDiagnostics(List.of(), Termination.COMPLETED, 0);
    }
}
