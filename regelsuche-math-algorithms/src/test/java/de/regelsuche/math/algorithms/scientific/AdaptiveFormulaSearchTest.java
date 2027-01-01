package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Recipe;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Score;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Trial;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class AdaptiveFormulaSearchTest {
    private static final Domain BOX = new Domain(new double[] {-4,-4}, new double[] {4,4});
    private static final int N = 240;
    private final double[][] x = new double[N][2];
    private final double[] y = new double[N];
    private final long[] groups = new long[N];

    AdaptiveFormulaSearchTest() {
        var random = new Random(41);
        for (int i = 0; i < N; i++) {
            double u = (i - 119.5) / 60;
            double v = 2 * random.nextDouble() - 1;
            x[i] = new double[] {u,v};
            y[i] = u < 0 ? 1 + v : 5 - 2 * v;
            groups[i] = i % 30;
        }
    }

    @Test void learnsDifferentSlopesUnderDifferentConditions() {
        var result = AdaptiveFormulaSearch.fit(x, y, groups, BOX, 18, 3);
        assertEquals(N, result.refitRows());
        assertEquals(1.75, result.predict(-1, .75), .25);
        assertEquals(3.5, result.predict(1, .75), .25);
        assertTrue(result.scores().stream().anyMatch(s -> s.family().startsWith("LOCAL/")));
        assertTrue(result.scores().stream().anyMatch(s -> s.family().startsWith("HINGE/")));
        assertTrue(result.scores().stream().anyMatch(s -> s.family().startsWith("joint-sparse/")));
        var restored = ScientificFormula.fromPortableTree(result.formula().portableTree().orElseThrow(), 2);
        for (double[] row : x) assertEquals(result.predict(row), restored.applyAsDouble(row));
        assertThrows(IllegalArgumentException.class, () -> result.predict(100, 1));
    }

    @Test void adaptiveAllocationIsReproducibleAndBounded() {
        var first = AdaptiveFormulaSearch.fit(x, y, groups, BOX, 19, 3);
        assertEquals(first.scores(), AdaptiveFormulaSearch.fit(x, y, groups, BOX, 19, 3).scores());
        long checkpoints = first.scores().stream().map(Score::family)
                .filter(name -> name.startsWith("LOCAL/") || name.startsWith("HINGE/")).count();
        assertEquals(5, checkpoints);
        assertTrue(first.scores().stream().anyMatch(s -> s.family().endsWith("/9")
                || s.family().endsWith("/12")));
        assertThrows(IllegalArgumentException.class, () -> AdaptiveFormulaSearch.fit(x, y, groups, BOX, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> AdaptiveFormulaSearch.fit(x, y, groups, BOX, 0, 7));
    }

    @Test void flatSignalStopsRatherThanSpendingEveryBlock() {
        for (var row : x) Arrays.fill(row, 2);
        Arrays.fill(y, 3);
        var fit = AdaptiveFormulaSearch.fit(x, y, groups, BOX, 9, 6);
        assertEquals(3, fit.predict(0,0));
        assertEquals("mean", fit.selected().family());
        assertFalse(fit.scores().stream().anyMatch(s -> s.family().endsWith("/6")));
    }

    @Test void pairsOppositeErrorsAndCollapsesEqualTerms() {
        var a = new SymbolicFit(List.of(ScientificFormula.input(0)), new double[] {1}, 1);
        var b = new SymbolicFit(List.of(ScientificFormula.input(0)), new double[] {-1}, 3);
        var left = new Trial(new Recipe("a", s -> a), new Score("a", 1), new double[] {-1,1,-1,1});
        var right = new Trial(new Recipe("b", s -> b), new Score("b", 1), new double[] {1,-1,1,-1});
        var pair = AdaptiveFormulaSearch.complementary(List.of(left, right), new double[2]);
        assertNotNull(pair);
        assertEquals(.5, pair.weight());
        var combined = pair.recipe().fit().apply(new Sample(x,y,BOX));
        assertEquals(2, combined.intercept);
        assertTrue(combined.terms.isEmpty());
        assertNull(AdaptiveFormulaSearch.complementary(List.of(left, left), new double[2]));
    }

    @Test void negligibleTermsAreRemovedBeforeJointRefit() {
        var a = ScientificFormula.input(0);
        var b = ScientificFormula.input(1);
        var fit = new SymbolicFit(List.of(a,b,b.multiply(b)), new double[] {1,2,1e-10}, 10);
        for (int i = 0; i < N; i++) y[i] = -4 + 3*x[i][0] - 5*x[i][1];
        var compact = AdaptiveFormulaSearch.compact(new Sample(x,y,BOX), fit);
        assertEquals(2, compact.terms.size());
        assertEquals(-4, compact.intercept, .01);
        assertEquals(-11, compact.formula().applyAsDouble(new double[] {1,2}), .02);
    }

    @Test void nonlinearBoostingIncludesJointAndEnsembleAlternatives() {
        for (int i = 0; i < N; i++) {
            double a = x[i][0], b = x[i][1];
            y[i] = a*a + b*b + Math.sin(4*a) + (a > .4 ? 1 : 0);
        }
        var result = AdaptiveFormulaSearch.fit(x,y,groups,BOX,91,2);
        assertTrue(result.scores().stream().anyMatch(s -> s.family().startsWith("blend/")));
        assertTrue(result.scores().stream().anyMatch(s -> s.family().startsWith("joint/")));
    }
}
