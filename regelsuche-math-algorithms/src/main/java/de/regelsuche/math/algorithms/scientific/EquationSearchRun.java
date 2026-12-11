package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;

/** A legacy equation result paired with all immutable evidence from the same invocation. */
public record EquationSearchRun(EquationSearchResult result, EquationSearchEvidence evidence) {
    public EquationSearchRun {
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(evidence, "evidence");
        if (!result.diagnostics().equals(evidence.diagnostics())) {
            throw new IllegalArgumentException("search result and evidence describe different diagnostics");
        }
    }
}
