package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;
import java.util.Set;

/** Admission policy for optional work, independent of task identities and labels.
 * The two estimates are the rounded median cost of successful proposals on the
 * calibration split. A clock budget is still cooperative. Explicit requests bypass
 * these estimates, never the outer deadline. */
final class RefinementPolicy {
    private RefinementPolicy() {}

    static String skip(SearchCapability stage, Set<SearchCapability> active,
                       EquationSearchDeadline deadline) {
        if (stage == INTEGER_RELATIONS && active.contains(COMPOSITE_CONSTANTS)
                || stage == MISSING_VARIABLES && active.contains(INVERSE_RESIDUALS))
            return "prefer selectable recovery over diagnostics, enable explicitly to collect both";
        long minimum = switch (stage) {
            case COMPOSITE_CONSTANTS -> 160_000L;
            case INVERSE_RESIDUALS -> 300_000L;
            default -> 0;
        };
        return minimum > 0 && deadline.remainingNanos() < minimum
                ? "insufficient remaining time for automatic refinement" : null;
    }
}
