package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Set;

/** Immutable scheduling decisions. Actual executed work and termination are recorded in the search run. */
public record SearchPlan(Set<SearchCapability> enabled, List<Decision> decisions) {
    public SearchPlan {
        enabled = Set.copyOf(enabled);
        decisions = List.copyOf(decisions);
    }

    public record Decision(SearchCapability capability, ActivationMode mode, boolean active, String reason) {}
}
