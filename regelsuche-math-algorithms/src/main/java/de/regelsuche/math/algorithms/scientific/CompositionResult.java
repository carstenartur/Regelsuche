package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;

/**
 * Refinement followed by an optional fresh search for the response structure.
 * If no new structure passes the independent confirmation, keep the refined model.
 */
public record CompositionResult(ScientificFormula selected, FormulaRefinement.Result refinement,
                                int trials, boolean expired) {
    public CompositionResult {
        Objects.requireNonNull(selected);
        Objects.requireNonNull(refinement);
    }

    public boolean replaced() { return selected != refinement.selected(); }
}
