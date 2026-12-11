package de.regelsuche.math.algorithms.scientific;

import java.util.List;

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
     * Whether this provider interprets its rows as one scalar graph. Grouped entry points
     * reject such providers before invocation because the context does not carry series IDs.
     * Callers using the ungrouped entry point are responsible for supplying one graph.
     */
    default boolean requiresSingleSeries() { return false; }

    /** Called once for each attempted common fit, before any holdout validation of that proposal. */
    default void observe(EquationCandidateFeedback feedback) {}
}
