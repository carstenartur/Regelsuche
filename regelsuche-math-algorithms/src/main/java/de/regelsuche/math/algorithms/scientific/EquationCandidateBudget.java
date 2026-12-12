package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;

/**
 * Deterministic limits for the optional portable-formula pipeline. Evaluations count visited
 * expression nodes over fitting rows, including numerical derivatives and final replay; they
 * are shared by all core fits in an invocation. Linear algebra is separately bounded by rows,
 * parameters and iterations. These counts are not elapsed-time limits. Zero candidates or
 * evaluations disables extra work; zero iterations still permits an affine outer fit.
 * Callback generation and feedback are cooperative caller-owned work, not metered by these
 * core-fit counters. No allocation mode is a callback, process or elapsed-time sandbox.
 */
public record EquationCandidateBudget(int maxCandidates, int maxNodes, int maxDepth, int maxParameters,
                                      int maxIterations, long maxEvaluations, int maxPopulation,
                                      int maxGenerations, long seed, Allocation allocation) {
    /**
     * SEQUENTIAL preserves the original shared remaining allowance. FAIR reserves equal
     * candidate and evaluation shares for every provider and the optional recursive stage.
     * Integer remainders go to stable identifiers ({@code provider:<id>} and
     * {@code option:recursive_formula}) in lexical order. A zero share in either resource
     * skips that stage. Unspent reservations are not reclaimed or used for restarts.
     * INTERACTIVE runs each stage once in caller order, shares preceding fitting-only
     * formulas and divides the actual remaining work among the remaining stages.
     * Unspent work is therefore available to later stages; no holdout steers allocation.
     */
    public enum Allocation { SEQUENTIAL, FAIR, INTERACTIVE }

    /** Preserves the original constructor and sequential scheduling. */
    public EquationCandidateBudget(int maxCandidates, int maxNodes, int maxDepth, int maxParameters,
                                   int maxIterations, long maxEvaluations, int maxPopulation,
                                   int maxGenerations, long seed) {
        this(maxCandidates, maxNodes, maxDepth, maxParameters, maxIterations, maxEvaluations,
                maxPopulation, maxGenerations, seed, Allocation.SEQUENTIAL);
    }

    public EquationCandidateBudget {
        Objects.requireNonNull(allocation, "allocation");
        if (maxCandidates < 0 || maxCandidates > 100_000) throw new IllegalArgumentException("maxCandidates must be 0 to 100000");
        if (maxNodes < 5 || maxNodes > 512) throw new IllegalArgumentException("maxNodes must be 5 to 512");
        if (maxDepth < 2 || maxDepth > 32) throw new IllegalArgumentException("maxDepth must be 2 to 32");
        if (maxParameters < 2 || maxParameters > 32) throw new IllegalArgumentException("maxParameters must be 2 to 32");
        if (maxIterations < 0 || maxIterations > 256) throw new IllegalArgumentException("maxIterations must be 0 to 256");
        if (maxEvaluations < 0 || maxEvaluations > 1_000_000_000_000L) throw new IllegalArgumentException("invalid maxEvaluations");
        if (maxPopulation < 1 || maxPopulation > 256) throw new IllegalArgumentException("maxPopulation must be 1 to 256");
        if (maxGenerations < 0 || maxGenerations > 128) throw new IllegalArgumentException("maxGenerations must be 0 to 128");
    }

    /** A conservative experimental starting point; existing discovery profiles do not enable it. */
    public static EquationCandidateBudget standard() {
        return new EquationCandidateBudget(768, 63, 12, 12, 20, 20_000_000, 32, 6, 4721);
    }

    /** Explicitly selects scheduling without changing any work or structural ceiling. */
    public EquationCandidateBudget withAllocation(Allocation mode) {
        return new EquationCandidateBudget(maxCandidates, maxNodes, maxDepth, maxParameters,
                maxIterations, maxEvaluations, maxPopulation, maxGenerations, seed, mode);
    }

    /** Additive generation allowance; preserves this record's original ten-component shape. */
    public EquationCandidateWorkBudget withGenerationEvaluations(long evaluations) {
        return new EquationCandidateWorkBudget(this, evaluations);
    }

    EquationCandidateBudget remaining(int candidates, long evaluations) {
        return allowance(Math.max(0, maxCandidates - candidates), Math.max(0, maxEvaluations - evaluations));
    }

    EquationCandidateBudget allowance(int candidates, long evaluations) {
        return new EquationCandidateBudget(candidates, maxNodes, maxDepth, maxParameters,
                maxIterations, evaluations, maxPopulation, maxGenerations, seed, allocation);
    }
}
