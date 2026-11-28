package de.regelsuche.evolution;

import static de.regelsuche.evolution.PrimitiveMethodSelector.Method.ORDERED;
import static de.regelsuche.evolution.PrimitiveMethodSelector.Method.SHARED;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.search.moves.MoveSearch;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ProofSupportedOrderingTest {
    private static final EvolutionGenome GENOME = TraceStrategyTransferExample.inventory();

    @Test void needsIndependentSourcesAndPaidNontrivialProofs() throws Exception {
        var tasks = List.of(task("x+0", 1), task("x+0", 1), task("y+0", 1),
            task("x+y", 1), task("x-z", 1), task("z+w", 3));
        var fit = ProofSupportedOrdering.fit(GENOME, tasks);
        assertEquals(new ProofSupportedOrdering.Support(2, 1, false), fit.model().support().get("ADD"));
        assertEquals(new ProofSupportedOrdering.Support(0, 1, true), fit.model().support().get("SUB"));
        assertEquals(0, fit.lessons().get(1).representative());
        assertTrue(fit.lessons().get(1).identityWork() > 0);
        assertTrue(fit.lessons().getLast().solved());
        assertFalse(fit.lessons().getLast().primitiveProof());
        assertEquals(-1, fit.lessons().getLast().representative());
        assertEquals(fit.ordering().model(), fit.model().ordering());
        assertTrue(fit.formationWork() > 0);

        var json = HornerTransferStudyTest.JSON;
        var decoded = json.readValue(json.writeValueAsBytes(fit.model()), ProofSupportedOrdering.Model.class);
        assertEquals(fit.model(), decoded);
        var selected = ProofSupportedOrdering.load(GENOME, decoded);
        assertTrue(selected.loadWork() > selected.orderingLoadWork());
        var query = task("q+0", 1);
        var outcome = selected.solve(query);
        assertEquals(ORDERED, outcome.method());
        assertTrue(outcome.solved());
        assertTrue(outcome.evidence().replayWork() > 0);
        var nativeOnly = selected.solveForced(query, SHARED);
        assertEquals(SHARED, nativeOnly.method());
        assertTrue(nativeOnly.solved());
        assertEquals(outcome.selectionWork(), nativeOnly.selectionWork());
        assertEquals(3, outcome.selectionWork());
        assertEquals(query.budget().totalWork() - 3, outcome.evidence().workBudget());
        assertEquals(SHARED, selected.solve(task("x-y", 1)).method());
        assertEquals(SHARED, selected.solve(task("x*x", 1)).method());
    }

    @Test void tiesAndRepeatedSuccessfulSourcesKeepNativeSearch() {
        var duplicate = ProofSupportedOrdering.fit(GENOME, List.of(task("x+0", 1), task("x+0", 1)));
        assertEquals(new ProofSupportedOrdering.Support(1, 0, true), duplicate.model().support().get("ADD"));
        assertEquals(SHARED, ProofSupportedOrdering.load(GENOME, duplicate.model()).solve(task("w+0", 1)).method());
        var tie = ProofSupportedOrdering.fit(GENOME, List.of(task("x+0", 1), task("y+0", 1),
            task("x+y", 1), task("x+y", 1), task("a+b", 1)));
        assertEquals(new ProofSupportedOrdering.Support(2, 2, true), tie.model().support().get("ADD"));
        assertEquals(SHARED, ProofSupportedOrdering.load(GENOME, tie.model()).solve(task("w+0", 1)).method());

        assertThrows(IllegalArgumentException.class, () -> new ProofSupportedOrdering.Support(0, 0, true));
        assertThrows(IllegalArgumentException.class, () -> new ProofSupportedOrdering.Model(tie.model().ordering(),
            Map.of("foreign", new ProofSupportedOrdering.Support(2, 0, false))));
        var foreign = new LearnedPrimitiveOrdering.Model("wrong inventory", tie.model().ordering().orders());
        assertThrows(IllegalArgumentException.class, () -> ProofSupportedOrdering.load(GENOME,
            new ProofSupportedOrdering.Model(foreign, tie.model().support())));
    }

    @Test void unresolvedFailureMultiplicityCanProveAStrictMajority() {
        var fit = ProofSupportedOrdering.fit(GENOME, List.of(task("x+0", 1), task("y+0", 1),
            task("x+y", 1), task("x+y", 1)));
        assertEquals(new ProofSupportedOrdering.Support(2, 1, true), fit.model().support().get("ADD"));
        assertEquals(ORDERED, ProofSupportedOrdering.load(GENOME, fit.model()).solve(task("z+0", 1)).method());
    }

    @Test void earlyCertificatesAgreeWithFullDeduplicationAcrossTaskOrdersAndContradictoryLabels() {
        var sources = List.of("x+0", "y+0", "z+0", "x+0", "w+b", "w+b", "w+a", "z+y");
        var goals = List.of(1, 1, 1, 1, 1, 1, 1, 3);
        var random = new java.util.Random(73);
        boolean sawSkippedProof = false;
        for (int trial = 0; trial < 36; trial++) {
            var chosen = new java.util.ArrayList<Integer>();
            for (int i = 0; i < 11; i++) chosen.add(random.nextInt(sources.size()));
            var tasks = chosen.stream().map(i -> task(sources.get(i), goals.get(i), i == 3 ? 1 : 8192)).toList();
            var fit = ProofSupportedOrdering.fit(GENOME, tasks);
            var wins = new java.util.HashSet<String>();
            var losses = new java.util.HashSet<String>();
            for (int i = 0; i < tasks.size(); i++) {
                var lesson = fit.ordering().lessons().get(i);
                if (lesson.solved() && !lesson.rules().isEmpty()) wins.add(sources.get(chosen.get(i)));
                else if (!lesson.solved()) losses.add(sources.get(chosen.get(i)));
                var receipt = fit.lessons().get(i);
                if (!receipt.inspected()) {
                    assertEquals(0, receipt.identityWork());
                    assertEquals(-1, receipt.representative());
                    sawSkippedProof |= receipt.primitiveProof();
                }
            }
            var summary = fit.model().support().get("ADD");
            assertEquals(wins.size() >= 2 && wins.size() > losses.size(), summary != null && summary.qualifies());
            if (summary != null) {
                assertTrue(summary.provenSuccessful() <= wins.size() && summary.maximumFailed() >= losses.size());
                if (summary.exact()) {
                    assertEquals(wins.size(), summary.provenSuccessful());
                    assertEquals(losses.size(), summary.maximumFailed());
                }
            }
        }
        assertTrue(sawSkippedProof);
    }

    @Test void formationChargesAndReceiptsRemainExactForSingleRows() {
        var proved = ProofSupportedOrdering.fit(GENOME, List.of(task("x+0", 1)));
        assertEquals(37L, proved.formationWork());
        assertEquals(new ProofSupportedOrdering.Support(1, 0, true), proved.model().support().get("ADD"));
        assertEquals(new ProofSupportedOrdering.Lesson(0, "ADD", true, true, true, 0, 7L),
            proved.lessons().getFirst());

        var failed = ProofSupportedOrdering.fit(GENOME, List.of(task("x+y", 1)));
        assertEquals(37L, failed.formationWork());
        assertEquals(new ProofSupportedOrdering.Support(0, 1, true), failed.model().support().get("ADD"));
        assertEquals(new ProofSupportedOrdering.Lesson(0, "ADD", false, false, true, 0, 7L),
            failed.lessons().getFirst());

        var trivial = ProofSupportedOrdering.fit(GENOME, List.of(task("z+w", 3)));
        assertEquals(14L, trivial.formationWork());
        assertTrue(trivial.model().support().isEmpty());
        assertEquals(new ProofSupportedOrdering.Lesson(0, "ADD", true, false, false, -1, 0L),
            trivial.lessons().getFirst());
    }

    private static CheckedSchemaTaskSolver.Task task(String expression, int target) {
        return task(expression, target, 8192);
    }

    private static CheckedSchemaTaskSolver.Task task(String expression, int target, long cap) {
        return new CheckedSchemaTaskSolver.Task(new ExpressionParser().parseExactTerm(expression).expression(), List.of(),
            CheckedSchemaTaskSolver.Goal.atMostNodes(target), new MoveSearch.Budget(32, 32, 200_000, 512, cap));
    }
}
