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
    private final LinkedHashMap<Expr, FormulaRefinement.Result> entries = new LinkedHashMap<>();

    RefinementArchive(ScientificSearch search, SearchPlan plan) {
        this.search = search;
        this.plan = plan;
    }

    List<FormulaRefinement.Result> snapshot() { return List.copyOf(entries.values()); }

    Optional<FormulaRefinement.Result> lookup(ScientificFormula formula) {
        if (entries.isEmpty() || !eligible(formula)) return Optional.empty();
        return Optional.ofNullable(entries.get(formula.tree()));
    }

    private static boolean eligible(ScientificFormula f) {
        return f.portableTree().isPresent() && f.depth() <= 64 && f.operationCount() <= 500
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
}
