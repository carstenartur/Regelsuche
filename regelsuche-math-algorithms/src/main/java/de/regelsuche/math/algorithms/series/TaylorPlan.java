package de.regelsuche.math.algorithms.series;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable plan for composition and formal inversion of centred square maps.
 * Rows are outputs. Columns are ordinary Taylor coefficients (derivative divided
 * by multi-index factorial), in graded descending lexicographic order.
 * Translate input and output origins separately. No global cache.
 */
public final class TaylorPlan {
    private final int variables;
    private final int order;
    private final int[][] powers;
    private final int[] start;
    private final int[][] pairs;
    private final int[] degrees;
    private final int[][] offsets;
    private final int[] left;
    private final int[] right;

    /** Dense workspace is quadratic in the number of coefficients. */
    public TaylorPlan(int variables, int order) {
        if (variables < 1 || variables > 32 || order < 1 || order > 64) {
            throw new IllegalArgumentException("Expected 1..32 variables and order 1..64");
        }
        int count = 1;
        for (int k = 1; k <= order; k++) {
            count = count * (variables + k) / k;
            if (count > 2048) {
                throw new IllegalArgumentException("Dense plan exceeds 2048 coefficients");
            }
        }
        this.variables = variables;
        this.order = order;
        start = new int[order + 2];
        List<int[]> indices = new ArrayList<>(count);
        for (int k = 0; k <= order; k++) {
            start[k] = indices.size();
            enumerate(indices, new int[variables], 0, k);
        }
        start[order + 1] = count;
        powers = indices.toArray(int[][]::new);
        degrees = new int[count];
        offsets = new int[count][];
        left = new int[count];
        right = new int[count];
        pairs = new int[count][];
        compile();
    }

    private static void enumerate(List<int[]> indices, int[] p, int i, int degree) {
        if (i == p.length - 1) {
            p[i] = degree;
            indices.add(p.clone());
            return;
        }
        for (int k = degree; k >= 0; k--) {
            p[i] = k;
            enumerate(indices, p, i + 1, degree - k);
        }
    }

    private record Key(int[] powers) {
        @Override public int hashCode() { return Arrays.hashCode(powers); }
        @Override public boolean equals(Object obj) {
            return obj instanceof Key other && Arrays.equals(powers, other.powers);
        }
    }

    private void compile() {
        Map<Key, Integer> index = new HashMap<>();
        for (int i = 0; i < size(); i++) {
            index.put(new Key(powers[i]), i);
        }
        int[] buffer = new int[2 * size()];
        int[] remainder = new int[variables];
        Key key = new Key(remainder);
        Arrays.fill(degrees, 1, start[2], 1);
        for (int degree = 2; degree <= order; degree++) {
            int split = cheapestSplit(degree);
            for (int m = start[degree]; m < start[degree + 1]; m++) {
                degrees[m] = degree;
                offsets[m] = new int[degree + 1];
                int n = 0;
                for (int k = 1; k < degree; k++) {
                    offsets[m][k] = n;
                    for (int i = start[k]; i < start[k + 1]; i++) {
                        if (difference(powers[m], powers[i], remainder)) {
                            int j = index.get(key);
                            buffer[n++] = i;
                            buffer[n++] = j;
                            if (k == split && left[m] == 0) {
                                left[m] = i;
                                right[m] = j;
                            }
                        }
                    }
                }
                offsets[m][degree] = n;
                pairs[m] = Arrays.copyOf(buffer, n);
            }
        }
    }

    // All lower monomials already exist. For a split a+b=d the two factors
    // start at orders a and b. Count only pairs surviving truncation.
    private int cheapestSplit(int degree) {
        long best = Long.MAX_VALUE;
        int split = 1;
        for (int a = 1; a <= degree / 2; a++) {
            int b = degree - a;
            long cost = 0;
            for (int i = a; i <= order - b; i++) {
                cost += (long) (start[i + 1] - start[i]) * (start[order - i + 1] - start[b]);
            }
            if (cost < best) {
                best = cost;
                split = a;
            }
        }
        return split;
    }

    private static boolean difference(int[] a, int[] b, int[] result) {
        for (int i = 0; i < a.length; i++) {
            result[i] = a[i] - b[i];
            if (result[i] < 0) {
                return false;
            }
        }
        return true;
    }

    public int size() { return powers.length; }
    public int[] exponents(int column) { return powers[column].clone(); }

    /** Returns outer(inner(x)), discarding all terms above the plan order. */
    public double[][] compose(double[][] outer, double[][] inner) {
        check(inner);
        return evaluate(outer, inner, workspace());
    }

    /** Inverts a map with nonsingular linear part, using partial pivoting.
     * Callers should check residuals for poorly conditioned maps. */
    public double[][] invert(double[][] map) {
        return workspace().invert(map);
    }

