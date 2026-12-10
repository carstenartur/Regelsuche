package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class ScalarIntegralSearchTest {
    private static final EquationCandidateBudget BUDGET =
            new EquationCandidateBudget(128, 95, 16, 20, 16, 2_000_000, 32, 1, 139);

    @Test void directFirstOrderRestoresConstantAndRecoversIntegratedLaws() {
        var context = context(53, -1.5, 1.7, x -> 4.25 + 1.8 * x * x, List.of(input(0)));
        var provider = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1, oneStructure());
        var result = provider.search(context);
        var candidate = result.candidates().getFirst();
        assertTrue(candidate.fittingNmse() < 1e-26);
        assertEquals(4.25 + 1.8 * 4, candidate.formula().applyAsDouble(new double[]{2}), 2e-12);
        assertEquals(3.6 * .7, candidate.integrand().applyAsDouble(new double[]{.7}), 2e-12);
        assertTrue(candidate.formula().portableTree().isPresent());
        assertEquals(result, provider.lastResult().orElseThrow());
        assertTrue(result.diagnostics().linearSystems() > 0);
        assertTrue(result.diagnostics().primitiveNodeVisits() > 0);
    }

    @Test void directSecondOrderRestoresBothAffineFreedoms() {
        var context = context(61, -.9, 2.1, x -> -7.5 + 2.3 * x + 1.7 * Math.sin(x), List.of(input(0).sin()));
        var result = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 2, oneStructure()).search(context);
        var candidate = result.candidates().getFirst();
        for (double x : new double[]{-1.6, .2, 2.8}) {
            assertEquals(-7.5 + 2.3 * x + 1.7 * Math.sin(x), candidate.formula().applyAsDouble(new double[]{x}), 2e-11);
            assertEquals(-1.7 * Math.sin(x), candidate.integrand().applyAsDouble(new double[]{x}), 2e-11);
        }
        var refit = ScientificFormulaFit.fit(candidate.formula(), context.measurements(), context.targets(), BUDGET);
        assertTrue(refit.model().isPresent());
        assertTrue(refit.fittingNmse() < 1e-24);
    }

    @Test void constantGraphsRemainUsableAcrossModesOrdersAndRowCountsDespiteQrRounding() {
        for (var mode : ScalarIntegralSearch.Mode.values()) for (int order = 1; order <= 2; order++) {
            if (mode == ScalarIntegralSearch.Mode.LOGARITHMIC_INTEGRAL && order == 2) continue;
            for (int count : new int[]{12, 13}) for (double value : new double[]{5.25, -5.25, 0, 1}) {
                if (mode == ScalarIntegralSearch.Mode.LOGARITHMIC_INTEGRAL && value == 0) continue;
                double[][] x = new double[count][1];
                double[] y = new double[count];
                for (int i = 0; i < count; i++) { x[i][0] = -1 + 2.0 * i / (count - 1); y[i] = value; }
                var context = new EquationCandidateContext(x, y, List.of(input(0)), BUDGET);
                var result = new ScalarIntegralSearch(mode, order, oneStructure()).search(context);
                assertFalse(result.candidates().isEmpty(), mode + " order " + order + " rows " + count + " target " + value);
                var candidate = result.candidates().getFirst();
                assertTrue(candidate.screeningNmse() < 1e-24);
                assertTrue(candidate.fittingNmse() < 1e-24);
                for (var row : x) assertEquals(value, candidate.formula().applyAsDouble(row), 2e-12);
            }
        }
    }

    @Test void grammarAndLinearClosureDiscoverMixedIntegrandsWithoutUserTemplates() {
        var context = context(73, -.8, 1.4, x -> 3 - 1.5 * x + .8 * x * x, List.of());
        var result = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1).search(context);
        assertTrue(result.candidates().stream().anyMatch(c -> c.fittingNmse() < 1e-24));
        assertTrue(result.diagnostics().unsupportedPrimitives() > 0);
        assertTrue(result.diagnostics().structuresAttempted() <= ScalarIntegralSearch.Limits.standard().maxStructures());
        assertTrue(result.diagnostics().evaluations() <= 2_000_000);
    }

    @Test void weakFirstOrderBalancesHandleIrregularNoisyObservationsAndCommonOriginalRefit() {
        var context = context(101, -.7, 2.2, x -> 5 + 2.4 * x * x + .002 * Math.sin(61 * x), List.of(input(0)));
        var result = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.WEAK, 1, oneStructure()).search(context);
        var candidate = result.candidates().getFirst();
        assertTrue(candidate.screeningNmse() < 1e-3);
        var refit = ScientificFormulaFit.fit(candidate.formula(), context.measurements(), context.targets(), BUDGET);
        assertTrue(refit.model().isPresent());
        assertTrue(refit.fittingNmse() < 1e-6);
        assertEquals(5 + 2.4 * 2.5 * 2.5, refit.model().orElseThrow().predict(new double[]{2.5}), .003);
        assertTrue(result.diagnostics().weakRows() > 0);
    }

    @Test void weakSecondOrderPreservesAffineBoundaryFreedomUnderNoise() {
        var context = context(111, -1.2, 1.7,
                x -> 8 - 1.4 * x + 3.2 * Math.cos(x) + .0005 * Math.sin(79 * x), List.of(input(0).cos()));
        var provider = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.WEAK, 2, oneStructure());
        var result = provider.search(context);
        var candidate = result.candidates().getFirst();
        var refit = ScientificFormulaFit.fit(candidate.formula(), context.measurements(), context.targets(), BUDGET);
        assertTrue(refit.model().isPresent());
        assertTrue(refit.fittingNmse() < 2e-7);
        assertEquals(8 - 1.4 * 2 + 3.2 * Math.cos(2), refit.model().orElseThrow().predict(new double[]{2}), .004);
        double[] translated = context.targets();
        double[][] measurements = context.measurements();
        for (int i = 0; i < translated.length; i++) translated[i] += -11 + .7 * measurements[i][0];
        var changed = provider.search(new EquationCandidateContext(measurements, translated, context.seeds(), BUDGET));
        assertEquals(candidate.screeningNmse(), changed.candidates().getFirst().screeningNmse(), 5e-14);
    }

    @Test void shortWeakGraphsKeepEnoughDistinctWindowsForIdentifiableBalances() {
        var first = context(9, -.6, 1.2, x -> 4 + 2 * x, List.of(literal(1)));
        var second = context(9, -.6, 1.2, x -> 4 - 2 * x + 3 * x * x, List.of(literal(1)));
        var one = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.WEAK, 1, oneStructure()).search(first);
        var two = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.WEAK, 2, oneStructure()).search(second);
        assertTrue(one.candidates().getFirst().fittingNmse() < 1e-25);
        assertTrue(two.candidates().getFirst().fittingNmse() < 1e-25);
        assertTrue(one.diagnostics().weakRows() >= 3);
        assertTrue(two.diagnostics().weakRows() >= 3);
    }

    @Test void logarithmicIntegralWorksForEitherSignAndUsesNaturalLog() {
        for (double sign : new double[]{-1, 1}) {
            var context = context(57, -.8, 1.2, x -> sign * 2.7 * Math.exp(.65 * x * x), List.of(input(0)));
            var result = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.LOGARITHMIC_INTEGRAL, 1, oneStructure()).search(context);
            var candidate = result.candidates().getFirst();
            assertTrue(candidate.fittingNmse() < 1e-25);
            assertEquals(sign * 2.7 * Math.exp(.65 * 1.7 * 1.7), candidate.formula().applyAsDouble(new double[]{1.7}), 2e-11);
            assertEquals(1.3 * .4, candidate.integrand().applyAsDouble(new double[]{.4}), 1e-12);
        }
    }

    @Test void logarithmicSignCrossingsZerosAndSecondOrderAreExplicitlyUnsupported() {
        var provider = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.LOGARITHMIC_INTEGRAL, 1);
        var changing = context(21, -1, 1, x -> x, List.of());
        assertEquals(ScalarIntegralSearch.Termination.NONFINITE_LOG_DOMAIN, provider.search(changing).diagnostics().termination());
        var zero = context(21, 0, 1, x -> x, List.of());
        assertEquals(ScalarIntegralSearch.Termination.NONFINITE_LOG_DOMAIN, provider.search(zero).diagnostics().termination());
        var second = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.LOGARITHMIC_INTEGRAL, 2).search(zero);
        assertEquals(ScalarIntegralSearch.Termination.UNSUPPORTED_MODE, second.diagnostics().termination());
        assertEquals(0, second.diagnostics().evaluations());
    }

    @Test void poleBetweenSamplesAndUnsupportedPrimitiveNeverBecomePortableProposals() {
        var crossing = context(40, -1, 1, x -> x * x, List.of(literal(1).divide(input(0))));
        var result = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1, oneStructure()).search(crossing);
        assertTrue(result.candidates().isEmpty());
        assertEquals(1, result.diagnostics().domainRejections());
        var unsupported = context(31, .2, 1.3, Math::tanh, List.of(input(0).tanh()));
        var rejected = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1, oneStructure()).search(unsupported);
        assertTrue(rejected.candidates().isEmpty());
        assertEquals(1, rejected.diagnostics().unsupportedPrimitives());
        var negativeBranch = context(41, -2, -.3, x -> 5 + 2 * Math.log(-x), List.of(literal(1).divide(input(0))));
        var valid = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1, oneStructure()).search(negativeBranch);
        assertTrue(valid.candidates().getFirst().fittingNmse() < 1e-25);
    }

    @Test void unusableGraphContractsAreRejectedWithoutImplicitTrajectoryOrStateMixing() {
        double[][] x = {{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}};
        double[] y = {0, 1, 4, 9, 16, 25};
        var provider = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1);
        assertEquals(ScalarIntegralSearch.Termination.INVALID_GRAPH,
                provider.search(new EquationCandidateContext(x, y, List.of(), BUDGET)).diagnostics().termination());
        x = new double[][]{{0}, {1}, {1}, {3}, {4}, {5}};
        assertEquals(ScalarIntegralSearch.Termination.INVALID_GRAPH,
                provider.search(new EquationCandidateContext(x, y, List.of(), BUDGET)).diagnostics().termination());
    }

    @Test void independentInnerBudgetsAndCancellationBoundEveryNumericalStage() {
        var context = context(51, -.7, 1.6, Math::sin, List.of(input(0).sin()));
        assertLimit(context, limits(1, 20_000, 2_000_000, 2_000_000), ScalarIntegralSearch.Termination.PREPROCESSING_LIMIT);
        assertLimit(context, limits(300_000, 1, 2_000_000, 2_000_000), ScalarIntegralSearch.Termination.PRIMITIVE_LIMIT);
        assertLimit(context, limits(300_000, 20_000, 2, 2_000_000), ScalarIntegralSearch.Termination.EVALUATION_LIMIT);
        assertLimit(context, limits(300_000, 20_000, 2_000_000, 1), ScalarIntegralSearch.Termination.LINEAR_ALGEBRA_LIMIT);
        var disabled = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1,
                limits(300_000, 20_000, 0, 2_000_000)).search(context);
        assertEquals(ScalarIntegralSearch.Termination.DISABLED, disabled.diagnostics().termination());
        assertEquals(0, disabled.diagnostics().preprocessingWork());
        Thread.currentThread().interrupt();
        try {
            var cancelled = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1).search(context);
            assertEquals(ScalarIntegralSearch.Termination.CANCELLED, cancelled.diagnostics().termination());
            assertEquals(0, cancelled.diagnostics().evaluations());
        } finally { Thread.interrupted(); }
    }

    @Test void laterEvaluationStopPreservesTheCompletedCandidateAndReportsItsWork() {
        var context = context(31, -.7, 1.6, x -> 4 + 2 * x * x, List.of(input(0), input(0).sin()));
        var completed = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1, oneStructure()).search(context);
        assertEquals(1, completed.candidates().size());
        long firstCost = completed.diagnostics().evaluations();
        var limited = new ScalarIntegralSearch.Limits(512, 2, 2, 24, 21, 300_000, 20_000,
                firstCost, 2_000_000);
        var stopped = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1, limited).search(context);
        assertEquals(ScalarIntegralSearch.Termination.EVALUATION_LIMIT, stopped.diagnostics().termination());
        assertEquals(2, stopped.diagnostics().structuresAttempted());
        assertEquals(firstCost, stopped.diagnostics().evaluations());
        assertEquals(1, stopped.candidates().size());
        assertEquals(completed.proposals().getFirst().expression(), stopped.proposals().getFirst().expression());
        assertEquals(completed.candidates().getFirst().fittingNmse(), stopped.candidates().getFirst().fittingNmse());
    }

    @Test void deterministicFittingSnapshotRemainsImmutableAndOutputBoundsArePortable() {
        var context = context(47, -.6, 1.5, x -> 2 + Math.exp(x), List.of());
        double[][] beforeX = context.measurements();
        double[] beforeY = context.targets();
        var provider = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1);
        var first = provider.search(context);
        var second = provider.search(context);
        assertEquals(first.diagnostics(), second.diagnostics());
        assertEquals(first.proposals().stream().map(ScientificFormula::expression).toList(),
                second.proposals().stream().map(ScientificFormula::expression).toList());
        assertTrue(Arrays.deepEquals(beforeX, context.measurements()));
        assertArrayEquals(beforeY, context.targets());
        assertFalse(first.candidates().isEmpty());
        for (var formula : first.proposals()) assertTrue(FormulaTreeOps.withinBounds(formula, 1, BUDGET));
        assertThrows(UnsupportedOperationException.class, () -> first.candidates().clear());
    }

    @Test void changingHoldoutLabelsLeavesActualIntegralProviderInputsAndWorkUnchanged() {
        var data = context(51, -.7, 1.6, x -> 2 + .6 * x * x, List.of());
        double[][] x = data.measurements();
        double[] y = data.targets(), changed = y.clone();
        var folds = ValidationDesign.split(x);
        for (int fold = 1; fold < folds.length; fold++) for (int row : folds[fold]) changed[row] += 20 + row;
        var provider = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1);
        ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), List.of(provider), BUDGET);
        var first = provider.lastResult().orElseThrow();
        ScientificEquationSearch.discoverWithOptions(x, changed, EquationSearchOptions.standard(), List.of(provider), BUDGET);
        var second = provider.lastResult().orElseThrow();
        assertEquals(folds[0].length, first.diagnostics().observationCount());
        assertEquals(first.diagnostics(), second.diagnostics());
        assertEquals(first.proposals().stream().map(ScientificFormula::expression).toList(),
                second.proposals().stream().map(ScientificFormula::expression).toList());
    }

    private static void assertLimit(EquationCandidateContext context, ScalarIntegralSearch.Limits limits,
                                    ScalarIntegralSearch.Termination expected) {
        var result = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.DIRECT, 1, limits).search(context);
        var work = result.diagnostics();
        assertEquals(expected, work.termination());
        assertTrue(work.preprocessingWork() <= limits.maxPreprocessingWork());
        assertTrue(work.primitiveNodeVisits() <= limits.maxPrimitiveWork());
        assertTrue(work.evaluations() <= limits.maxEvaluations());
        assertTrue(work.linearAlgebraWork() <= limits.maxLinearAlgebraWork());
    }

    private static ScalarIntegralSearch.Limits oneStructure() {
        return new ScalarIntegralSearch.Limits(512, 1, 1, 24, 21, 300_000, 20_000, 2_000_000, 2_000_000);
    }

    private static ScalarIntegralSearch.Limits limits(long preprocessing, int primitives, long evaluations, long linearWork) {
        return new ScalarIntegralSearch.Limits(512, 64, 8, 24, 21, preprocessing, primitives, evaluations, linearWork);
    }

    private static EquationCandidateContext context(int n, double lower, double upper, DoubleUnaryOperator function,
                                                     List<ScientificFormula> seeds) {
        double[][] x = new double[n][1];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            double coordinate = i == 0 || i == n - 1 ? i / (double) (n - 1)
                    : (i + .17 * Math.sin(2.7 * i)) / (n - 1);
            x[i][0] = lower + (upper - lower) * coordinate;
            y[i] = function.applyAsDouble(x[i][0]);
        }
        return new EquationCandidateContext(x, y, seeds, BUDGET);
    }
}
