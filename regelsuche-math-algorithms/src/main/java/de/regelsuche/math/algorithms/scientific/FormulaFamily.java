package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Representations of one hypothesis on the common finite real domain.
 * A sampled numerical match alone never joins two hypotheses. The original
 * family comes first. The representative is the selected form if applicable.
 */
public record FormulaFamily(ScientificFormula representative, List<ScientificFormula> forms) {
    public FormulaFamily {
        Objects.requireNonNull(representative);
        forms = List.copyOf(forms);
        if (!forms.contains(representative)) throw new IllegalArgumentException("missing representative");
    }

    static List<FormulaFamily> group(ScientificFormula original, List<FormulaRefinement.Candidate> candidates,
                                     ScientificFormula selected) {
        var identities = new ArrayList<ScientificFormula>();
        identities.add(original);
        var hypotheses = new ArrayList<FormulaFamily>();
        for (var c : candidates) {
            switch (c.reason()) {
                // Both rewrites have a domain guard. Learned scales and reconstructed
                // constants may also fit the observations, but need their own family.
                case RECIPROCAL_LOGS, REAL_NORMALIZATION -> identities.add(c.formula());
                default -> hypotheses.add(new FormulaFamily(c.formula(), List.of(c.formula())));
            }
        }
        hypotheses.addFirst(new FormulaFamily(identities.contains(selected) ? selected : original, identities));
        return List.copyOf(hypotheses);
    }
}
