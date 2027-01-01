package de.regelsuche.math.algorithms.scientific;

import java.util.List;

/** Auditable inner validation. Row indices refer only to the caller's training sample. */
public record ForecastTrace(ScientificFormula model, int selected, List<Candidate> candidates) {
    public ForecastTrace {
        candidates = List.copyOf(candidates);
        if (selected < 0 || selected >= candidates.size()) throw new IllegalArgumentException("Invalid selection");
    }

    public enum Decision { SELECTED, HIGHER_ERROR, TIE_ORDER, NUMERIC_FAILURE, NO_VALIDATION_GROUPS }
    public record Candidate(String recipe, double squaredError, List<Fold> folds, Decision decision) {
        public Candidate { folds = List.copyOf(folds); }
    }
    public record Fold(List<Integer> validationRows, double squaredError) {
        public Fold { validationRows = List.copyOf(validationRows); }
    }
}
