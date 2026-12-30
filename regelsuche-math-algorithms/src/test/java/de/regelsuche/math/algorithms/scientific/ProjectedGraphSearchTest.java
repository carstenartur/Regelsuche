package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ProjectedGraphSearchTest {
    private static final GraphPlan PLAN = new GraphPlan(512, 8, GraphPrior.empty());

    private static ScientificSearch.Builder search() {
        return ScientificSearch.builder().graph(PLAN).allowedOperators(FormulaOperator.ADD);
    }

    private static double[][] rows() {
        double[][] x = new double[24][3];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = ((7 * i + 4) % 29) * .125;
            x[i][1] = ((13 * i + 1) % 31) * .125;
            x[i][2] = (i + 3) * .125;
        }
        return x;
    }

    private static double[] sums(double[][] x) {
        return Arrays.stream(x).mapToDouble(r -> r[0] + r[1]).toArray();
    }

    private static ProjectedGraphSearch.Trial trial(ScientificSearch config, double[][] x, double[] y) {
        return ProjectedGraphSearch.run(config, x, y, EquationSearchDeadline.unlimited(), null);
    }

    @Test void restoresFirstMiddleAndLastOmissionsInTheExecutableAndPortableFormula() {
        var config = search().build();
        for (int drop = 0; drop < 3; drop++) {
            double[][] x = rows();
            double[] y = sums(x);
            for (double[] row : x) {
                System.arraycopy(row, drop, row, drop + 1, 2 - drop);
                row[drop] = 4;
            }
            var result = trial(config, x, y);
            assertEquals(drop, result.omitted());
            var formula = result.proposal().formula().orElseThrow();
            var restored = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 3);
            double[] independent = {7, -3, 11};
            double expected = 15 - independent[drop];
            assertEquals(expected, formula.applyAsDouble(independent));
            assertEquals(expected, restored.applyAsDouble(independent));
            assertTrue(config.language().allows(formula));
            assertTrue(CompositionSearch.matches(formula, x, y, 1e-12));
        }
    }

    @Test void onlyOriginalFitRowsChooseTheAxisAndBuildTheCandidate() {
        var config = search().build();
        var x = rows();
        var y = sums(x);
        var folds = ValidationDesign.split(x);
        var reducedFit = ValidationDesign.split(RankProjection.project(x, 2))[0];
        var baseline = trial(config, x, y);
        assertEquals(2, baseline.omitted());
        assertTrue(baseline.proposal().formula().isPresent());
        var allChanged = y.clone();
        for (int fold : new int[]{1, 2}) {
            // A second split after projection would expose these labels to the generator.
            assertTrue(Arrays.stream(folds[fold]).anyMatch(i -> Arrays.binarySearch(reducedFit, i) >= 0));
            for (int i : folds[fold]) allChanged[i] = 100 * x[i][2] - 210;
        }
        // The labels deliberately reverse the choice if the ranking sees all rows.
        assertNotEquals(baseline.omitted(), RankProjection.omit(x, allChanged));
        for (int mask = 1; mask <= 3; mask++) {
            var changed = y.clone();
            for (int fold : new int[]{1, 2}) {
                if ((mask & fold) != 0) for (int i : folds[fold]) changed[i] = allChanged[i];
            }
            var rejected = trial(config, x, changed);
            assertEquals(baseline.omitted(), rejected.omitted());
            assertEquals(baseline.proposal().nodes(), rejected.proposal().nodes());
            assertEquals(baseline.proposal().generationWork(), rejected.proposal().generationWork());
            assertEquals(baseline.proposal().passes(), rejected.proposal().passes());
            assertTrue(rejected.proposal().formula().isEmpty());
        }
    }

    @Test void structuralPassUsesTheProjectionWithTheSameWorkLedger() {
        var structure = new StructurePlan(SubtermPrior.empty(), 100).withScalarIndex(PairPrior.empty());
        var config = search().graph(PLAN.withStructure(structure))
                .workBudget(EquationCandidateBudget.standard().withGenerationEvaluations(200_000)).build();
        var x = rows();
        var y = sums(x);
        var trace = new StructureTrace();
        var trial = ProjectedGraphSearch.run(config, x, y, EquationSearchDeadline.unlimited(), trace);
        var proposal = trial.proposal();
        assertEquals(2, trial.omitted());
        assertEquals(1, proposal.passes());
        assertTrue(trace.work > 0);
        assertEquals(RankProjection.cost(x.length, 3) + trace.work, proposal.generationWork());
        assertTrue(proposal.generationWork() <= 200_000);
        assertTrue(CompositionSearch.matches(proposal.formula().orElseThrow(), x, y, 1e-12));
    }

    @Test void projectionAndSearchShareGenerationWorkWhileConfirmationKeepsItsOwnLimit() {
        var x = rows();
        var y = sums(x);
        long price = RankProjection.cost(x.length, x[0].length);
        var budget = EquationCandidateBudget.standard();
        for (long limit : new long[]{0, price - 1, price, price + 1, price + 130, price + 20_000}) {
            var config = search().workBudget(budget.withGenerationEvaluations(limit)).build();
            var result = ProjectedGraphSearch.propose(config, x, y);
            assertTrue(result.generationWork() <= limit);
            if (limit <= price) assertEquals(0, result.generationWork());
            if (limit == price + 1) assertEquals(price, result.generationWork());
            if (limit <= price + 1) assertTrue(result.formula().isEmpty());
            if (limit == price + 20_000) {
                assertTrue(result.generationWork() > price);
                assertTrue(result.formula().isPresent());
            }
        }
        var limited = search().workBudget(budget.allowance(1, 1).withGenerationEvaluations(200_000)).build();
        var rejected = ProjectedGraphSearch.propose(limited, x, y);
        assertTrue(rejected.generationWork() > price);
        assertTrue(rejected.formula().isEmpty());
    }

    @Test void cancellationAndExpiryNeverReleaseALateProposal() {
        var config = search().build();
        var x = rows();
        var y = sums(x);
        var cancelled = EquationSearchDeadline.unlimited();
        cancelled.cancel();
        var before = ProjectedGraphSearch.run(config, x, y, cancelled, null);
        assertEquals(-1, before.omitted());
        assertEquals(GraphProposal.empty(true), before.proposal());
        var ticks = new AtomicLong();
        var deadline = new EquationSearchDeadline(2L, ticks::getAndIncrement, null);
        var during = ProjectedGraphSearch.run(config, x, y, deadline, null).proposal();
        assertTrue(during.expired());
        assertEquals(RankProjection.cost(x.length, 3), during.generationWork());
        assertTrue(during.formula().isEmpty());
    }

    @Test void optInNeverReplacesTheUnprojectedSearchOrBypassesTheLanguage() {
        var config = search().build();
        var x = rows();
        var y = Arrays.stream(x).mapToDouble(r -> r[0] + r[1] + r[2]).toArray();
        var full = config.graphProposal(x, y).formula().orElseThrow();
        assertTrue(ProjectedGraphSearch.propose(config, x, y).formula().isEmpty());
        assertEquals(full.expression(), config.graphProposal(x, y).formula().orElseThrow().expression());
        assertSame(PLAN, config.graph());
        var restricted = ScientificSearch.builder().graph(PLAN).allowedOperators(FormulaOperator.SIN).build();
        assertTrue(ProjectedGraphSearch.propose(restricted, x, sums(x)).formula().isEmpty());
        var disabled = ScientificSearch.builder().build();
        assertEquals(GraphProposal.empty(false), ProjectedGraphSearch.propose(disabled, x, y));
    }

    @Test void unsupportedInputsSkipProjectionAndMalformedObservationsStillFail() {
        var config = search().build();
        var x = rows();
        assertEquals(GraphProposal.empty(false), ProjectedGraphSearch.propose(config, new double[9][3], new double[9]));
        assertEquals(GraphProposal.empty(false), ProjectedGraphSearch.propose(config, new double[24][1], new double[24]));
        assertThrows(IllegalArgumentException.class, () -> ProjectedGraphSearch.propose(config, x, new double[9]));
        var y = sums(x);
        x[0][2] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> ProjectedGraphSearch.propose(config, x, y));
    }
}
