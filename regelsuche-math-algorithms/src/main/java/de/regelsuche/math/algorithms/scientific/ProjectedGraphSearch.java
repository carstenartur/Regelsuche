package de.regelsuche.math.algorithms.scientific;

import java.util.Optional;

/** Single training-only proposal after masking one weak coordinate.
 * Pass only the remaining graph budget. A miss or timeout keeps the incumbent.
 */
public final class ProjectedGraphSearch {
    private ProjectedGraphSearch() {}

    /**
     * Run the configured graph plan on one fewer input. Rank the original
     * columns using at most the first 40 fitting rows. The weakest marginal
     * signal may still be important in an interaction, so use this as a separate
     * proposal after an unsuccessful search. All returned variable indices and
     * the final confirmation refer to the original input matrix.
     * With fewer than two inputs, no graph, or insufficient remaining generation
     * work the result is empty. The caller budgets any earlier search separately.
     */
    public static GraphProposal propose(ScientificSearch search, double[][] x, double[] y) {
        return run(search, x, y, search.budget().start(), null).proposal();
    }

    record Trial(int omitted, GraphProposal proposal) {}

    static Trial run(ScientificSearch search, double[][] x, double[] y, EquationSearchDeadline time,
                     StructureTrace trace) {
        EquationCandidateContext.checkObservations(x, y);
        if (x.length < 10 || x[0].length < 2 || x[0].length > ScientificFormula.MAX_INPUTS
                || search.graph().capacity() == 0 || time.stopRequested()) {
            return new Trial(-1, GraphProposal.empty(time.stopRequested()));
        }
        int d = x[0].length;
        long cost = RankProjection.cost(x.length, d);
        long left = search.budget().work().maxGenerationEvaluations() - cost;
        if (left <= 0) return new Trial(-1, GraphProposal.empty(time.stopRequested()));
        int[] fit = ValidationDesign.split(x)[0];
        double[][] inputs = new double[fit.length][];
        double[] outputs = new double[fit.length];
        for (int j = 0; j < fit.length; j++) {
            inputs[j] = x[fit[j]];
            outputs[j] = y[fit[j]];
        }
        int drop = RankProjection.omit(inputs, outputs);
        var axes = new ScientificFormula[d - 1];
        for (int j = 0; j < axes.length; j++) axes[j] = ScientificFormula.input(j < drop ? j : j + 1);
        var proposal = GraphSearch.fit(search, RankProjection.project(inputs, drop), outputs, x, y, time, left, trace, axes);
        boolean expired = time.stopRequested() || proposal.expired();
        return new Trial(drop, new GraphProposal(expired ? Optional.empty() : proposal.formula(),
                proposal.nodes(), proposal.duplicates(), proposal.promoted(), proposal.joins(),
                proposal.sharedNodes(), cost + proposal.generationWork(), expired, proposal.passes()));
    }
}
