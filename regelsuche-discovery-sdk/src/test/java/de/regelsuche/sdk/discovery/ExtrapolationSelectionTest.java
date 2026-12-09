package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class ExtrapolationSelectionTest {
    @Test
    void checksEveryFeasibleProbeAndRetainsGrowingLawsWithinTheDeclaredDomain() {
        var root = candidate("sqrt(x0)", x -> Math.sqrt(x[0]));
        var linear = candidate("x0", x -> x[0]);
        var explosion = candidate("exp(x0)", x -> Math.exp(x[0]));
        var result = result(List.of(explosion, root, linear), root);

        assertEquals(root, result.selectForDomain(new double[][]{{0}, {4}}, 0, 2).orElseThrow());
        assertEquals(linear, result.selectForDomain(new double[][]{{-1}, {2}, {710}}, -1, 710).orElseThrow());
        assertTrue(result.selectForDomain(new double[][]{{-1}, {710}}, 1, 2).isEmpty());

        var exponential = result(List.of(explosion, linear), explosion);
        assertEquals(explosion, exponential.selectForDomain(new double[][]{{-1}, {2}}, 0, 8).orElseThrow());
        assertEquals(linear, exponential.selectForDomain(new double[][]{{-1}, {2}}, -1, 2).orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> result.selectForDomain(new double[][]{{}}, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> result.selectForDomain(new double[][]{{Double.NaN}}, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> result.selectForDomain(new double[][]{{1}}, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> result.selectForDomain(new double[][]{}, 0, 0));
    }

    @Test
    void inspectsAtMostThirtyTwoDistinctExpressionsIncludingThePreferredOne() {
        var ranked = new ArrayList<RankedEquation>();
        var duplicate = candidate("duplicate", x -> Double.NaN);
        for (int i = 0; i < 50; i++) ranked.add(duplicate);
        for (int i = 1; i < 31; i++) ranked.add(candidate("invalid" + i, x -> Double.NaN));
        var lastEligible = candidate("valid", x -> 0);
        ranked.add(lastEligible);
        double[][] probe = {{1}};
        assertEquals(lastEligible, result(ranked, duplicate).selectForDomain(probe, 0, 0).orElseThrow());
        ranked.add(ranked.size() - 1, candidate("invalid31", x -> Double.POSITIVE_INFINITY));
        assertTrue(result(ranked, duplicate).selectForDomain(probe, 0, 0).isEmpty());
    }

    @Test
    void sdkOptionUsesOnlyTrainingDataAndPreservesOrdinaryRanking() {
        double[][] x = new double[80][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = (i - 40) / 8.0;
            y[i] = 2 * x[i][0] + 3;
        }
        var standard = EquationSearchOptions.standard();
        var reference = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, standard);
        var screened = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, standard.withExtrapolationSelection());
        assertTrue(reference.extrapolationPrediction().isEmpty());
        assertEquals(reference.ranked().stream().map(r -> r.model().expression()).toList(),
                screened.ranked().stream().map(r -> r.model().expression()).toList());
        assertEquals(reference.parsimonious().orElseThrow().model().expression(),
                screened.extrapolationPrediction().orElseThrow().model().expression());
        assertEquals(33, screened.extrapolationPrediction().orElseThrow().model().predict(new double[]{15}), 1e-8);
    }

    @Test
    void preservesLawsOnOneSidedInputsInTheSdkStressTest() {
        var laws = List.<java.util.function.DoubleUnaryOperator>of(Math::log, Math::sqrt, x -> 1 / x,
                x -> x * x, x -> Math.sin(1.7 * x), x -> Math.exp(2 * x));
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withExtrapolationSelection();
        for (var law : laws) {
            for (int seed : new int[]{41871, 99173}) {
                var random = new java.util.Random(seed);
                double[][] x = new double[64][1];
                double[] y = new double[x.length];
                for (int i = 0; i < x.length; i++) {
                    x[i][0] = 1 + 4 * random.nextDouble();
                    y[i] = law.applyAsDouble(x[i][0]);
                }
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
                var model = result.extrapolationPrediction().orElseThrow().model();
                for (int i = 0; i < 129; i++) {
                    double next = 5 + (i + 0.5) * 2 / 129;
                    double target = law.applyAsDouble(next);
                    assertEquals(target, model.predict(new double[]{next}), 1e-6 * Math.max(1, Math.abs(target)),
                            model.expression());
                }
            }
        }
    }

    private static RankedEquation candidate(String expression, ToDoubleFunction<double[]> evaluator) {
        return new RankedEquation(new EquationModel("control", expression, 1, evaluator), 0, 0, 0);
    }

    private static EquationSearchResult result(List<RankedEquation> ranked, RankedEquation preferred) {
        return new EquationSearchResult(1, 20, 10, 10, ranked, Optional.empty(), Optional.of(preferred));
    }
}
