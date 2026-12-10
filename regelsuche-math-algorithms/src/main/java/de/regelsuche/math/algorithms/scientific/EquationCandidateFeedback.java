package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;

/** Outcome of the common fit on fitting observations only; no holdout score is exposed. */
public record EquationCandidateFeedback(ScientificFormula proposal, ScientificFormulaFit.Result fit) {
    public EquationCandidateFeedback {
        Objects.requireNonNull(proposal, "proposal");
        Objects.requireNonNull(fit, "fit");
    }
}
