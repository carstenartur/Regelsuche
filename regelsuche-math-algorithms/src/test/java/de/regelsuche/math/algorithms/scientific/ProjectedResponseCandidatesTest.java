package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ProjectedResponseCandidatesTest {
    @Test void gradientProductsRetainAnEvenResponseDirection() {
        var x = rows(128, 3, 871);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.cos(1.1 * x[i][0] - .8 * x[i][1] + .5 * x[i][2]);
        var result = ProjectionDirections.estimate(x, y, 32, 2);
        assertEquals(128, result.localFits());
        assertEquals(128L * 128, result.distancePairs());
        var direction = result.directions().getFirst();
        double dot = 1.1 * direction[0] - .8 * direction[1] + .5 * direction[2];
        double norm = Math.hypot(Math.hypot(direction[0], direction[1]), direction[2]);
        assertTrue(Math.abs(dot) / (Math.sqrt(1.21 + .64 + .25) * norm) > .97);
    }

    @Test void proposalsAreBoundedPortableAndReproducible() {
        var x = rows(96, 4, 723);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.tanh(x[i][0] - .7 * x[i][1] + .4 * x[i][2] + .3 * x[i][3]);
        var context = new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
        var first = new ProjectedResponseCandidates();
        var second = new ProjectedResponseCandidates();
        var proposals = first.propose(context);
        assertFalse(proposals.isEmpty());
        assertTrue(proposals.size() <= 32);
        assertEquals(proposals.stream().map(ScientificFormula::expression).toList(),
                second.propose(context).stream().map(ScientificFormula::expression).toList());
        assertEquals(first.diagnostics(), second.diagnostics());
        assertTrue(first.diagnostics().nodeEvaluations() <= 2_000_000);
        assertTrue(first.diagnostics().screened() <= 512);
        for (var proposal : proposals) {
            assertTrue(FormulaTreeOps.withinBounds(proposal, 4, context.budget()));
            var replay = ScientificFormula.fromPortableTree(proposal.portableTree().orElseThrow(), 4);
            for (double[] row : x) assertEquals(proposal.applyAsDouble(row), replay.applyAsDouble(row));
        }
    }

    @Test void zeroBudgetAndCancellationDoNoPreprocessing() {
        var x = rows(48, 3, 13);
        var y = new double[x.length];
        var disabled = new EquationCandidateBudget(0, 63, 12, 12, 20, 20_000_000, 32, 6, 4721);
        var provider = new ProjectedResponseCandidates();
        assertTrue(provider.propose(new EquationCandidateContext(x, y, List.of(), disabled)).isEmpty());
        assertEquals(ProjectedResponseCandidates.Status.DISABLED, provider.diagnostics().status());
        assertEquals(0, provider.diagnostics().localFits());
        Thread.currentThread().interrupt();
        try {
            assertTrue(provider.propose(new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard())).isEmpty());
            assertEquals(ProjectedResponseCandidates.Status.CANCELLED, provider.diagnostics().status());
            assertEquals(0, provider.diagnostics().distancePairs());
        } finally { Thread.interrupted(); }
    }

    @Test void smallNodeLimitStopsWithoutOvershoot() {
        var x = rows(48, 3, 71);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = x[i][0] + x[i][1];
        var provider = new ProjectedResponseCandidates(new ProjectedResponseCandidates.Limits(32, 16, 2, 10, 7, 4));
        provider.propose(new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard()));
        assertEquals(ProjectedResponseCandidates.Status.WORK_LIMIT, provider.diagnostics().status());
        assertTrue(provider.diagnostics().nodeEvaluations() <= 7);
    }

    @Test void duplicatedAndConstantColumnsRemainFinite() {
        var x = rows(64, 3, 79);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) { x[i][1] = x[i][0]; x[i][2] = 4; y[i] = Math.sin(x[i][0]); }
        var provider = new ProjectedResponseCandidates();
        var proposals = provider.propose(new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard()));
        for (var proposal : proposals) for (double[] row : x) assertTrue(Double.isFinite(proposal.applyAsDouble(row)));
    }

    @Test void invalidLimitsAndTooFewRowsAreExplicit() {
        assertThrows(IllegalArgumentException.class, () -> new ProjectedResponseCandidates.Limits(8, 4, 1, 10, 100, 4));
        var provider = new ProjectedResponseCandidates();
        assertTrue(provider.propose(new EquationCandidateContext(new double[][]{{1, 2}, {2, 3}},
                new double[]{1, 2}, List.of(), EquationCandidateBudget.standard())).isEmpty());
        assertEquals(ProjectedResponseCandidates.Status.INSUFFICIENT_DATA, provider.diagnostics().status());
    }

    @Test void commonDiscoveryFitsThreeWeightsWithoutReceivingTheTargetExpression() {
        var x = rows(144, 3, 6113);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = .7 + 1.4 * Math.sin(1.3 * x[i][0] - .8 * x[i][1] + .6 * x[i][2] + .1);
        var provider = new ProjectedResponseCandidates();
        var result = ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(),
                List.of(provider), EquationCandidateBudget.standard());
        var chosen = result.best().orElseThrow().model();
        assertEquals(.7 + 1.4 * Math.sin(1.3 * 1.2 - .8 * -.9 + .6 * 1.1 + .1), chosen.predict(new double[]{1.2, -.9, 1.1}), 1e-8);
        assertTrue(result.fitRows() < x.length);
        assertEquals(64, provider.diagnostics().sampledRows());
    }

    @Test void extremeInputMagnitudeDoesNotProduceNonfiniteProposalsOrUnboundedWork() {
        var x = rows(48, 3, 83);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) {
            y[i] = Math.sin(x[i][0] - x[i][1]);
            x[i][0] *= 1e300;
            x[i][1] *= 1e-300;
            x[i][2] = 1e300;
        }
        var provider = new ProjectedResponseCandidates();
        var proposals = provider.propose(new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard()));
        for (var proposal : proposals) for (double[] row : x) assertTrue(Double.isFinite(proposal.applyAsDouble(row)));
        assertTrue(provider.diagnostics().nodeEvaluations() <= 2_000_000);
        assertEquals(48, provider.diagnostics().localFits());
    }

    @Test void parameterInfeasibleCandidatesCannotDisplaceFittableShortlistEntries() {
        var x = rows(96, 3, 723);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.log(3 + x[i][0] - .7 * x[i][1] + .4 * x[i][2]);
        for (int candidateLimit : new int[]{1, 32}) {
            var budget = new EquationCandidateBudget(candidateLimit, 63, 12, 6, 0, 20_000_000, 32, 6, 4721);
            var provider = new ProjectedResponseCandidates();
            var proposals = provider.propose(new EquationCandidateContext(x, y, List.of(), budget));
            assertFalse(proposals.isEmpty());
            assertTrue(proposals.size() <= candidateLimit);
            for (var proposal : proposals) {
                var fitted = ScientificFormulaFit.fit(proposal, x, y, budget);
                assertTrue(fitted.model().isPresent(), () -> fitted.status() + ": " + proposal.expression());
                assertTrue(fitted.parameterCount() <= budget.maxParameters());
            }
            assertEquals(ProjectedResponseCandidates.Status.PROPOSED, provider.diagnostics().status());
            assertTrue(provider.diagnostics().nodeEvaluations() <= 2_000_000);
        }
    }

    @Test void allParameterInfeasibleCandidatesLeaveNoShortlistOrSuccessfulStatus() {
        var x = rows(96, 3, 723);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.sin(x[i][0] - .7 * x[i][1] + .4 * x[i][2]);
        var budget = new EquationCandidateBudget(1, 63, 12, 5, 0, 20_000_000, 32, 6, 4721);
        var provider = new ProjectedResponseCandidates();
        assertTrue(provider.propose(new EquationCandidateContext(x, y, List.of(), budget)).isEmpty());
        assertEquals(ProjectedResponseCandidates.Status.DEGENERATE, provider.diagnostics().status());
        assertEquals(0, provider.diagnostics().screened());
        assertEquals(0, provider.diagnostics().proposals());
        assertTrue(provider.diagnostics().nodeEvaluations() <= 2_000_000);
    }

    static double[][] rows(int count, int columns, long seed) {
        var random = new Random(seed);
        var x = new double[count][columns];
        for (double[] row : x) for (int j = 0; j < columns; j++) row[j] = 2 * random.nextDouble() - 1;
        return x;
    }
}
