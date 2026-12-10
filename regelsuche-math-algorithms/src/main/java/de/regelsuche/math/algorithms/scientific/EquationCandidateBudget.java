package de.regelsuche.math.algorithms.scientific;

/**
 * Deterministic limits for the optional portable-formula pipeline. Evaluations count visited
 * expression nodes over fitting rows, including numerical derivatives and final replay; they
 * are shared by all core fits in an invocation. Linear algebra is separately bounded by rows,
 * parameters and iterations. These counts are not elapsed-time limits. Zero candidates or
 * evaluations disables extra work; zero iterations still permits an affine outer fit.
 */
public record EquationCandidateBudget(int maxCandidates, int maxNodes, int maxDepth, int maxParameters,
                                      int maxIterations, long maxEvaluations, int maxPopulation,
                                      int maxGenerations, long seed) {
    public EquationCandidateBudget {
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

    EquationCandidateBudget remaining(int candidates, long evaluations) {
        return new EquationCandidateBudget(Math.max(0, maxCandidates - candidates), maxNodes, maxDepth,
                maxParameters, maxIterations, Math.max(0, maxEvaluations - evaluations), maxPopulation, maxGenerations, seed);
    }
}
