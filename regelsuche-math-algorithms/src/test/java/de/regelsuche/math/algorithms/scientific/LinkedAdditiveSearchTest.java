package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LinkedAdditiveSearchTest {
    private record Pair(EquationModel free, EquationModel linked) {}

    @Test
    void learnsSignedIntegerWeightsWithTwoIndependentAmplitudesAndZeroOffset() {
        var random = new Random(916771L);
        double[][] x = points(random, 270, 5);
        double[] y = Arrays.stream(x).mapToDouble(r -> coupled(r) + random.nextDouble(-1e-7, 1e-7)).toArray();
        var pairs = new ArrayList<Pair>();
        var candidates = SparseAdditiveSearch.fit(x, y, (free, linked) -> pairs.add(new Pair(free, linked)));
        var pair = pairs.stream().filter(p -> p.linked.fittedParameterCount() == 2
                && p.linked.expression().contains("(2*x0-3*x1+x2)")
                && p.linked.expression().contains("(x3+x4)")).findFirst().orElseThrow();
        assertTrue(candidates.stream().anyMatch(m -> m == pair.free));
        assertTrue(candidates.stream().anyMatch(m -> m == pair.linked));
        assertEquals("linked_additive", pair.linked.family());
        for (double[] row : points(random, 65, 5)) {
            assertEquals(coupled(row), pair.linked.predict(row), 2e-7);
        }
        assertEquals(0, pair.linked.predict(new double[5]));
    }

    @Test
    void canTieAnInterceptToASlopeWithAnIndependentThirdTerm() {
        var random = new Random(104192L);
        double[][] x = points(random, 170, 2);
        double[] y = Arrays.stream(x).mapToDouble(r -> 0.237817 * (2 - 3 * r[0]) + 19.8281 * r[1]).toArray();
        var model = SparseAdditiveSearch.fit(x, y).stream()
                .filter(m -> m.family().equals("linked_additive") && m.fittedParameterCount() == 2
                        && m.expression().contains("(3*x0-2)")).findFirst().orElseThrow();
        assertEquals(0.237817 * (2 - 93) + 19.8281 * 8, model.predict(new double[] {31, 8}), 1e-10);
    }

    @Test
    void aPlausibleButFalseNearTieRetainsItsFreeModelForIndependentRejection() {
        var random = new Random(123852L);
        double[][] x = points(random, 170, 2);
        double[] y = Arrays.stream(x).mapToDouble(r -> 1.57 * r[0] + 3.141 * r[1]).toArray();
        var pairs = new ArrayList<Pair>();
        SparseAdditiveSearch.fit(x, y, (free, linked) -> pairs.add(new Pair(free, linked)));
        var pair = pairs.stream().filter(p -> p.linked.fittedParameterCount() == 1
                && p.linked.expression().contains("(x0+2*x1)"))
                .min(Comparator.comparingInt(p -> p.free.complexity())).orElseThrow();
        double[] unseen = {-20, 10};
        double expected = 1.57 * unseen[0] + 3.141 * unseen[1];
        assertEquals(expected, pair.free.predict(unseen), 1e-11);
        assertEquals(0.0, pair.linked.predict(unseen));
        assertTrue(Math.abs(expected - pair.linked.predict(unseen)) > .009);
    }

    @Test
    void independentCoefficientBlocksExcludeUnrelatedOrNonfiniteRatios() {
        assertTrue(CoefficientBlocks.candidates(new double[]{1.0, Math.PI, Math.sqrt(2)}).isEmpty());
        assertTrue(CoefficientBlocks.candidates(new double[]{1, Double.POSITIVE_INFINITY}).isEmpty());
        var path = CoefficientBlocks.candidates(new double[]{0.873, -2 * 0.873, 72.31, 72.31 * 3});
        assertFalse(path.isEmpty());
        assertTrue(Arrays.deepEquals(new int[][]{{1, -2, 0, 0}, {0, 0, 1, 3}}, path.getLast()));
    }

    private static double[][] points(Random random, int n, int dimensions) {
        double[][] x = new double[n][dimensions];
        for (double[] row : x) Arrays.setAll(row, axis -> random.nextDouble(-2, 2));
        return x;
    }

    private static double coupled(double[] x) {
        return 0.378726 * (2 * x[0] - 3 * x[1] + x[2]) + 15.372 * (x[3] + x[4]);
    }
}
