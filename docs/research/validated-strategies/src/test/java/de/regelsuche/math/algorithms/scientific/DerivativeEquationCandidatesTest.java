package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class DerivativeEquationCandidatesTest {
    private static EquationCandidateBudget budget(long evaluations) {
        return new EquationCandidateBudget(40, 95, 16, 24, 12, evaluations, 16, 1, 6817);
    }
    private static DerivativeEquationCandidates provider(DerivativeEquationCandidates.Mode mode, long evaluations) {
        return new DerivativeEquationCandidates(new DerivativeEquationCandidates.Settings(mode, budget(evaluations),
                LocalPolynomialDerivatives.Limits.defaults(), ScientificAntiderivatives.Limits.defaults(), 16));
    }
    private static EquationCandidateContext context(DoubleUnaryOperator source) {
        var x = new double[41][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double point = -1.7 + 3.4 * i / (x.length - 1) + 0.008 * Math.sin(i);
            x[x.length - 1 - i][0] = point;
            y[x.length - 1 - i] = source.applyAsDouble(point);
        }
        return new EquationCandidateContext(x, y, List.of(), budget(300_000));
    }

    @Test void firstAndSecondModesReconstructOriginalGraphWithIntegrationFreedoms() {
        DoubleUnaryOperator source = x -> 4 - 1.25 * x + 0.5 * x * x * x;
        for (var mode : List.of(DerivativeEquationCandidates.Mode.FIRST, DerivativeEquationCandidates.Mode.SECOND)) {
            var provider = provider(mode, 300_000);
            var context = context(source);
            var proposals = provider.propose(context);
            assertFalse(proposals.isEmpty(), provider.lastDiagnostics().toString());
            assertTrue(bestExternalError(proposals, context, source) < 1e-14, mode.toString());
            var work = provider.lastDiagnostics();
            assertEquals(DerivativeEquationCandidates.Status.GENERATED, work.status());
            assertEquals(context.observationCount(), work.estimation().localFits());
            assertTrue(work.innerCandidates() > 0);
            assertTrue(work.innerFits() > 0 && work.innerFits() <= work.innerCandidates());
            assertTrue(work.innerEvaluations() > work.reconstructionEvaluations());
            assertEquals(work.innerEvaluations() - work.reconstructionEvaluations(),
                    work.searchDiagnostics().stages().stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum());
            assertTrue(work.innerEvaluations() <= 300_000);
            assertTrue(work.primitiveAttempts() <= 16);
            assertTrue(work.primitiveNodeVisits() > 0);
            assertEquals(proposals.size(), work.emittedCandidates());
            assertEquals(0, work.logTransforms());
            for (var formula : proposals) assertTrue(FormulaTreeOps.withinBounds(formula, 1, context.budget()));
        }
    }

    @Test void logarithmicModeRestoresAFreeAmplitudeOnNegativeSignConsistentData() {
        DoubleUnaryOperator source = x -> -2.3 * Math.exp(0.4 * x * x - 1.2 * x);
        var provider = provider(DerivativeEquationCandidates.Mode.LOGARITHMIC, 300_000);
        var context = context(source);
        var proposals = provider.propose(context);
        assertFalse(proposals.isEmpty(), provider.lastDiagnostics().toString());
        assertTrue(bestExternalError(proposals, context, source) < 1e-13);
        assertEquals(context.observationCount(), provider.lastDiagnostics().logTransforms());
    }

    @Test void zeroBudgetsPreventAllInnerPreprocessingAndSearch() {
        var context = context(x -> 2 + x * x);
        var innerDisabled = provider(DerivativeEquationCandidates.Mode.FIRST, 0);
        assertTrue(innerDisabled.propose(context).isEmpty());
        assertDisabled(innerDisabled.lastDiagnostics());
        var provider = provider(DerivativeEquationCandidates.Mode.LOGARITHMIC, 300_000);
        var outerDisabled = new EquationCandidateContext(context.measurements(), context.targets(), List.of(), budget(0));
        assertTrue(provider.propose(outerDisabled).isEmpty());
        assertDisabled(provider.lastDiagnostics());
    }

    @Test void invalidScalarGraphsAndLogarithmicDomainsAreRejectedBeforeSearch() {
        var logarithmic = provider(DerivativeEquationCandidates.Mode.LOGARITHMIC, 300_000);
        assertTrue(logarithmic.propose(context(x -> x)).isEmpty());
        assertEquals(DerivativeEquationCandidates.Status.INVALID_DATA, logarithmic.lastDiagnostics().status());
        assertEquals(0, logarithmic.lastDiagnostics().innerCandidates());
        assertTrue(logarithmic.propose(context(x -> 0)).isEmpty());
        assertEquals(DerivativeEquationCandidates.Status.INVALID_DATA, logarithmic.lastDiagnostics().status());
        var scalar = provider(DerivativeEquationCandidates.Mode.FIRST, 300_000);
        var context = context(x -> x * x);
        var x = context.measurements();
        x[0][0] = x[1][0];
        assertTrue(scalar.propose(new EquationCandidateContext(x, context.targets(), List.of(), context.budget())).isEmpty());
        assertEquals(DerivativeEquationCandidates.Status.ESTIMATION_FAILED, scalar.lastDiagnostics().status());
        assertEquals(0, scalar.lastDiagnostics().innerCandidates());
        var multivariate = new double[x.length][2];
        assertTrue(scalar.propose(new EquationCandidateContext(multivariate, context.targets(), List.of(), context.budget())).isEmpty());
        assertEquals(DerivativeEquationCandidates.Status.INVALID_DATA, scalar.lastDiagnostics().status());
    }

    private static void assertDisabled(DerivativeEquationCandidates.Diagnostics work) {
        assertEquals(DerivativeEquationCandidates.Status.DISABLED, work.status());
        assertEquals(0, work.estimation().validatedRows());
        assertEquals(0, work.logTransforms());
        assertEquals(0, work.innerCandidates());
        assertEquals(0, work.innerEvaluations());
        assertEquals(0, work.primitiveNodeVisits());
    }

    /** Numerical mechanism test: independent points never enter provider or common fitting. */
    private static double bestExternalError(List<ScientificFormula> proposals, EquationCandidateContext context,
                                           DoubleUnaryOperator source) {
        double best = Double.POSITIVE_INFINITY;
        for (var proposal : proposals) {
            var fit = ScientificFormulaFit.fit(proposal, context.measurements(), context.targets(), budget(300_000));
            if (fit.model().isEmpty()) continue;
            var formula = fit.model().orElseThrow().formula().orElseThrow();
            var portable = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 1);
            double error = 0;
            for (double x : new double[]{-2.1, -0.8, 0.2, 1.2, 2.2}) {
                double expected = source.applyAsDouble(x);
                double actual = portable.applyAsDouble(new double[]{x});
                error = Math.max(error, Math.pow((actual - expected) / Math.max(1, Math.abs(expected)), 2));
            }
            if (Double.isFinite(error)) best = Math.min(best, error);
        }
        return best;
    }
}