    /** One reusable scratch area per caller. Never share across concurrent calls. */
    public Workspace workspace() {
        return new Workspace();
    }

    public final class Workspace {
        private final double[][] products = new double[size()][];

        private Workspace() {
            for (int i = start[2]; i < size(); i++) {
                products[i] = new double[size()];
            }
        }

        /** Each result is independent of this workspace and of later calls. */
        public double[][] invert(double[][] map) {
            try {
                return evaluate(map, null, this);
            } finally {
                Arrays.fill(products, 1, start[2], null);
            }
        }
    }

    private double[][] evaluate(double[][] outer, double[][] inner, Workspace scratch) {
        check(outer);
        boolean inverse = inner == null;
        double[][] result = new double[variables][size()];
        double[][] linear = inverse ? inverseLinear(outer) : outer;
        double[][] products = scratch.products;
        for (int i = 0; i < variables; i++) {
            products[i + 1] = inverse ? result[i] : inner[i];
            if (inverse) {
                System.arraycopy(linear[i], 0, result[i], 1, variables);
            }
        }
        double[] rhs = new double[variables];
        for (int k = inverse ? 2 : 1; k <= order; k++) {
            for (int c = start[k]; c < start[k + 1]; c++) {
                fillProducts(products, k, c);
                if (inverse) {
                    residual(outer, products, c, start[k + 1], rhs);
                    applyInverse(linear, rhs, result, c);
                } else {
                    composeColumn(outer, products, c, start[k + 1], result);
                }
            }
        }
        check(result);
        return result;
    }

    private void fillProducts(double[][] products, int k, int c) {
        // Both factors have zero constant, so only completed orders
        // below k are read. Each monomial is shared across all rows.
        for (int m = start[2]; m < start[k + 1]; m++) {
            int a = left[m];
            int b = right[m];
            products[m][c] = convolution(products[a], products[b], pairs[c],
                    offsets[c][degrees[a]], offsets[c][k - degrees[b] + 1]);
        }
    }

    private void residual(double[][] outer, double[][] products, int c, int end, double[] rhs) {
        for (int i = 0; i < variables; i++) {
            rhs[i] = -coefficient(outer[i], products, c, start[2], end);
        }
    }

    private void composeColumn(double[][] outer, double[][] products, int c, int end, double[][] result) {
        for (int i = 0; i < variables; i++) {
            result[i][c] = coefficient(outer[i], products, c, 1, end);
        }
    }

    private static double coefficient(double[] row, double[][] products, int c, int from, int to) {
        double sum = 0;
        for (int j = from; j < to; j++) {
            sum += row[j] * products[j][c];
        }
        return sum;
    }

    private void applyInverse(double[][] linear, double[] rhs, double[][] result, int c) {
        for (int i = 0; i < variables; i++) {
            for (int j = 0; j < variables; j++) {
                result[i][c] += linear[i][j] * rhs[j];
            }
        }
    }

    private static double convolution(double[] a, double[] b, int[] terms, int from, int to) {
        double sum = 0;
        for (int i = from; i < to; i += 2) {
            sum += a[terms[i]] * b[terms[i + 1]];
        }
        return sum;
    }

    private void check(double[][] map) {
        if (map.length != variables) {
            throw new IllegalArgumentException("Wrong number of components");
        }
        for (double[] row : map) {
            if (row.length != size() || row[0] != 0) {
                throw new IllegalArgumentException("Expected centred map of matching order");
            }
            for (double value : row) {
                if (!Double.isFinite(value)) {
                    throw new ArithmeticException("Non-finite coefficient");
                }
            }
        }
    }

    private double[][] inverseLinear(double[][] map) {
        double[][] a = new double[variables][2 * variables];
        for (int i = 0; i < variables; i++) {
            System.arraycopy(map[i], 1, a[i], 0, variables);
            a[i][variables + i] = 1;
        }
        for (int k = 0; k < variables; k++) {
            int pivot = k;
            for (int i = k + 1; i < variables; i++) {
                if (Math.abs(a[i][k]) > Math.abs(a[pivot][k])) {
                    pivot = i;
                }
            }
            double[] row = a[pivot];
            a[pivot] = a[k];
            a[k] = row;
            double scale = row[k];
            if (scale == 0) {
                throw new ArithmeticException("Singular linear part");
            }
            for (int j = k; j < row.length; j++) {
                row[j] /= scale;
            }
            for (int i = 0; i < variables; i++) {
                if (i != k) {
                    double factor = a[i][k];
                    for (int j = k; j < row.length; j++) {
                        a[i][j] -= factor * row[j];
                    }
                }
            }
        }
        for (int i = 0; i < variables; i++) {
            a[i] = Arrays.copyOfRange(a[i], variables, 2 * variables);
        }
        return a;
    }
}
