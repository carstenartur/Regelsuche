package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

/**
 * Invocation-local postprocessing of the same fitting-only population used to seed
 * providers. The selected model, validation observations and scores are unavailable
 * until all variants have been generated. No display text is parsed.
 */
final class RefinementArchive {
    private final ScientificSearch search;
    private final SearchPlan plan;
    private final DiscoveryWork work;
    private final LinkedHashMap<Expr, FormulaRefinement.Result> entries = new LinkedHashMap<>();

    RefinementArchive(ScientificSearch search, SearchPlan plan) {
        this(search, plan, DiscoveryWork.split(search, false, ScientificEquationSearch.MAX_SAMPLED_ROWS));
    }

    RefinementArchive(ScientificSearch search, SearchPlan plan, DiscoveryWork work) {
        this.work = work;
        this.search = search;
        this.plan = plan;
    }

    /** Run the opt-in graph portfolio before the slower families. Hold its
     * candidates apart until validation so provider routing stays independent. */
    List<EquationModel> earlyGraph(double[][] x, double[] y, EquationSearchDeadline deadline) {
        if (search.graph().structure().percent() == 0 || search.graph().capacity() == 0) return List.of();
        var slice = deadline.limited()
                ? new EquationSearchDeadline(deadline.remainingNanos() / 3, () -> -deadline.remainingNanos(), deadline)
                : deadline;
        return SearchCosts.measure("GRAPH", () -> register("GRAPH", GraphSearch.discover(work.graph(), x, y, slice)));
    }

    List<EquationModel> compositions(List<EquationModel> seeds, List<EquationModel> additional,
                                     double[][] fitX, double[] fitY, EquationSearchDeadline deadline) {
        boolean lateGraph = search.graph().capacity() > 0 && search.graph().structure().percent() == 0;
        if (search.composition().trials() == 0 && !lateGraph) return List.of();
        return SearchCosts.measure(search.composition().trials() == 0 ? "GRAPH" : "COMPOSITION", () -> {
            for (var batch : List.of(seeds, additional)) {
                for (var model : batch) {
                    if (deadline.stopRequested()) return List.of();
                    if (CompositionSearch.matches(model.evaluator(), fitX, fitY, 1e-7)) return List.of();
                }
            }
            List<EquationModel> models = register("COMPOSITION", CompositionSearch.fit(work.composition(), fitX, fitY, deadline));
            if (!models.isEmpty() || !lateGraph || deadline.stopRequested()) return models;
            if (search.composition().trials() == 0) return register("GRAPH", GraphSearch.discover(work.graph(), fitX, fitY, deadline));
            return SearchCosts.measure("GRAPH", () -> register("GRAPH", GraphSearch.discover(work.graph(), fitX, fitY, deadline)));
        });
    }

    List<FormulaRefinement.Result> snapshot() { return List.copyOf(entries.values()); }

    Optional<FormulaRefinement.Result> lookup(ScientificFormula formula) {
        if (entries.isEmpty() || !eligible(formula)) return Optional.empty();
        return Optional.ofNullable(entries.get(formula.tree()));
    }

    private static boolean eligible(ScientificFormula f) {
        return f.portableTree().isPresent() && f.depth() <= 64 && f.boundedOperationCount() <= 500
                && FormulaTreeOps.nodes(f.tree()) <= 1024;
    }

    void collect(List<EquationModel> seeds, List<EquationModel> additional, double[][] x, double[] y,
                 EquationSearchDeadline deadline) {
        if (plan.enabled().stream().noneMatch(c -> c.phase() == SearchPhase.REFINEMENT)) return;
        var budget = search.budget().work().fitting();
        int limit = Math.min(budget.maxPopulation(), budget.maxCandidates());
        if (limit == 0 || deadline.stopRequested()) return;
        var scored = new ArrayList<FittingFormulaArchive.Entry>();
        var seen = new HashSet<Expr>();
        for (var source : List.of(seeds, additional)) {
            for (var model : source) {
                if (deadline.stopRequested()) return;
                var formula = model.archiveFormula().orElse(null);
                if (formula == null || !search.language().allows(formula) || !eligible(formula) || !seen.add(formula.tree())) continue;
                double error = 0;
                for (int i = 0; i < y.length; i++) {
                    double diff = formula.applyAsDouble(x[i]) - y[i];
                    error = Math.fma(diff, diff, error);
                }
                if (Double.isFinite(error)) scored.add(new FittingFormulaArchive.Entry(formula, error / y.length));
            }
        }
        for (var entry : FittingFormulaArchive.select(scored, limit)) {
            if (deadline.stopRequested()) break;
            var result = search.refineWithinBudget(entry.formula(), x, y, plan.enabled(), deadline);
            entries.put(entry.formula().tree(), result);
        }
    }

    private static List<EquationModel> register(String name, List<EquationModel> models) {
        SearchCosts.emitted(name, models);
        return models;
    }
}
