package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class GraphPriorTest {
    private static double[][] inputs() {
        return IntStream.range(0, 20).mapToObj(i ->
                new double[]{0.2 * (i - 10), 0.1 * (i % 7)}).toArray(double[][]::new);
    }

    private static double[] targets(double[][] x) {
        return Arrays.stream(x).mapToDouble(row -> StrictMath.exp(row[0])).toArray();
    }

    @Test void neutralWithoutEvidence() {
        var x = inputs();
        assertSame(GraphPrior.empty(), GraphPrior.train(0, 99));
        assertEquals(0, GraphPrior.empty().trained());
        assertEquals(0, GraphPrior.empty().rank(x, targets(x)).score(ADD, EXP, null));
        var prior = GraphPrior.train(200, 39);
        assertEquals(0, prior.rank(x, new double[x.length]).score(EXP, ADD, null));
        assertEquals(0, prior.rank(x, targets(x)).score(null, null, null));
    }

    @Test void fixedSeedAndColumnPermutationGiveTheSameRanking() {
        var x = inputs();
        var y = targets(x);
        var permuted = Arrays.stream(x).map(row -> new double[]{row[1],row[0]}).toArray(double[][]::new);
        var model = GraphPrior.train(8192, 18436L);
        assertEquals(8192, model.trained());
        var a = model.rank(x, y);
        var b = GraphPrior.train(8192, 18436L).rank(permuted, y);
        for (var parent : FormulaOperator.values()) {
            double score = a.score(parent, LOG, COS);
            assertTrue(Double.isFinite(score) && score >= 0 && score <= 1);
            assertEquals(score, b.score(parent, LOG, COS));
        }
        assertEquals(a.score(ADD, EXP, null), a.score(ADD, null, EXP));
        assertEquals(a.score(MULTIPLY, SIN, COS), a.score(MULTIPLY, COS, SIN));
        assertNotEquals(a.score(SUBTRACT, MULTIPLY, null), a.score(SUBTRACT, null, MULTIPLY));
    }

    @Test void rankingIsConditionedOnTargetsAndIndependentOfLaterMutations() {
        var prior = GraphPrior.train(16384, 4444L);
        var x = inputs();
        var y = targets(x);
        var a = prior.rank(x, y);
        double exp = a.score(EXP, null, null);
        for (int i = 0; i < x.length; i++) y[i] = StrictMath.sin(x[i][0]);
        var b = prior.rank(x, y);
        assertEquals(exp, a.score(EXP, null, null));
        assertTrue(exp > b.score(EXP, null, null));
        assertTrue(b.score(SIN, null, null) > a.score(SIN, null, null));
    }

    @Test void invalidShapesCountsAndMeasurementsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> GraphPrior.train(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> GraphPrior.train(Integer.MAX_VALUE, 0));
        var p = GraphPrior.empty();
        assertThrows(IllegalArgumentException.class, () -> p.rank(new double[0][], new double[0]));
        assertThrows(IllegalArgumentException.class, () -> p.rank(inputs(), new double[1]));
        assertThrows(IllegalArgumentException.class, () -> p.rank(new double[][]{{1},{1,2}}, new double[2]));
        assertThrows(IllegalArgumentException.class, () -> p.rank(new double[][]{{Double.NaN}}, new double[1]));
        assertThrows(IllegalArgumentException.class, () -> p.rank(new double[][]{{1}}, new double[]{Double.POSITIVE_INFINITY}));
    }
}
