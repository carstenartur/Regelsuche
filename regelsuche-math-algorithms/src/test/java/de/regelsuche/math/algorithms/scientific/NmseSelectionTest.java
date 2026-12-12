package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NmseSelectionTest {
    @ParameterizedTest
    @ValueSource(doubles = {1e-250, 1, 1e250})
    void anExplicitLowerFloorResolvesAccurateLawsWithoutChangingTheDefaultRanking(double unit) {
        double[][] x = IntStream.rangeClosed(1, 8).mapToObj(i -> new double[] {i}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(row -> unit * row[0]).toArray();
        var simple = new EquationModel("simple", "biased", 1, row -> unit * (row[0] + 1e-10));
        var accurate = new EquationModel("accurate", "exact", 4, row -> unit * row[0]);
        var ranked = ModelValidation.rank(List.of(accurate, simple), x, y,
                new int[] {0, 1, 2, 3}, new int[] {4, 5, 6, 7});
        var result = result(ranked);
        var scores = ranked.stream().map(RankedEquation::selectionScore).toList();
        var relative = result.relativeErrorSelection();
        assertSame(simple, result.best().orElseThrow().model());
        assertSame(result.best().orElseThrow(), result.nmseSelection(1e-15).orElseThrow());
        assertSame(accurate, result.nmseSelection(1e-30).orElseThrow().model());
        assertSame(simple, result.best().orElseThrow().model());
        assertEquals(scores, result.ranked().stream().map(RankedEquation::selectionScore).toList());
        assertEquals(relative, result.relativeErrorSelection());
    }

    @Test void bothValidationFoldsMustHaveFiniteNonnegativeEvidence() {
        var badEdge = ranked("interior only", 1, 0, 1e-3);
        var uniform = ranked("both folds", 3, 1e-20, 1e-20);
        var unmeasured = ranked("missing", 1, Double.NaN, 0);
        var undefined = ranked("undefined", 1, 0, Double.POSITIVE_INFINITY);
        var invalid = ranked("negative loss", 1, -1, 0);
        assertSame(uniform, result(List.of(badEdge, unmeasured, undefined, invalid, uniform))
                .nmseSelection(0).orElseThrow());
        assertTrue(result(List.of(unmeasured, undefined, invalid)).nmseSelection(0).isEmpty());
    }

    @Test void aCallerChosenNumericalFloorKeepsUlpEquivalentPredictionsTied() {
        double[][] x = {{1}, {2}, {3}, {4}, {5}, {6}, {7}, {8}};
        double[] y = {1, 2, 3, 4, 5, 6, 7, 8};
        var near = new EquationModel("simple", "near", 1, row -> Math.nextUp(row[0]));
        var exact = new EquationModel("complex", "exact", 4, row -> row[0]);
        var result = result(ModelValidation.rank(List.of(exact, near), x, y,
                new int[] {0, 1, 2, 3}, new int[] {4, 5, 6, 7}));
        assertSame(near, result.nmseSelection(1e-29).orElseThrow().model());
        assertSame(exact, result.nmseSelection(0).orElseThrow().model());
    }

    @Test void theLegacyFloorReproducesTheDefaultOnNoisyResponses() {
        double[][] x = IntStream.range(0, 32).mapToObj(i -> new double[] {i / 3.0}).toArray(double[][]::new);
        double[] y = IntStream.range(0, x.length)
                .mapToDouble(i -> x[i][0] + 1.15 + (i % 2 == 0 ? 1 : -1)).toArray();
        var fixed = new EquationModel("fixed", "x0+1", 3, 0, row -> row[0] + 1);
        var fitted = new EquationModel("fitted", "x0+1.15", 3, 1, row -> row[0] + 1.15);
        int[] interior = IntStream.range(0, 16).toArray();
        int[] edge = IntStream.range(16, 32).toArray();
        var ranked = ModelValidation.rank(List.of(fixed, fitted), x, y, interior, edge);
        var parsimonious = ModelValidation.parsimonious(ranked, x, y, interior, edge);
        var result = new EquationSearchResult(1, 32, 16, 16, ranked, Optional.empty(), parsimonious);
        assertSame(fitted, result.best().orElseThrow().model());
        assertSame(result.best().orElseThrow(), result.nmseSelection(1e-15).orElseThrow());
        assertSame(fixed, result.parsimonious().orElseThrow().model());
    }

    @Test void equalScoresUseComplexityThenExpressionInsteadOfInputOrder() {
        var complex = ranked("a", 5, 0, 0);
        var later = ranked("z", 2, 0, 0);
        var earlier = ranked("a", 2, 0, 0);
        assertSame(earlier, result(List.of(complex, later, earlier)).nmseSelection(0).orElseThrow());
    }

    @Test void largeFiniteFloorsDoNotTurnOverflowedProductsIntoIncorrectTies() {
        var simpler = ranked("simple but worse", 50, 1.5e308, 1.5e308);
        var accurate = ranked("more accurate", 100, 1e308, 1e308);
        var result = result(List.of(simpler, accurate));
        // Weighted errors are 2.25e308 and 2e308, respectively, beyond the double range.
        assertSame(accurate, result.nmseSelection(1e308).orElseThrow());
        assertSame(simpler, result.nmseSelection(Double.MAX_VALUE).orElseThrow());
    }

    @Test void nmseSelectionRetainsTheDifferentPurposeOfRelativeTailSelection() {
        double[] signals = {-100, -10, -1, -.1, 0, .1, 1, 10, 100};
        double[][] x = IntStream.range(0, 18).mapToObj(i -> new double[] {signals[i % 9]}).toArray(double[][]::new);
        double[] y = Arrays.stream(x).mapToDouble(row -> row[0]).toArray();
        var offset = new EquationModel("offset", "x0+0.25", 2, row -> row[0] + .25);
        var gain = new EquationModel("gain", "1.01*x0", 2, row -> row[0] * 1.01);
        var result = result(ModelValidation.rank(List.of(offset, gain), x, y,
                IntStream.range(0, 9).toArray(), IntStream.range(9, 18).toArray()));
        assertSame(offset, result.nmseSelection(0).orElseThrow().model());
        assertSame(gain, result.relativeErrorSelection().orElseThrow().model());
    }

    @Test void invalidFloorsAreRejectedEvenWithoutCandidates() {
        var result = result(List.of());
        for (double floor : new double[] {-Double.MIN_VALUE, -1, Double.NaN,
                Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> result.nmseSelection(floor));
        }
        assertTrue(result.nmseSelection(0).isEmpty());
        assertTrue(result.nmseSelection(-0.0).isEmpty());
        assertTrue(result.nmseSelection(Double.MAX_VALUE).isEmpty());
    }

    private static RankedEquation ranked(String expression, int complexity, double interior, double edge) {
        return new RankedEquation(new EquationModel("test", expression, complexity, row -> row[0]), interior, edge, 0);
    }

    private static EquationSearchResult result(List<RankedEquation> ranked) {
        return new EquationSearchResult(1, 32, 4, 4, ranked, Optional.empty(), Optional.empty());
    }
}
