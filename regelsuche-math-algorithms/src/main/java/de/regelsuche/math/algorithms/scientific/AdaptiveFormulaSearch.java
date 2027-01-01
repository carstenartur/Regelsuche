package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Recipe;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Result;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Study;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Trial;
import de.regelsuche.math.algorithms.scientific.ResidualRules.Family;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Opt-in predictive search. Compares global surfaces, boosted local expressions,
 * a complementary pair, and a compact joint regression on the same six group folds.
 * All selection scores are internal, including the choice of blend and stage count.
 */
public final class AdaptiveFormulaSearch {
    private AdaptiveFormulaSearch() {}

    /**
     * Both paths receive three initial stages. Each extra block buys three more
     * gradient stages on one path. This is a deterministic work limit, not a time limit.
     */
    public static Result fit(double[][] x, double[] y, long[] groups, Domain domain, long seed, int extraBlocks) {
        if (extraBlocks < 0 || extraBlocks > 6) throw new IllegalArgumentException("Expected 0 to 6 extra blocks");
        var study = new Study(x, y, groups, domain, seed);
        populate(study, y, extraBlocks);
        return study.finish();
    }

    static void populate(Study study, double[] y, int extraBlocks) {
        study.surfaces();
        var local = new Path(Family.LOCAL);
        var hinge = new Path(Family.HINGE);
        local.advance(study);
        hinge.advance(study);
        for (int i = 0; i < extraBlocks; i++) {
            var next = local.priority() >= hinge.priority() ? local : hinge;
            if (next.priority() == 0) break;
            next.advance(study);
        }
        if (study.stopped()) return;
        var best = study.ranked().getFirst();
        var blend = complementary(study.trials, y);
        Recipe combined = best.recipe();
        if (blend != null) {
            combined = blend.recipe();
            study.evaluate(combined);
        }
        var source = combined;
        if (blend != null) {
            study.evaluate(new Recipe("joint/" + source.name(), sample ->
                    SymbolicFit.fit(sample.x(), sample.y(), source.fit().apply(sample).terms, 1)));
        }
        study.evaluate(new Recipe("joint-sparse/" + source.name(), sample ->
                compact(sample, source.fit().apply(sample))));
    }

    private static final class Path {
        private final Family family;
        private final IdentityHashMap<Sample, ResidualRules> states = new IdentityHashMap<>();
        private int blocks;
        private double error;
        private double gain;

        Path(Family family) {
            this.family = family;
        }

        void advance(Study study) {
            int before = study.trials.size();
            int stages = 3 * ++blocks;
            var recipe = new Recipe(family + "/" + stages, sample -> {
                // Refitting an earlier checkpoint must not consume later stages.
                var path = sample == study.data ? new ResidualRules(sample, family)
                        : states.computeIfAbsent(sample, s -> new ResidualRules(s, family));
                return path.extend(stages);
            });
            study.evaluate(recipe);
            if (study.trials.size() == before) {
                error = Double.POSITIVE_INFINITY;
                gain = 0;
                return;
            }
            double current = study.trials.getLast().score().validationRmse();
            double previous = blocks == 1 ? study.trials.getFirst().score().validationRmse() : error;
            gain = Math.max(0, previous - current);
            error = current;
        }

        double priority() {
            return error == 0 || !Double.isFinite(error) ? 0 : (gain / error + 0.01) / blocks;
        }
    }

    record Blend(Trial a, Trial b, double weight) {
        Recipe recipe() {
            String name = "blend/" + weight + "/" + a.recipe().name() + "/" + b.recipe().name();
            return new Recipe(name, sample -> merge(a.recipe().fit().apply(sample),
                    b.recipe().fit().apply(sample), weight));
        }
    }

    // Squared risk of a weighted pair includes its residual cross-product.
    // Compare the best distinct pair and its joint refit against all singles, including the original leader.
    static Blend complementary(List<Trial> trials, double[] y) {
        Blend winner = null;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < trials.size(); i++) {
            var a = trials.get(i);
            for (int j = 0; j < i; j++) {
                var b = trials.get(j);
                if (Arrays.equals(a.predictions(), b.predictions())) continue;
                double cross = 0;
                for (int k = 0; k < a.predictions().length; k++) {
                    double target = y[k % y.length];
                    cross += (a.predictions()[k] - target) * (b.predictions()[k] - target);
                }
                cross /= a.predictions().length;
                for (double w : new double[] {0.25, 0.5, 0.75}) {
                    double u = w * a.score().validationRmse();
                    double v = (1 - w) * b.score().validationRmse();
                    double rmse = Math.sqrt(Math.max(0, u * u + v * v + 2 * w * (1 - w) * cross));
                    if (rmse < best * (1 - 1e-10)) {
                        winner = new Blend(a, b, w);
                        best = rmse;
                    }
                }
            }
        }
        return winner;
    }

    private record Coefficient(ScientificFormula term, double value) {}

    /** Merge structurally identical basis expressions before testing the combined predictor. */
    static SymbolicFit merge(SymbolicFit a, SymbolicFit b, double w) {
        var unique = new LinkedHashMap<Expr, Coefficient>();
        accumulate(unique, a, w);
        accumulate(unique, b, 1 - w);
        var terms = unique.values().stream().filter(c -> c.value != 0).toList();
        return new SymbolicFit(terms.stream().map(Coefficient::term).toList(),
                terms.stream().mapToDouble(Coefficient::value).toArray(), a.intercept * w + b.intercept * (1 - w));
    }

    private static void accumulate(LinkedHashMap<Expr, Coefficient> unique, SymbolicFit fit, double weight) {
        for (int i = 0; i < fit.terms.size(); i++) {
            var term = fit.terms.get(i);
            unique.merge(term.tree(), new Coefficient(term, fit.weights[i] * weight),
                    (u, v) -> new Coefficient(u.term, u.value + v.value));
        }
    }

    /** Approximate simplification is a separate competitor, never a rewrite of the validated model. */
    static SymbolicFit compact(Sample sample, SymbolicFit fit) {
        var impacts = new ArrayList<Coefficient>();
        for (int i = 0; i < fit.terms.size(); i++) {
            var term = fit.terms.get(i);
            var col = SparseAdditiveSearch.column(sample.x(), "", term.boundedOperationCount(), term);
            if (col != null) impacts.add(new Coefficient(term, Math.abs(fit.weights[i]) * col.scale()));
        }
        impacts.sort((a, b) -> Double.compare(b.value, a.value));
        double cutoff = impacts.isEmpty() ? 0 : impacts.getFirst().value * 0.01;
        var active = impacts.stream().filter(c -> c.value > cutoff).limit(16).map(Coefficient::term).toList();
        var result = SymbolicFit.fit(sample.x(), sample.y(), active, 0.1);
        for (int j = 0; j < result.weights.length; j++)
            result.weights[j] = SimpleConstantSearch.unit(result.weights[j]);
        return result;
    }
}
