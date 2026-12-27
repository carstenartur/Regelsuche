package de.regelsuche.math.algorithms.series;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.scalar.ExactRational;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class TaylorPlanTest {
    @Test
    void catalanInverseMatchesRationalCoefficientsExactly() {
        // y = 2x - x² gives x = 1 - sqrt(1-y).
        TaylorPlan plan = new TaylorPlan(1, 16);
        double[][] map = new double[1][plan.size()];
        map[0][1] = 2;
        map[0][2] = -1;
        double[] actual = plan.invert(map)[0];
        ExactRational expected = ExactRational.ONE.divide(ExactRational.integer(2));
        for (int k = 1; k <= 16; k++) {
            assertEquals(expected, ExactRational.fromDecimal(new BigDecimal(actual[k])));
            expected = expected.multiply(ExactRational.integer(2 * k - 1))
                    .divide(ExactRational.integer(2 * k + 2));
        }
    }

    @Test
    void pivotPermutationAndMixedDyadicTermsAreExact() {
        // u=2y, v=x/2+xy, so x = 2v/(1+u), y=u/2.
        TaylorPlan plan = new TaylorPlan(2, 12);
        double[][] map = new double[2][plan.size()];
        map[0][2] = 2;
        map[1][1] = 0.5;
        map[1][4] = 1;
        double[][] inverse = plan.invert(map);
        for (int j = 0; j < plan.size(); j++) {
            int[] p = plan.exponents(j);
            assertEquals(p[1] == 1 ? (p[0] % 2 == 0 ? 2 : -2) : 0, inverse[0][j]);
            assertEquals(j == 1 ? 0.5 : 0, inverse[1][j]);
        }
        checkIdentity(plan.compose(map, inverse), 0);
        checkIdentity(plan.compose(inverse, map), 0);
    }

    @Test
    void threeVariableRationalReferenceBeyondDyadicCoefficients() {
        // u=x, v=y, w=(3+x+y)z. The inverse z=w/(3+u+v)
        // has coefficient (-1)^(i+j) * binomial(i+j,i) / 3^(i+j+1).
        TaylorPlan plan = new TaylorPlan(3, 8);
        double[][] map = new double[3][plan.size()];
        map[0][1] = 1;
        map[1][2] = 1;
        map[2][3] = 3;
        for (int j = 4; j < plan.size(); j++) {
            int[] p = plan.exponents(j);
            if (p[2] == 1 && p[0] + p[1] == 1) {
                map[2][j] = 1;
            }
        }
        double[][] inverse = plan.invert(map);
        ExactTaylorReference oracle = new ExactTaylorReference(3, 8);
        ExactRational[][] rational = exactMap(map);
        ExactRational[][] exact = oracle.invert(rational);
        checkExactIdentity(oracle.compose(rational, exact));
        checkExactIdentity(oracle.compose(exact, rational));
        for (int j = 0; j < plan.size(); j++) {
            int[] p = plan.exponents(j);
            if (p[2] != 1) {
                assertEquals(0.0, inverse[2][j]);
                continue;
            }
            int n = p[0] + p[1];
            long binomial = 1;
            for (int k = 1; k <= p[0]; k++) {
                binomial = binomial * (n - k + 1) / k;
            }
            ExactRational expected = ExactRational.integer(n % 2 == 0 ? binomial : -binomial)
                    .divide(ExactRational.integer(3).pow(n + 1));
            assertEquals(expected, exact[2][j]);
            ExactRational actual = ExactRational.fromDecimal(new BigDecimal(inverse[2][j]));
            ExactRational error = actual.subtract(expected).abs().divide(expected.abs());
            assertTrue(error.compareTo(ExactRational.ONE.divide(ExactRational.integer(1L << 48))) < 0);
        }
    }

    private static ExactRational[][] exactMap(double[][] map) {
        return Arrays.stream(map).map(row -> Arrays.stream(row)
                .mapToObj(x -> ExactRational.fromDecimal(new BigDecimal(x)))
                .toArray(ExactRational[]::new)).toArray(ExactRational[][]::new);
    }

    private static void checkExactIdentity(ExactRational[][] map) {
        for (int i = 0; i < map.length; i++) {
            for (int j = 0; j < map[i].length; j++) {
                assertEquals(j == i + 1 ? ExactRational.ONE : ExactRational.ZERO, map[i][j]);
            }
        }
    }

    @Test
    void exactDenseInverseAndSingularRejection() {
        TaylorPlan plan = new TaylorPlan(3, 5);
        ExactTaylorReference oracle = new ExactTaylorReference(3, 5);
        double[][] map = new double[3][plan.size()];
        assertThrows(ArithmeticException.class, () -> oracle.invert(exactMap(map)));
        Random random = new Random(3423);
        for (int i = 0; i < map.length; i++) {
            for (int j = 1; j < plan.size(); j++) {
                map[i][j] = (random.nextInt(7) - 3) / 16.0;
            }
            map[i][i + 1] += 1;
        }
        ExactRational[][] f = exactMap(map);
        ExactRational[][] g = oracle.invert(f);
        checkExactIdentity(oracle.compose(f, g));
        checkExactIdentity(oracle.compose(g, f));
        double[][] numeric = plan.invert(map);
        for (int i = 0; i < map.length; i++) {
            for (int j = 0; j < plan.size(); j++) {
                assertEquals(g[i][j].toBigDecimal(java.math.MathContext.DECIMAL128).doubleValue(),
                        numeric[i][j], 1e-13);
            }
        }
    }

    @Test
    void bothCompositionsAndWorkspaceReuse() {
        Random random = new Random(423);
        for (int n = 1; n <= 5; n++) {
            for (int k : new int[]{1, 2, 4, 6}) {
                TaylorPlan plan = new TaylorPlan(n, k);
                TaylorPlan.Workspace scratch = plan.workspace();
                for (int trial = 0; trial < 4; trial++) {
                    double[][] f = new double[n][plan.size()];
                    for (int i = 0; i < n; i++) {
                        for (int j = 1; j < plan.size(); j++) {
                            f[i][j] = (random.nextDouble() - 0.5) * 0.125;
                        }
                        f[i][i + 1] += 1;
                    }
                    double[][] g = scratch.invert(f);
                    assertTrue(Arrays.deepEquals(g, plan.invert(f)));
                    checkIdentity(plan.compose(f, g), 1e-12);
                    checkIdentity(plan.compose(g, f), 1e-12);
                }
            }
        }
    }

    private static void checkIdentity(double[][] map, double tolerance) {
        for (int i = 0; i < map.length; i++) {
            for (int j = 0; j < map[i].length; j++) {
                assertEquals(j == i + 1 ? 1 : 0, map[i][j], tolerance);
            }
        }
    }

    @Test
    void rejectsUnsupportedInputsAndKeepsPlanImmutable() {
        assertThrows(IllegalArgumentException.class, () -> new TaylorPlan(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new TaylorPlan(32, 8));
        TaylorPlan plan = new TaylorPlan(2, 1);
        plan.exponents(1)[0] = 99;
        assertArrayEquals(new int[]{1, 0}, plan.exponents(1));
        assertThrows(ArithmeticException.class, () -> plan.invert(new double[][]{{0,1,2},{0,2,4}}));
        assertThrows(ArithmeticException.class, () -> plan.invert(new double[][]{{0,1,0},{0,0,Double.NaN}}));
        assertThrows(IllegalArgumentException.class, () -> plan.invert(new double[][]{{1,1,0},{0,0,1}}));
        assertThrows(IllegalArgumentException.class, () -> plan.invert(new double[1][3]));
        assertThrows(IllegalArgumentException.class, () -> plan.invert(new double[2][4]));
    }
}
