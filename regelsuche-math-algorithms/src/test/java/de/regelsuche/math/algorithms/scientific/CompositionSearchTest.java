package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.CompositionPlan.Strategy.*;
import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class CompositionSearchTest {
    private static final CompositionPlan PLAN = CompositionPlan.standard(CompositionPrior.empty());

    private static double[][] samples() {
        return IntStream.range(0, 60).mapToObj(i ->
                new double[]{0.4 + (i % 11) * 0.13, 0.8 + (i % 17) * 0.17}).toArray(double[][]::new);
    }

    private static double shared(double[] row) {
        double u = row[0] + row[1];
        return Math.log(u) * Math.sin(row[0] * u);
    }

    private static double[] targets(double[][] x) {
        return Arrays.stream(x).mapToDouble(CompositionSearchTest::shared).toArray();
    }

    private static ScientificSearch.Builder search() {
        return ScientificSearch.builder().capabilities(Set.of()).composition(PLAN);
    }

    @Test void discoveryAndRecoveryCanShareANontrivialInnerExpression() {
        var x = samples();
        var y = targets(x);
        var engine = search().build();
        var result = engine.discover(x, y);
        assertEquals("composition", result.run().result().best().orElseThrow().model().family());
        assertTrue(result.costs().stream().anyMatch(e -> e.procedure().equals("COMPOSITION") && e.calls() == 1
                && e.generated() == 1 && e.admitted() == 1 && e.validated() == 1 && e.winner()));
        var stored = literal(0);
        var recovered = engine.recover(stored, x, y);
        assertTrue(recovered.replaced());
        assertTrue(recovered.trials() > 0 && recovered.trials() <= PLAN.trials());
        assertSame(stored, recovered.refinement().selected());
        assertSame(stored, engine.refine(stored, x, y).selected());
        for (var probe : new double[][]{{2.4, 0.3}, {0.01, 0.5}, {0.53, 2.71}}) {
            assertEquals(shared(probe), recovered.selected().applyAsDouble(probe), 1e-12);
            assertEquals(shared(probe), result.bestFormula().orElseThrow().applyAsDouble(probe), 1e-12);
        }
        assertFalse(search().composition(PLAN.without(SHARED_TERMS)).build().recover(stored, x, y).replaced());
    }

    @Test void everyFifthRowCanVetoButCannotDirectRecovery() {
        var x = samples();
        var y = targets(x);
        var stored = literal(0);
        var engine = search().build();
        var accepted = engine.recover(stored, x, y);
        assertTrue(accepted.replaced());
        for (int i = 4; i < y.length; i += 5) y[i] += 100;
        var rejected = engine.recover(stored, x, y);
        assertEquals(accepted.trials(), rejected.trials());
        assertFalse(rejected.replaced());
        assertSame(stored, rejected.selected());
    }

    @Test void strictVocabularyAppliesToBothPublicPaths() {
        var x = samples();
        var y = targets(x);
        var allowed = search().allowedOperators(ADD, MULTIPLY, SIN, LOG).build();
        var recovered = allowed.recover(literal(0), x, y);
        assertTrue(recovered.replaced());
        assertTrue(allowed.language().allows(recovered.selected()));
        var blocked = search().allowedOperators(ADD, MULTIPLY, SIN).build();
        assertFalse(blocked.recover(literal(0), x, y).replaced());
        assertThrows(IllegalArgumentException.class, () -> blocked.recover(input(0).log(), x, y));
        var discovery = blocked.discover(x, y);
        assertTrue(discovery.run().result().ranked().stream().allMatch(rank ->
                blocked.language().allows(rank.model().archiveFormula().orElseThrow())));
    }

    @Test void inverseSplitRestoresOuterFunctionAndChecksOriginalResponse() {
        var x = samples();
        var y = Arrays.stream(x).mapToDouble(r -> Math.exp(Math.sin(r[0]) + Math.cos(r[1]))).toArray();
        var inverse = new CompositionPlan(Set.of(RECURSIVE_SPLIT), CompositionPrior.empty(), 2048, 8);
        var builder = search().allowedOperators(ADD, SIN, COS, EXP).composition(inverse);
        var model = builder.build().recover(literal(0), x, y);
        assertTrue(model.replaced());
        assertEquals(Math.exp(Math.sin(2.28) + Math.cos(-1)), model.selected().applyAsDouble(
                new double[]{2.28, -1}), 1e-12);
        var forward = builder.composition(inverse.without(RECURSIVE_SPLIT)).build();
        assertFalse(forward.recover(literal(0), x, y).replaced());
    }

    @Test void plansAreOptInAndDoNotDisplaceAnExistingFit() {
        var x = samples();
        var y = targets(x);
        var disabled = ScientificSearch.builder().capabilities(Set.of()).build();
        var stored = literal(0);
        var inactive = disabled.recover(stored, x, y);
        assertSame(stored, inactive.selected());
        assertEquals(0, inactive.trials());
        assertTrue(disabled.discover(x, y).costs().stream().noneMatch(e -> e.procedure().equals("COMPOSITION")));
        var u = input(0).add(input(1));
        var exact = u.log().multiply(input(0).multiply(u).sin());
        var retained = search().build().recover(exact, x, y);
        assertSame(exact, retained.selected());
        assertFalse(retained.replaced());
        assertEquals(0, retained.trials());
    }

    @Test void existingFitBlocksAnAmbiguousReplacementEvenForNonPortableModels() {
        var x = samples();
        var y = Arrays.stream(x).mapToDouble(r -> r[0] * r[1]).toArray();
        var engine = search().build();
        var archive = new RefinementArchive(engine, engine.plan(x, y, false, false, false));
        var correct = new EquationModel("product", "x0*x1", 3, r -> r[0] * r[1]);
        var wrong = new EquationModel("sum", "x0+x1", 3, r -> r[0] + r[1]);
        assertFalse(archive.compositions(List.of(wrong), List.of(), x, y, engine.budget().start()).isEmpty());
        assertTrue(archive.compositions(List.of(correct), List.of(), x, y, engine.budget().start()).isEmpty());
        assertTrue(archive.compositions(List.of(wrong), List.of(correct), x, y, engine.budget().start()).isEmpty());
        assertEquals(-6.0, correct.predict(new double[]{-2, 3}));
    }

    @Test void simpleStartSharesTheCapAcrossAllPhasesAndKeepsTheHoldoutSealed() {
        var x = samples();
        var y = targets(x);
        var plan = PLAN.withSimpleStart();
        assertFalse(PLAN.simpleStart());
        assertTrue(plan.without(LEARNED_ORDER).simpleStart());
        var engine = search().composition(plan).build();
        var recovered = engine.recover(literal(0), x, y);
        assertTrue(recovered.replaced());
        assertTrue(recovered.trials() > plan.trials() / 3 && recovered.trials() <= plan.trials());
        y[4] += 1;
        var rejected = engine.recover(literal(0), x, y);
        assertFalse(rejected.replaced());
        assertEquals(recovered.trials(), rejected.trials());
        var small = new CompositionPlan(plan.strategies(), plan.prior(), 17, plan.width()).withSimpleStart();
        assertEquals(17, search().composition(small).build().recover(literal(0), x, y).trials());
    }

    private static void assertReplay(CompositionPlan plan, double[][] x, double[] y, int limit, boolean expected) {
        var standard = EquationCandidateBudget.standard();
        var work = standard.allowance(standard.maxCandidates(), limit).withGenerationEvaluations(20_000_000L);
        var engine = search().composition(plan).allowedOperators(SIN).workBudget(work).build();
        assertEquals(expected, !CompositionSearch.fit(engine, x, y, engine.budget().start()).isEmpty());
        var stored = literal(0);
        var result = engine.recover(stored, x, y);
        assertEquals(expected, result.replaced());
        if (!expected) assertSame(stored, result.selected());
    }

    @Test void replayChargesEachNodeOnceAcrossFittingAndHeldOutRows() {
        var x = samples();
        var y = Arrays.stream(x).mapToDouble(r -> Math.sin(r[0])).toArray();
        for (var plan : List.of(PLAN, PLAN.withSimpleStart())) {
            assertReplay(plan, x, y, 1, false);
            assertReplay(plan, x, y, 2 * y.length - 1, false);
            assertReplay(plan, x, y, 2 * y.length, true);
        }
    }

    @Test void simpleStartSharesTheReplayBudgetEvenWhenTheFirstStageMisses() {
        var x = samples();
        var y = Arrays.stream(x).mapToDouble(r -> Math.sin(Math.sin(r[0]))).toArray();
        int exact = 3 * y.length;
        assertReplay(PLAN, x, y, exact, true);
        // The plain stage rejects sin(x0) on its first row before trying sin(sin(x0)).
        assertReplay(PLAN.withSimpleStart(), x, y, exact + 1, false);
        assertReplay(PLAN.withSimpleStart(), x, y, exact + 2, true);
    }

    @Test void deadlineAndGenerationLimitsProtectTheStoredModel() {
        var x = samples();
        var y = targets(x);
        var stored = literal(0);
        var timeout = search().cpuBudget(Duration.ZERO).build().recover(stored, x, y);
        assertTrue(timeout.expired());
        assertSame(stored, timeout.selected());
        assertEquals(0, timeout.trials());
        for (int limit : new int[]{0, 1, 2}) {
            var work = EquationCandidateBudget.standard().withGenerationEvaluations(48L * limit);
            var engine = search().workBudget(work).build();
            var bounded = engine.recover(stored, x, y);
            assertEquals(limit, bounded.trials());
            assertSame(stored, bounded.selected());
            assertFalse(bounded.expired());
            if (limit == 0) assertTrue(engine.discover(x, y).run().result().ranked().stream()
                    .noneMatch(r -> r.model().family().equals("composition")));
        }
    }

    @Test void schedulerExploresThenRoutesByLossAndReleasesCompletedBranches() {
        for (boolean adaptive : new boolean[]{true, false}) {
            var scheduler = new CompositionScheduler(adaptive, 3);
            for (int i = 0; i < 3; i++) {
                assertEquals(i, scheduler.next());
                scheduler.observe(i, i == 2 ? 0 : Double.POSITIVE_INFINITY, false);
            }
            int next = scheduler.next();
            assertEquals(adaptive ? 2 : 0, next);
            scheduler.observe(next, 0, true);
            int other = scheduler.next();
            assertNotEquals(next, other);
            scheduler.observe(other, 0, true);
            assertEquals(3 - next - other, scheduler.next());
            scheduler.observe(scheduler.next(), 0, true);
            assertEquals(-1, scheduler.next());
        }
    }
}
