package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates.Limits;
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates.Status;
import de.regelsuche.math.algorithms.scientific.BidirectionalResponsePath.Operation;
import de.regelsuche.math.algorithms.scientific.BidirectionalResponsePath.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class BidirectionalEquationCandidatesTest {
    @Test void meetsAfterInputMultiplicationAndTargetLogarithm() {
        var x = rows(96, 3, 812);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.exp(.3 + 1.4 * Math.sqrt(x[i][0] + x[i][1])) / x[i][2];
        var provider = new BidirectionalEquationCandidates();
        var proposals = provider.propose(context(x, y));
        assertFalse(proposals.isEmpty());
        double error = proposals.stream().mapToDouble(f -> independentError(f)).min().orElseThrow();
        assertTrue(error < 1e-10, () -> "missing reconstructed expression: " + error);
        assertTrue(provider.diagnostics().backwardTerms() > 1);
        assertTrue(provider.diagnostics().evaluationUnits() <= Limits.standard().maxEvaluations());
        for (var formula : proposals) assertTrue(FormulaTreeOps.withinBounds(formula, 3, EquationCandidateBudget.standard()));
    }

    @Test void fittingArchiveSeedParticipatesInTheForwardIndex() {
        var x = rows(64, 3, 921);
        var seed = ScientificFormula.input(0).sin().add(ScientificFormula.input(1).cos());
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.exp(.2 + .7 * seed.applyAsDouble(x[i])) / x[i][2];
        var provider = new BidirectionalEquationCandidates();
        var proposals = provider.propose(new EquationCandidateContext(x, y, List.of(seed), EquationCandidateBudget.standard()));
        assertTrue(proposals.stream().anyMatch(f -> error(f, x, y) < 1e-20));
    }

    @Test void targetPathsRetainSquareRootBranchesAndRejectUndefinedInverses() {
        var negative = new BidirectionalResponsePath(new double[]{-2, -3}, List.of());
        var square = negative.unarySteps().stream().filter(s -> s.operation() == Operation.SQUARE).findFirst().orElseThrow();
        assertEquals(-1, square.sign());
        var squared = negative.extend(square, ignored -> true);
        assertEquals(-2, squared.invert(ScientificFormula.literal(4)).applyAsDouble(new double[]{0}));
        var mixed = new BidirectionalResponsePath(new double[]{-2, 3}, List.of());
        assertFalse(mixed.unarySteps().stream().anyMatch(s -> s.operation() == Operation.SQUARE));
        assertEquals(null, negative.extend(new Step(Operation.LOG, null, null, 0), ignored -> true));
        assertEquals(null, mixed.extend(new Step(Operation.MULTIPLY, ScientificFormula.input(0), new double[]{0, 1}, 0), ignored -> true));
        var underflow = new BidirectionalResponsePath(new double[]{-1000, -900}, List.of());
        assertEquals(null, underflow.extend(new Step(Operation.EXP, null, null, 0), ignored -> true));
    }

    @Test void boundsCancellationAndInvalidConfigurationAreExplicit() {
        var x = rows(48, 3, 19);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = x[i][0] + x[i][1];
        var limited = new BidirectionalEquationCandidates(new Limits(32, 16, 16, 2, 10, 4, 7));
        limited.propose(context(x, y));
        assertEquals(Status.WORK_LIMIT, limited.diagnostics().status());
        assertTrue(limited.diagnostics().evaluationUnits() <= 7);
        var disabled = new BidirectionalEquationCandidates(new Limits(32, 16, 16, 2, 10, 0, 100));
        assertTrue(disabled.propose(context(x, y)).isEmpty());
        assertEquals(Status.DISABLED, disabled.diagnostics().status());
        assertEquals(0, disabled.diagnostics().evaluationUnits());
        var provider = new BidirectionalEquationCandidates();
        Thread.currentThread().interrupt();
        try {
            assertTrue(provider.propose(context(x, y)).isEmpty());
            assertEquals(Status.CANCELLED, provider.diagnostics().status());
            assertEquals(0, provider.diagnostics().evaluationUnits());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
        assertThrows(IllegalArgumentException.class, () -> new Limits(4, 10, 10, 2, 10, 1, 100));
        assertThrows(IllegalArgumentException.class, () -> new Limits(32, 10, 10, 5, 10, 1, 100));
        assertTrue(provider.propose(context(new double[][]{{1}, {2}}, new double[]{1, 2})).isEmpty());
        assertEquals(Status.INSUFFICIENT_DATA, provider.diagnostics().status());
    }

    @Test void deterministicPortableProposalsDoNotRetainCallerArraysOrPriorCalls() {
        var x = rows(48, 3, 123);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.log(.3 + 1.2 * x[i][0]) / x[i][1];
        var context = context(x, y);
        var provider = new BidirectionalEquationCandidates();
        var first = provider.propose(context);
        var diagnostics = provider.diagnostics();
        x[0][0] = 900;
        y[0] = -800;
        assertEquals(first.stream().map(ScientificFormula::expression).toList(),
                provider.propose(context).stream().map(ScientificFormula::expression).toList());
        assertEquals(diagnostics, provider.diagnostics());
        assertThrows(UnsupportedOperationException.class, () -> first.add(ScientificFormula.input(0)));
        for (var formula : first) {
            var replay = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 3);
            for (var row : context.measurements()) assertEquals(formula.applyAsDouble(row), replay.applyAsDouble(row));
        }
        assertTrue(provider.propose(context(rows(32, 1, 9), new double[32])).isEmpty());
        assertEquals(Status.DEGENERATE, provider.diagnostics().status());
    }

    @Test void independentNoiseAndNonfiniteFrontiersProduceNoAccurateLaw() {
        var x = rows(96, 3, 771);
        var random = new Random(772);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = random.nextGaussian();
        var provider = new BidirectionalEquationCandidates();
        var proposals = provider.propose(context(x, y));
        assertTrue(proposals.stream().noneMatch(f -> error(f, x, y) < 1e-10));
        for (var row : x) { row[0] *= 1e300; row[1] = 0; row[2] = -1; }
        for (var formula : provider.propose(context(x, y))) {
            for (var row : x) assertTrue(Double.isFinite(formula.applyAsDouble(row)));
        }
        assertTrue(provider.diagnostics().evaluationUnits() <= Limits.standard().maxEvaluations());
    }

    @Test void everyReversibleOperationReconstructsTheOriginalValues() {
        var initial = new double[]{.4, .8, 1.2};
        var factor = new double[]{1.1, 1.4, 2.2};
        var source = new BidirectionalResponsePath(initial, List.of());
        var steps = new ArrayList<>(source.unarySteps());
        for (var operation : List.of(Operation.ADD, Operation.SUBTRACT, Operation.MULTIPLY, Operation.DIVIDE)) {
            steps.add(new Step(operation, ScientificFormula.input(0), factor, 0));
        }
        for (var step : steps) {
            var path = source.extend(step, ignored -> true);
            for (int i = 0; i < initial.length; i++) {
                assertEquals(initial[i], path.invert(ScientificFormula.literal(path.values()[i])).applyAsDouble(new double[]{factor[i]}), 1e-14);
            }
        }
        assertEquals(null, source.extend(steps.getFirst(), ignored -> false));
    }

    private static EquationCandidateContext context(double[][] x, double[] y) {
        return new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
    }

    private static double independentError(ScientificFormula formula) {
        var x = rows(97, 3, 38192);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            for (int j = 0; j < 3; j++) x[i][j] += .4;
            y[i] = Math.exp(.3 + 1.4 * Math.sqrt(x[i][0] + x[i][1])) / x[i][2];
        }
        return error(formula, x, y);
    }

    static double error(ScientificFormula formula, double[][] x, double[] y) {
        var predictions = new double[x.length];
        for (int i = 0; i < x.length; i++) predictions[i] = formula.applyAsDouble(x[i]);
        return BidirectionalEquationRun.normalizedError(predictions, y);
    }

    static double[][] rows(int count, int columns, long seed) {
        var random = new Random(seed);
        var result = new double[count][columns];
        for (var row : result) for (int j = 0; j < columns; j++) row[j] = .5 + random.nextDouble();
        return result;
    }
}
