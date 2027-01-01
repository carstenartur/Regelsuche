package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Domain;
import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Study;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class GroupedFormulaSearchTest {
    private static final Domain BOX = new Domain(new double[] {-5}, new double[] {10});
    private static final long[] IDS = {0, 0, 1, 1, 2, 2, 3, 3, 4};
    private static final double[][] X = {{-3},{-2},{-1},{0},{1},{2},{3},{4},{5}};

    @Test void repeatsKeepGroupsIntactAndNeverUseTheHeldTargets() {
        var study = new Study(X, new double[] {1,2,3,4,5,6,7,8,9}, IDS, BOX, 15);
        assertEquals(6, study.folds.size());
        int[] seen = new int[9];
        for (var fold : study.folds) {
            assertTrue(fold.held().length > 0);
            for (int i : fold.held()) {
                seen[i]++;
                for (int j = 0; j < IDS.length; j++) if (IDS[i] == IDS[j]) {
                    double omitted = j + 1;
                    assertTrue(Arrays.stream(fold.train().y()).noneMatch(y -> y == omitted));
                }
            }
        }
        assertTrue(Arrays.stream(seen).allMatch(count -> count == 2));
        assertArrayEquals(GroupedFormulaSearch.partition(IDS, new Random(7)),
                GroupedFormulaSearch.partition(IDS, new Random(7)));
    }

    @Test void refitsOnEveryRowBeyondLegacySampleLimit() {
        int n = 1301;
        double[][] x = new double[n][1];
        double[] y = new double[n];
        long[] groups = new long[n];
        for (int i = 0; i < n; i++) {
            x[i][0] = i / 200.;
            groups[i] = i / 13;
            y[i] = 15 + i / 100. + (i % 7) * .001;
        }
        var result = GroupedFormulaSearch.fit(x, y, groups, BOX, 321);
        assertEquals(n, result.refitRows());
        double residual = 0;
        for (int i = 0; i < n; i++) residual += result.predict(x[i]) - y[i];
        assertEquals(0, residual, 1e-8);
        assertEquals(23, result.predict(4), .005);
        assertTrue(result.scores().stream().noneMatch(s -> s.family().startsWith("log")));
    }

    @Test void learnsProductsOfJointlyTransformedAxes() {
        double[][] x = new double[120][3];
        double[] y = new double[x.length];
        long[] groups = new long[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i] = new double[] {Math.exp(i % 10 / 3.), Math.exp(i / 10 / 3.), i % 3 - 1};
            y[i] = Math.log(x[i][0]) * Math.log(x[i][1]) + x[i][2];
            groups[i] = i;
        }
        var domain = new Domain(new double[] {.1,.1,-5}, new double[] {100,100,5});
        var result = GroupedFormulaSearch.fit(x, y, groups, domain, 99);
        assertEquals("log-quadratic", result.selected().family());
        assertEquals(3, result.predict(Math.E, Math.exp(2), 1), .01);
        assertTrue(result.formula().portableTree().isPresent());
        assertThrows(UnsupportedOperationException.class, () -> result.scores().clear());
    }

    @Test void certifiesEnvelopeAndRejectsBadPredictionInputs() {
        double[] min = {-5}, max = {10};
        var domain = new Domain(min, max);
        min[0] = 2;
        max[0] = 1;
        var result = GroupedFormulaSearch.fit(X, new double[9], IDS, domain, 3);
        assertEquals("mean", result.selected().family());
        assertEquals(0, result.predict(-5));
        assertEquals(0, result.predict(10));
        assertThrows(IllegalArgumentException.class, () -> result.predict(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> result.predict(11));
        assertThrows(IllegalArgumentException.class, () -> result.predict());
        var invalid = new SymbolicFit(List.of(ScientificFormula.input(0).log()), new double[] {1}, 0);
        assertThrows(ArithmeticException.class, () -> domain.certify(invalid));
    }

    @Test void refusesUnusableTrainingAndIntervals() {
        assertThrows(IllegalArgumentException.class, () -> new Domain(new double[0], new double[0]));
        assertThrows(IllegalArgumentException.class, () -> new Domain(new double[1], new double[2]));
        assertThrows(IllegalArgumentException.class, () -> new Domain(new double[] {1}, new double[] {0}));
        assertThrows(IllegalArgumentException.class, () -> new Domain(new double[1], new double[] {Double.NaN}));
        assertThrows(IllegalArgumentException.class, () -> new Domain(new double[17], new double[17]));
        assertThrows(IllegalArgumentException.class, () -> new Study(X, new double[8], IDS, BOX, 1));
        assertThrows(IllegalArgumentException.class, () -> new Study(X, new double[9], new long[9], BOX, 1));
        assertThrows(IllegalArgumentException.class, () -> new Study(X, new double[9], new long[8], BOX, 1));
        double[] targets = new double[9];
        targets[3] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> new Study(X, targets, IDS, BOX, 1));
    }

    @Test void rejectsWholeRecipeOnOneBadFoldAndTriesNextOnRefit() {
        var s = new Study(X, new double[9], IDS, BOX, 5);
        var invalid = new SymbolicFit(List.of(ScientificFormula.input(0).log()), new double[] {1}, 0);
        var zero = new SymbolicFit(List.of(), new double[0], 0);
        s.evaluate(new GroupedFormulaSearch.Recipe("bad", t -> invalid));
        assertTrue(s.trials.isEmpty());
        assertThrows(ArithmeticException.class, s::finish);
        s.evaluate(new GroupedFormulaSearch.Recipe("bad-refit", t -> t.x().length == 9 ? invalid : zero));
        s.surfaces();
        assertEquals("mean", s.finish().selected().family());
    }
}
