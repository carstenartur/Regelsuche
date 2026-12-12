package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class LogIntegralEquationCandidatesTest {
    private static final EquationCandidateBudget BUDGET =
            new EquationCandidateBudget(128, 95, 16, 20, 16, 2_000_000, 32, 1, 139);

    @Test void signedExponentialGraphsUseNaturalLogAndRetainTheMeasuredProviderIdentity() {
        for (double sign : new double[]{-1, 1}) {
            var context = context(57, -.8, 1.2, x -> sign * 2.7 * Math.exp(.65 * x * x), List.of(input(0)));
            var provider = new LogIntegralEquationCandidates(oneStructure());
            assertTrue(provider.lastResult().isEmpty());
            assertEquals("scalar_integral_logarithmic_integral_1", provider.id());
            var result = provider.search(context);
            var candidate = result.candidates().getFirst();
            assertTrue(candidate.fittingNmse() < 1e-25);
            assertEquals(sign * 2.7 * Math.exp(.65 * 1.7 * 1.7), candidate.formula().applyAsDouble(new double[]{1.7}), 2e-11);
            assertEquals(1.3 * .4, candidate.integrand().applyAsDouble(new double[]{.4}), 1e-12);
            assertEquals(result, provider.lastResult().orElseThrow());
            assertTrue(result.diagnostics().linearSystems() > 0);
            assertTrue(result.diagnostics().primitiveNodeVisits() > 0);
        }
    }

    @Test void exactlyConstantLogAndOriginalResponsesKeepFiniteScaledErrorsDespiteQrRounding() {
        for (int count : new int[]{12, 13}) for (double value : new double[]{5.25, -5.25, 1, -1}) {
            var data = context(count, -1, 1, x -> value, List.of(input(0)));
            var result = new LogIntegralEquationCandidates(oneStructure()).search(data);
            assertFalse(result.candidates().isEmpty(), "rows " + count + " target " + value);
            var candidate = result.candidates().getFirst();
            assertTrue(candidate.screeningNmse() < 1e-24);
            assertTrue(candidate.fittingNmse() < 1e-24);
            for (var row : data.measurements()) assertEquals(value, candidate.formula().applyAsDouble(row), 2e-12);
        }
    }

    @Test void boundedGrammarAndLinearClosureRecoverMixedLogIntegrandsWithoutUserTemplates() {
        var data = context(73, -.8, 1.4, x -> 3 * Math.exp(-1.5 * x + .8 * x * x), List.of());
        var result = new LogIntegralEquationCandidates().search(data);
        assertTrue(result.candidates().stream().anyMatch(c -> c.fittingNmse() < 1e-24));
        assertTrue(result.diagnostics().unsupportedPrimitives() > 0);
        assertTrue(result.diagnostics().structuresAttempted() <= LogIntegralEquationCandidates.Limits.standard().maxStructures());
        assertTrue(result.diagnostics().evaluations() <= BUDGET.maxEvaluations());
    }

    @Test void eightPortableAffineSeedsDoNotDisplaceCanonicalMixedLogIntegrands() {
        var seeds = new ArrayList<ScientificFormula>();
        seeds.add(literal(2));
        for (int i = 0; i < 7; i++) seeds.add(ScientificFormula.horner(input(0), new double[]{2 + i, 1.5 + i}));
        DoubleUnaryOperator source = x -> Math.exp(.11 * x * x * x - .27 * x);
        var result = new LogIntegralEquationCandidates().search(context(73, .4, 2.4, source, seeds));
        var candidate = result.candidates().stream().filter(c -> c.fittingNmse() < 1e-24).findFirst().orElseThrow();
        for (double point : new double[]{.2, .91, 2.67, 3.2}) {
            assertEquals(source.applyAsDouble(point), candidate.formula().applyAsDouble(new double[]{point}), 1e-6);
        }
        var limits = LogIntegralEquationCandidates.Limits.standard();
        assertTrue(result.diagnostics().structuresAttempted() <= limits.maxStructures());
        assertTrue(result.diagnostics().preprocessingWork() <= limits.maxPreprocessingWork());
        assertTrue(result.diagnostics().primitiveNodeVisits() <= limits.maxPrimitiveWork());
        assertTrue(result.diagnostics().evaluations() <= limits.maxEvaluations());
        assertTrue(result.diagnostics().linearAlgebraWork() <= limits.maxLinearAlgebraWork());
    }

    @Test void optionalSeedPairsUseOnlyRemainingCountedStructureWork() {
        var seeds = List.of(literal(.3).multiply(input(0)).cos(), literal(.7).multiply(input(0)).sin());
        var data = context(31, -3, 3, x -> Math.exp(.7 * Math.sin(.3 * x) + .4 * Math.cos(.7 * x)), seeds);
        var limits = LogIntegralEquationCandidates.Limits.standard();
        // Two seed singletons, twenty canonical singletons and all 66 canonical prefix pairs.
        var before = new LogIntegralEquationCandidates(new LogIntegralEquationCandidates.Limits(512, 88, 8,
                limits.maxPreprocessingWork(), limits.maxPrimitiveWork(), limits.maxEvaluations(),
                limits.maxLinearAlgebraWork())).search(data);
        var after = new LogIntegralEquationCandidates(new LogIntegralEquationCandidates.Limits(512, 89, 8,
                limits.maxPreprocessingWork(), limits.maxPrimitiveWork(), limits.maxEvaluations(),
                limits.maxLinearAlgebraWork())).search(data);
        assertEquals(88, before.diagnostics().structuresAttempted());
        assertEquals(89, after.diagnostics().structuresAttempted());
        assertEquals(LogIntegralEquationCandidates.Termination.STRUCTURE_LIMIT, before.diagnostics().termination());
        assertEquals(LogIntegralEquationCandidates.Termination.STRUCTURE_LIMIT, after.diagnostics().termination());
        assertFalse(before.candidates().stream().anyMatch(c -> c.fittingNmse() < 1e-24));
        assertTrue(after.candidates().stream().anyMatch(c -> c.fittingNmse() < 1e-24));
    }

    @Test void canonicalSeedDuplicatesDoNotRepeatCompletedCanonicalPairs() {
        var limits = LogIntegralEquationCandidates.Limits.standard();
        var allowance = new LogIntegralEquationCandidates.Limits(512, 128, 8,
                limits.maxPreprocessingWork(), limits.maxPrimitiveWork(), limits.maxEvaluations(),
                limits.maxLinearAlgebraWork());
        for (var seeds : List.of(List.<ScientificFormula>of(), List.of(literal(1), input(0), input(0)))) {
            var result = new LogIntegralEquationCandidates(allowance).search(
                    context(31, -.7, 1.6, x -> Math.exp(.4 * x * x), seeds));
            assertEquals(86, result.diagnostics().structuresAttempted());
            assertEquals(LogIntegralEquationCandidates.Termination.COMPLETED, result.diagnostics().termination());
        }
    }

    @Test void commonFitterRefinesThePortableGraphAgainstOriginalSignedObservations() {
        for (double sign : new double[]{-1, 1}) {
            var data = context(67, -.6, 1.4,
                    x -> sign * (2.1 * Math.exp(.47 * x * x) + .0002 * Math.sin(37 * x)), List.of(input(0)));
            var candidate = new LogIntegralEquationCandidates(oneStructure()).search(data).candidates().getFirst();
            var refit = ScientificFormulaFit.fit(candidate.formula(), data.measurements(), data.targets(), BUDGET);
            assertTrue(refit.model().isPresent());
            assertTrue(refit.fittingNmse() < 1e-7);
            assertEquals(sign * 2.1 * Math.exp(.47 * 1.7 * 1.7),
                    refit.model().orElseThrow().predict(new double[]{1.7}), .01);
        }
    }

    @Test void signChangesAndEitherZeroSignAreRejectedBeforeNumericalFitting() {
        var provider = new LogIntegralEquationCandidates();
        for (var data : List.of(context(20, -1, 1, x -> x, List.of()),
                context(21, 0, 1, x -> x, List.of()), context(21, 0, 1, x -> -x, List.of()))) {
            var result = provider.search(data);
            assertEquals(LogIntegralEquationCandidates.Termination.NONFINITE_LOG_DOMAIN, result.diagnostics().termination());
            assertTrue(result.candidates().isEmpty());
            assertEquals(0, result.diagnostics().primitiveCalls());
            assertEquals(0, result.diagnostics().evaluations());
        }
    }

    @Test void connectedDomainRejectsHiddenPolesAndUnsupportedPrimitivesButKeepsNegativeBranches() {
        var crossing = context(40, -1, 1, x -> Math.exp(x * x), List.of(literal(1).divide(input(0))));
        var result = new LogIntegralEquationCandidates(oneStructure()).search(crossing);
        assertTrue(result.candidates().isEmpty());
        assertEquals(1, result.diagnostics().domainRejections());
        var unsupported = context(31, .2, 1.3, x -> Math.exp(Math.tanh(x)), List.of(input(0).tanh()));
        var rejected = new LogIntegralEquationCandidates(oneStructure()).search(unsupported);
        assertTrue(rejected.candidates().isEmpty());
        assertEquals(1, rejected.diagnostics().unsupportedPrimitives());
        var negativeBranch = context(41, -2, -.3, x -> 2.2 * Math.pow(-x, .7), List.of(literal(1).divide(input(0))));
        var valid = new LogIntegralEquationCandidates(oneStructure()).search(negativeBranch);
        assertTrue(valid.candidates().getFirst().fittingNmse() < 1e-25);
        assertEquals(.7 / -.6, valid.candidates().getFirst().integrand().applyAsDouble(new double[]{-.6}), 2e-12);
    }

    @Test void invalidGraphShapesCannotMixCoordinatesOrRepeatedAbscissae() {
        double[] y = {1, 2, 4, 9, 16, 25};
        for (double[][] x : new double[][][]{
                {{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}},
                {{0}, {1}, {1}, {3}, {4}, {5}},
                {{-Double.MAX_VALUE}, {-1}, {0}, {1}, {2}, {Double.MAX_VALUE}}}) {
            assertEquals(LogIntegralEquationCandidates.Termination.INVALID_GRAPH,
                    new LogIntegralEquationCandidates().search(new EquationCandidateContext(x, y, List.of(), BUDGET))
                            .diagnostics().termination());
        }
        assertEquals(LogIntegralEquationCandidates.Termination.INVALID_GRAPH,
                new LogIntegralEquationCandidates().search(context(5, 0, 1, Math::exp, List.of())).diagnostics().termination());
    }

    @Test void allNumericalWorkCapsStopAtTheirOwnBoundary() {
        var data = context(51, -.7, 1.6, x -> Math.exp(Math.sin(x)), List.of(input(0).sin()));
        assertLimit(data, limits(1, 20_000, 2_000_000, 2_000_000), LogIntegralEquationCandidates.Termination.PREPROCESSING_LIMIT);
        assertLimit(data, limits(300_000, 1, 2_000_000, 2_000_000), LogIntegralEquationCandidates.Termination.PRIMITIVE_LIMIT);
        assertLimit(data, limits(300_000, 20_000, 2, 2_000_000), LogIntegralEquationCandidates.Termination.EVALUATION_LIMIT);
        assertLimit(data, limits(300_000, 20_000, 2_000_000, 1), LogIntegralEquationCandidates.Termination.LINEAR_ALGEBRA_LIMIT);
    }

    @Test void rowStructureProposalAndOuterAllowancesAreEnforced() {
        var data = context(31, -.7, 1.6, x -> 2 * Math.exp(.4 * x + .3 * x * x), List.of(input(0)));
        var rows = new LogIntegralEquationCandidates(new LogIntegralEquationCandidates.Limits(30, 64, 8,
                300_000, 20_000, 2_000_000, 2_000_000)).search(data);
        assertEquals(LogIntegralEquationCandidates.Termination.ROW_LIMIT, rows.diagnostics().termination());
        assertEquals(0, rows.diagnostics().preprocessingWork());
        var structures = new LogIntegralEquationCandidates(oneStructure()).search(data);
        assertEquals(LogIntegralEquationCandidates.Termination.STRUCTURE_LIMIT, structures.diagnostics().termination());
        assertEquals(1, structures.diagnostics().structuresAttempted());
        assertEquals(1, structures.candidates().size());
        var proposals = new LogIntegralEquationCandidates(new LogIntegralEquationCandidates.Limits(512, 64, 2,
                300_000, 20_000, 2_000_000, 2_000_000)).search(data);
        assertEquals(2, proposals.candidates().size());
        var candidateAllowance = new LogIntegralEquationCandidates().search(withBudget(data, BUDGET.allowance(1, 2_000_000)));
        assertEquals(1, candidateAllowance.diagnostics().structuresAttempted());
        assertEquals(1, candidateAllowance.candidates().size());
        var evaluationAllowance = new LogIntegralEquationCandidates().search(withBudget(data, BUDGET.allowance(128, 2)));
        assertEquals(LogIntegralEquationCandidates.Termination.EVALUATION_LIMIT, evaluationAllowance.diagnostics().termination());
        assertTrue(evaluationAllowance.diagnostics().evaluations() <= 2);
    }

    @Test void zeroAllowancesDisableWorkBeforePreprocessing() {
        var data = context(21, -.5, 1, Math::exp, List.of());
        for (var limits : List.of(new LogIntegralEquationCandidates.Limits(512, 0, 8, 300_000, 20_000, 2_000_000, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 0, 300_000, 20_000, 2_000_000, 2_000_000),
                limits(0, 20_000, 2_000_000, 2_000_000), limits(300_000, 0, 2_000_000, 2_000_000),
                limits(300_000, 20_000, 0, 2_000_000), limits(300_000, 20_000, 2_000_000, 0))) {
            assertLimit(data, limits, LogIntegralEquationCandidates.Termination.DISABLED);
            assertEquals(0, new LogIntegralEquationCandidates(limits).search(data).diagnostics().preprocessingWork());
        }
        for (var budget : List.of(BUDGET.allowance(0, 2_000_000), BUDGET.allowance(128, 0))) {
            var result = new LogIntegralEquationCandidates().search(withBudget(data, budget));
            assertEquals(LogIntegralEquationCandidates.Termination.DISABLED, result.diagnostics().termination());
            assertEquals(0, result.diagnostics().preprocessingWork());
        }
    }

    @Test void cancellationKeepsTheInterruptAndChargesNoUnstartedWork() {
        var data = context(21, -.5, 1, Math::exp, List.of());
        Thread.currentThread().interrupt();
        try {
            var result = new LogIntegralEquationCandidates().search(data);
            assertEquals(LogIntegralEquationCandidates.Termination.CANCELLED, result.diagnostics().termination());
            assertEquals(0, result.diagnostics().preprocessingWork());
            assertEquals(0, result.diagnostics().evaluations());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    @Test void laterEvaluationStopPreservesTheCompletedCandidateAndItsExactWork() {
        var data = context(31, -.7, 1.6, x -> 4 * Math.exp(.4 * x * x), List.of(input(0), input(0).sin()));
        var completed = new LogIntegralEquationCandidates(oneStructure()).search(data);
        assertEquals(1, completed.candidates().size());
        long firstCost = completed.diagnostics().evaluations();
        var limited = new LogIntegralEquationCandidates.Limits(512, 2, 2, 300_000, 20_000, firstCost, 2_000_000);
        var stopped = new LogIntegralEquationCandidates(limited).search(data);
        assertEquals(LogIntegralEquationCandidates.Termination.EVALUATION_LIMIT, stopped.diagnostics().termination());
        assertEquals(2, stopped.diagnostics().structuresAttempted());
        assertEquals(firstCost, stopped.diagnostics().evaluations());
        assertEquals(1, stopped.candidates().size());
        assertEquals(completed.proposals().getFirst().expression(), stopped.proposals().getFirst().expression());
        assertEquals(completed.candidates().getFirst().fittingNmse(), stopped.candidates().getFirst().fittingNmse());
    }

    @Test void fittingSnapshotAndResultsStayImmutableWhilePortableOutputsReplayExactly() {
        var data = context(47, -.6, 1.5, x -> 2 * Math.exp(.3 * x * x), List.of());
        double[][] x = data.measurements();
        double[] y = data.targets();
        for (int i = 0; i < x.length / 2; i++) {
            int j = x.length - 1 - i;
            double[] row = x[i]; x[i] = x[j]; x[j] = row;
            double value = y[i]; y[i] = y[j]; y[j] = value;
        }
        var shuffled = new EquationCandidateContext(x, y, data.seeds(), BUDGET);
        var provider = new LogIntegralEquationCandidates();
        var first = provider.search(shuffled);
        var second = provider.search(shuffled);
        assertEquals(first.diagnostics(), second.diagnostics());
        assertEquals(expressions(first), expressions(second));
        assertTrue(Arrays.deepEquals(x, shuffled.measurements()));
        assertArrayEquals(y, shuffled.targets());
        assertFalse(first.candidates().isEmpty());
        for (var formula : first.proposals()) {
            assertTrue(FormulaTreeOps.withinBounds(formula, 1, BUDGET));
            var replay = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 1);
            for (double coordinate : new double[]{-.7, .2, 1.8}) {
                assertEquals(formula.applyAsDouble(new double[]{coordinate}), replay.applyAsDouble(new double[]{coordinate}));
            }
        }
        assertThrows(UnsupportedOperationException.class, () -> first.candidates().clear());
        assertThrows(UnsupportedOperationException.class, () -> first.proposals().clear());
    }

    @Test void changingBothHoldoutLabelSetsLeavesFittingOnlyProposalsAndCountersUnchanged() {
        var data = context(51, -.7, 1.6, x -> 2 * Math.exp(.6 * x * x), List.of());
        double[][] x = data.measurements();
        double[] y = data.targets(), changed = y.clone();
        var folds = ValidationDesign.split(x);
        for (int fold = 1; fold < folds.length; fold++) for (int row : folds[fold]) changed[row] += 20 + row;
        var provider = new LogIntegralEquationCandidates();
        ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), List.of(provider), BUDGET);
        var first = provider.lastResult().orElseThrow();
        ScientificEquationSearch.discoverWithOptions(x, changed, EquationSearchOptions.standard(), List.of(provider), BUDGET);
        var second = provider.lastResult().orElseThrow();
        assertEquals(folds[0].length, first.diagnostics().observationCount());
        assertEquals(first.diagnostics(), second.diagnostics());
        assertEquals(expressions(first), expressions(second));
    }

    @Test void explicitGroupedObservationsAreRejectedBeforeTheSingleSeriesProviderRuns() {
        var data = context(33, -.7, 1.6, Math::exp, List.of());
        long[] groups = new long[data.observationCount()];
        for (int i = 0; i < groups.length; i++) groups[i] = i / 11;
        var provider = new LogIntegralEquationCandidates();
        assertTrue(provider.requiresSingleSeries());
        assertThrows(IllegalArgumentException.class, () -> ScientificEquationSearch.discoverWithOptions(
                data.measurements(), data.targets(), groups, EquationSearchOptions.standard(), List.of(provider), BUDGET));
        assertTrue(provider.lastResult().isEmpty());
    }

    private static void assertLimit(EquationCandidateContext context, LogIntegralEquationCandidates.Limits limits,
                                    LogIntegralEquationCandidates.Termination expected) {
        var result = new LogIntegralEquationCandidates(limits).search(context);
        var work = result.diagnostics();
        assertEquals(expected, work.termination());
        assertTrue(work.preprocessingWork() <= limits.maxPreprocessingWork());
        assertTrue(work.primitiveNodeVisits() <= limits.maxPrimitiveWork());
        assertTrue(work.evaluations() <= limits.maxEvaluations());
        assertTrue(work.linearAlgebraWork() <= limits.maxLinearAlgebraWork());
    }

    private static List<String> expressions(LogIntegralEquationCandidates.Result result) {
        return result.proposals().stream().map(ScientificFormula::expression).toList();
    }

    private static LogIntegralEquationCandidates.Limits oneStructure() {
        return new LogIntegralEquationCandidates.Limits(512, 1, 1, 300_000, 20_000, 2_000_000, 2_000_000);
    }

    private static LogIntegralEquationCandidates.Limits limits(long preprocessing, int primitives, long evaluations, long linearWork) {
        return new LogIntegralEquationCandidates.Limits(512, 64, 8, preprocessing, primitives, evaluations, linearWork);
    }

    private static EquationCandidateContext withBudget(EquationCandidateContext context, EquationCandidateBudget budget) {
        return new EquationCandidateContext(context.measurements(), context.targets(), context.seeds(), budget);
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
