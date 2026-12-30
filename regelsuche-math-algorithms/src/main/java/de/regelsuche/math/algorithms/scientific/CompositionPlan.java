package de.regelsuche.math.algorithms.scientific;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Opt-in fitting stage. A trial is one vector proposal, inverse probe or explicit
 * check of a reconstructed expression. All branches draw from the same limit.
 * The calling search deadline applies in addition to this deterministic bound.
 */
public record CompositionPlan(Set<Strategy> strategies, CompositionPrior prior, int trials, int width,
                              boolean simpleStart) {
    public enum Strategy {
        SHARED_TERMS, DIVERSE_BEAM, RECURSIVE_SPLIT, LEARNED_ORDER, ADAPTIVE_ALLOCATION
    }

    public CompositionPlan(Set<Strategy> strategies, CompositionPrior prior, int trials, int width) {
        this(strategies, prior, trials, width, false);
    }

    /** Reserve thirds for simple terms, unbiased composition, and the configured full strategy. */
    public CompositionPlan withSimpleStart() {
        return new CompositionPlan(strategies, prior, trials, width, true);
    }

    public CompositionPlan {
        strategies = Set.copyOf(strategies);
        Objects.requireNonNull(prior);
        if (trials < 0 || trials > 1_000_000) throw new IllegalArgumentException("invalid trial limit");
        if (width < 1 || width > 128) throw new IllegalArgumentException("invalid beam width");
    }

    public static CompositionPlan disabled() {
        return new CompositionPlan(Set.of(), CompositionPrior.empty(), 0, 1);
    }

    public static CompositionPlan standard(CompositionPrior prior) {
        return new CompositionPlan(EnumSet.allOf(Strategy.class), prior, 12_288, 24);
    }

    public CompositionPlan without(Strategy... removed) {
        var selected = EnumSet.noneOf(Strategy.class);
        selected.addAll(strategies);
        for (var option : removed) selected.remove(Objects.requireNonNull(option));
        return new CompositionPlan(selected, prior, trials, width, simpleStart);
    }

    boolean uses(Strategy option) { return strategies.contains(option); }
}
