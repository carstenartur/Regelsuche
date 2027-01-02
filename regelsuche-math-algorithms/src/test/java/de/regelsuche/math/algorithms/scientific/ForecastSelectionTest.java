package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ForecastSelectionTest {
    private static final ForecastSelection.Scores SCORE = new ForecastSelection.Scores(1, 1, 2);

    @Test void refitsSlopeAndOffsetOnEveryTrainingPartition() {
        var a = ForecastSelection.refit(0, SCORE, new double[]{0,1,2,3,4,5}, new double[]{2,5,8,11,14,17});
        assertEquals(9, a.refits());
        assertEquals(0, a.crossValidation(), 1e-12);
        assertEquals(Math.sqrt(364.0 / 6), a.instability(), 1e-12);
    }

    @Test void heldOutlierCannotBeFitAway() {
        var a = ForecastSelection.refit(0, SCORE, new double[6], new double[]{0,0,0,0,0,6});
        assertEquals(Math.sqrt(7.5), a.crossValidation(), 1e-12);
        assertEquals(Math.sqrt(1.5), a.instability(), 1e-12);
    }

    @Test void smallSamplesHaveNoFabricatedRefits() {
        var a = ForecastSelection.refit(0, SCORE, new double[3], new double[3]);
        assertEquals(0, a.refits());
        assertEquals(1, a.crossValidation());
    }

    @Test void nearDuplicatesShareOnePlaceWithoutLosingTheOriginalPool() {
        var all = List.of(SCORE, SCORE, SCORE);
        var values = Map.of(0, new double[]{1,2,3,4}, 1, new double[]{1,2,3,4.0001},
                2, new double[]{1,2,3,5});
        var result = ForecastSelection.assess(all, values.get(0), values::get, EquationSearchDeadline.unlimited());
        assertEquals(List.of(0, 2), result.stream().map(ForecastSelection.Assessment::index).toList());
        assertEquals(3, all.size());
    }

    @Test void independentTaskErrorsDetermineTheLearnedPreference() {
        var a = new ForecastSelection.Assessment(0, 1, 2, 1, 0, 1, 9);
        var b = new ForecastSelection.Assessment(1, 2, 1, 1, 0, 1, 9);
        var choices = List.of(a, b);
        var first = new ForecastSelection.Task(choices, List.of(1.0, 2.0));
        var second = new ForecastSelection.Task(choices, List.of(2.0, 1.0));
        assertEquals(a, ForecastSelection.learn(List.of(first)).choose(choices).orElseThrow());
        assertEquals(b, ForecastSelection.learn(List.of(second)).choose(choices).orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> ForecastSelection.learn(List.of()));
    }

    @Test void standardDiscoveryDescribesEverySuppliedObservation() {
        var rows = new double[72][1];
        var y = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            rows[i][0] = i / 72.0;
            y[i] = rows[i][0] * 2 + Math.sin(i) / 10;
        }
        var result = ScientificSearch.builder().build().discover(rows, y);
        assertSame(result.leaders().bestKnown().orElseThrow().formula(), result.bestFormula().orElseThrow());
        assertTrue(result.leaders().forecast().isPresent());
        assertTrue(result.leaders().assessments().stream().anyMatch(a -> a.refits() == 9));
    }

    @Test void suppliedLabelsCanChooseAnEntirelyDifferentFormula() {
        var x = new double[][]{{1}, {2}, {3}, {4}};
        var book = new FormulaLeaders.Book(x, new double[]{1,2,3,4}, null, v -> v);
        var input = ScientificFormula.input(0);
        var other = input.multiply(input);
        book.offer("original", input, 0);
        book.offer("alternative", other, 5);
        var leaders = book.snapshot();
        var fit = leaders.bestOn(x, new double[]{2,8,18,32}, v -> 2*v).orElseThrow();
        assertSame(other, fit.candidate().formula());
        assertEquals(0, fit.rmse());
        assertSame(input, leaders.bestKnown().orElseThrow().formula());
        assertThrows(IllegalArgumentException.class, () -> leaders.bestOn(x, new double[0], v -> v));
    }
}
