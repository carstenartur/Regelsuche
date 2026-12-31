package de.regelsuche.math.algorithms.scientific;

/**
 * Fixed reservations made before the first generator runs. Providers and recursive
 * search remain one pipeline with their own allocation policy. Fitting remainders
 * go to that pipeline, composition and graph in order, skipping inactive phases.
 */
record DiscoveryWork(ScientificSearch pipeline, ScientificSearch composition, ScientificSearch graph) {
    static DiscoveryWork split(ScientificSearch search, boolean pipeline, int fittingRows) {
        boolean compose = search.composition().trials() > 0;
        boolean graph = search.graph().capacity() > 0;
        if (!compose && !graph) return new DiscoveryWork(search, search, search);

        int phases = (pipeline ? 1 : 0) + (compose ? 1 : 0) + (graph ? 1 : 0);
        long total = search.budget().work().maxGenerationEvaluations();
        long optional = total - (pipeline ? share(total, phases, 0) : 0);
        long trials = Math.min(optional, CompositionSearch.generationCeiling(search, fittingRows));
        if (!graph) optional = trials;

        // GraphSearch.discover already subtracts the full composition ceiling from
        // this pool, even when graph runs first. Do not subtract the trials twice.
        return new DiscoveryWork(
                reserve(search, phases, pipeline ? 0 : -1, total - optional),
                reserve(search, phases, compose ? (pipeline ? 1 : 0) : -1, trials),
                reserve(search, phases, graph ? phases - 1 : -1, optional));
    }

    private static ScientificSearch reserve(ScientificSearch search, int phases, int index, long generation) {
        var budget = search.budget().work().fitting();
        var fitting = budget.allowance((int) share(budget.maxCandidates(), phases, index),
                share(budget.maxEvaluations(), phases, index));
        return search.withWork(fitting.withGenerationEvaluations(index < 0 ? 0 : generation));
    }

    private static long share(long total, int phases, int index) {
        if (index < 0) return 0;
        return total / phases + (index < total % phases ? 1 : 0);
    }
}
