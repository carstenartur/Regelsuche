package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RepeatedEquationPoolTest {
    @Test void fullPoolRetainsSymbolicOrderAndEveryEnabledReferenceWithSeparateSelectedIndex() {
        var x = inputs();
        var y = Arrays.stream(x).mapToDouble(row -> 3 + 2 * row[0]).toArray();
        var searches = new ArrayList<EquationSearchResult>();
        var detailed = RepeatedEquationValidation.fitDetailed(x, y, RepeatedEquationValidation.Mode.REGULARIZED,
                (a, b) -> {
                    for (int i = 0; i < a.length; i++) assertEquals(3 + 2 * a[i][0], b[i]);
                    var search = ranking(a.length);
                    searches.add(search);
                    return search;
                });
        assertEquals(7, searches.size());
        assertSame(searches.getLast(), detailed.finalSearch());
        assertEquals(List.of("symbolic", "symbolic", "linear", "ridge", "interaction", "quadratic"),
                detailed.candidates().stream().map(c -> c.source().label()).toList());
        assertEquals(List.of(1, 2, 0, 0, 0, 0), detailed.candidates().stream().map(RepeatedEquationValidation.Candidate::symbolicRank).toList());
        for (int i = 0; i < 2; i++) assertSame(searches.getLast().ranked().get(i).model(), detailed.candidates().get(i).model());
        assertEquals("linear", detailed.result().winner());
        assertEquals(0, detailed.result().rank());
        assertEquals(0, detailed.result().candidates());
        assertEquals(3, detailed.selectedIndex());
        assertSame(detailed.result().model(), detailed.candidates().get(2).model());
        assertEquals(30, detailed.result().predictions());
        assertEquals(11, detailed.result().model().predict(new double[]{4, 1}), 1e-12);
        assertTrue(legacyPattern(detailed.result()));
        assertThrows(UnsupportedOperationException.class, () -> detailed.candidates().clear());
        assertThrows(IllegalArgumentException.class, () -> new RepeatedEquationValidation.DetailedResult(
                detailed.result(), detailed.finalSearch(), detailed.candidates().subList(0, 2), 1));
    }

    @Test void symbolicOnlyPoolHasNoReferenceFitsAndRetainsTheOriginalRank() {
        var x = inputs();
        var detailed = RepeatedEquationValidation.fitDetailed(x, new double[x.length],
                RepeatedEquationValidation.Mode.SYMBOLIC, (a, b) -> ranking(a.length));
        assertEquals(2, detailed.candidates().size());
        assertEquals(1, detailed.result().rank());
        assertEquals(2, detailed.result().candidates());
        assertEquals(1, detailed.selectedIndex());
        assertEquals(List.of("symbolic", "symbolic"), detailed.candidates().stream().map(c -> c.source().label()).toList());
    }

    private static EquationSearchResult ranking(int rows) {
        var zero = new RankedEquation(new EquationModel("control", "0", 1, ScientificFormula.literal(0)), 0, 0, 0);
        var one = new RankedEquation(new EquationModel("control", "1", 1, ScientificFormula.literal(1)), 1, 1, 1);
        return new EquationSearchResult(2, rows - 4, 2, 2, List.of(zero, one), Optional.empty(), Optional.of(zero));
    }
    private static boolean legacyPattern(Object value) {
        return value instanceof RepeatedEquationValidation.Result(var model, var winner, var rank, var candidates,
                var mse, var predictions, var rejected, var alternatives) && predictions == 30;
    }
    private static double[][] inputs() {
        var x = new double[15][2];
        for (int i = 0; i < x.length; i++) { x[i][0] = i - 7; x[i][1] = i % 4; }
        return x;
    }
}
