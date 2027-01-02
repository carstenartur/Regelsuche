package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class ScriptSelectionTest {
    private static final String PREFIX = """
            search fit : Search := by
              budget 20000
              let a := polynomial data 5000
              let f := best a
            """;
    private static final SearchScript POLY = SearchScript.parse(PREFIX + "return f");
    private static final SearchScript DOUBLE = SearchScript.parse(PREFIX + "let g := add f f\nreturn g");
    private final double[][] x = {{0}, {1}, {2}, {3}, {4}, {5}, {6}, {7}, {8}, {9}, {10}};
    private final double[] y = {1, 2, 5, 10, 17, 26, 37, 50, 65, 82, 104};

    @Test void onlyInnerRowsDetermineScoresThenOneWinnerIsRefitted() {
        var trace = new SearchTrace();
        var reference = POLY.fit(x, y);
        trace.breakAt(e -> e.reason().equals("VALIDATION"), ignored -> {
            x[0][0] = 100;
            Arrays.fill(y, 0);
        });
        var result = trace.run(() -> ScriptSelection.fit(List.of(DOUBLE, POLY, POLY), x, y, 3, 30000));
        assertEquals(1, result.selected());
        assertEquals(Math.sqrt(3), result.validationRmse().get(1), 1e-8);
        assertEquals(result.validationRmse().get(1), result.validationRmse().get(2));
        assertEquals(1, trace.events().stream().filter(e -> e.reason().equals("REFIT")).count());
        for (int i = 0; i < x.length; i++) {
            double[] row = {i};
            assertEquals(reference.applyAsDouble(row), result.formula().applyAsDouble(row));
        }
        assertThrows(UnsupportedOperationException.class, () -> result.validationRmse().clear());
    }

    @Test void matchedComparisonSharesFitsAndSeparatesBothRankings() {
        for (int i = 8; i < y.length; i++) y[i] = 2*(1+i*i);
        var job = new ScriptSelection(List.of(POLY, DOUBLE), x, y, 3, 30000);
        var scores = job.score(true);
        assertEquals(0, ScriptSelection.best(scores.training()));
        assertEquals(1, ScriptSelection.best(scores.validation()));
        assertEquals(0, scores.validation().get(1), 1e-8);
        assertEquals(POLY.fit(x, y).applyAsDouble(x[8]), job.refit(0).applyAsDouble(x[8]));
        assertEquals(DOUBLE.fit(x, y).applyAsDouble(x[8]), job.refit(1).applyAsDouble(x[8]));
    }

    @Test void invalidSplitAndUndefinedScoreAreRejected() {
        var plans = List.of(POLY);
        assertThrows(IllegalArgumentException.class, () -> ScriptSelection.fit(List.of(), x, y, 3, 30000));
        assertThrows(IllegalArgumentException.class, () -> ScriptSelection.fit(plans, x, new double[1], 3, 30000));
        assertThrows(IllegalArgumentException.class, () -> ScriptSelection.fit(plans, x, y, 0, 30000));
        assertThrows(IllegalArgumentException.class, () -> ScriptSelection.fit(plans, x, y, y.length, 30000));
        y[10] = Double.MAX_VALUE;
        assertThrows(IllegalArgumentException.class, () -> ScriptSelection.fit(plans, x, y, 3, 30000));
        x[10] = new double[0];
        assertThrows(IllegalArgumentException.class, () -> ScriptSelection.fit(plans, x, y, 3, 30000));
    }

    @Test void nonFormulaProgramIsRejectedBeforeFittingAnyCandidate() {
        var series = SearchScript.parse("search count : Search := by\nbudget 1000\nlet s := trees 12\nreturn s");
        var trace = new SearchTrace();
        assertThrows(IllegalArgumentException.class,
                () -> trace.run(() -> ScriptSelection.fit(List.of(POLY, series), x, y, 3, 30000)));
        assertTrue(trace.events().isEmpty());
    }

    @Test void noFreshBudgetForARefitAfterCancellation() {
        var plans = List.of(POLY);
        assertThrows(IllegalArgumentException.class, () -> ScriptSelection.fit(plans, x, y, 3, 0));
        assertThrows(IllegalArgumentException.class, () -> ScriptSelection.fit(plans, x, y, 3, -1));
        var trace = new SearchTrace();
        trace.breakAt(e -> e.reason().equals("VALIDATION"), ignored -> Thread.currentThread().interrupt());
        try {
            assertThrows(IllegalStateException.class,
                    () -> trace.run(() -> ScriptSelection.fit(plans, x, y, 3, 30000)));
            assertTrue(trace.events().stream().noneMatch(e -> e.reason().equals("REFIT")));
        } finally {
            Thread.interrupted();
        }
    }
}
