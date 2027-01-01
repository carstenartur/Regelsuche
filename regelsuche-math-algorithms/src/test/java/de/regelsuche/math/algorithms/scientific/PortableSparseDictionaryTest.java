package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class PortableSparseDictionaryTest {
    @Test void everyRetainedNativeFeatureHasAnExecutablePortableTree() {
        for (int dimensions : new int[]{1, 2, 4, 6}) {
            double[][] x = rows(dimensions);
            var dictionary = SparseAdditiveSearch.fixedDictionary(x);
            assertFalse(dictionary.isEmpty());
            for (var column : dictionary) {
                var formula = assertInstanceOf(ScientificFormula.class, column.evaluate(), column.expression());
                var restored = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), dimensions);
                var evaluators = new ArrayList<ToDoubleFunction<double[]>>();
                evaluators.add(restored);
                if (formula.boundedOperationCount() > 0) {
                    var plan = ScientificEvaluationPlan.prepare(formula).orElseThrow();
                    evaluators.add(plan);
                    evaluators.add(plan.newEvaluator());
                } else {
                    assertTrue(ScientificEvaluationPlan.prepare(formula).isEmpty());
                }
                for (int i = 0; i < x.length; i++) {
                    for (var evaluator : evaluators) {
                        assertEquals(Double.doubleToLongBits(column.values()[i]), Double.doubleToLongBits(evaluator.applyAsDouble(x[i])),
                                column.expression());
                    }
                }
                for (double value : new double[]{0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE,
                        Double.MAX_VALUE, -Double.MAX_VALUE, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN}) {
                    double[] point = new double[dimensions];
                    Arrays.fill(point, value);
                    long expected = Double.doubleToLongBits(formula.applyAsDouble(point));
                    for (var evaluator : evaluators) {
                        assertEquals(expected, Double.doubleToLongBits(evaluator.applyAsDouble(point)), column.expression());
                    }
                }
            }
        }
    }

    @Test void sparseFitsAndLearnedHarmonicsRetainPortablePredictorsAndParameterCounts() {
        double[][] x = rows(2);
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = .3 + 1.7 * Math.atan(x[i][0]) - .4 * Math.signum(x[i][1]);
        var models = SparseAdditiveSearch.fit(x, y);
        assertFalse(models.isEmpty());
        for (var model : models) {
            var formula = model.archiveFormula().orElseThrow();
            var restored = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 2);
            var prepared = ScientificEvaluationPlan.prepare(formula).orElseThrow();
            for (double[] point : new double[][]{{-5, -2}, {0, 0}, {3, 5}}) {
                assertEquals(Double.doubleToLongBits(model.predict(point)), Double.doubleToLongBits(restored.applyAsDouble(point)));
                assertEquals(Double.doubleToLongBits(model.predict(point)), Double.doubleToLongBits(prepared.applyAsDouble(point)));
            }
        }
        for (int i = 0; i < y.length; i++) y[i] = .3 - 2.8 * x[i][0] + 3.7 * Math.sin(2.381 * x[i][1] - .47);
        var ranked = ScientificEquationSearch.discover(x, y).ranked().stream()
                .filter(row -> row.model().family().equals("sparse_additive")).toList();
        var best = ranked.getFirst().model();
        assertEquals(5, best.fittedParameterCount());
        assertTrue(best.archiveFormula().orElseThrow().portableTree().isPresent());
        assertEquals(.3 - 2.8 * 4 + 3.7 * Math.sin(2.381 * 7 - .47), best.predict(new double[]{4, 7}), 2e-6);
    }

    @Test void fittingOnlyProvidersCanReceiveExistingAtanAndSignModelsAsSeeds() {
        double[][] x = rows(1);
        double[] y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = .2 + 1.1 * Math.atan(x[i][0]) - .8 * Math.signum(x[i][0]);
        var contexts = new ArrayList<EquationCandidateContext>();
        EquationCandidateProvider observer = new EquationCandidateProvider() {
            @Override public String id() { return "portable_seed_observer"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                contexts.add(context);
                return List.of();
            }
        };
        var budget = new EquationCandidateBudget(1, 511, 32, 32, 1, 1_000, 128, 1, 735);
        ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), List.of(observer), budget);
        assertEquals(1, contexts.size());
        var seeds = contexts.getFirst().seeds().stream().map(ScientificFormula::expression).toList();
        assertTrue(seeds.stream().anyMatch(expression -> expression.contains("atan(")), seeds.toString());
        assertTrue(seeds.stream().anyMatch(expression -> expression.contains("sign(")), seeds.toString());
        assertTrue(contexts.getFirst().observationCount() < x.length);
    }

    private static double[][] rows(int columns) {
        var random = new SplittableRandom(81731L + columns);
        var x = new double[240][columns];
        for (var row : x) for (int j = 0; j < columns; j++) row[j] = random.nextDouble(-3, 3);
        return x;
    }
}
