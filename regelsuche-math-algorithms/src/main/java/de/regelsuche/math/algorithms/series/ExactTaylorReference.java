package de.regelsuche.math.algorithms.series;

import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactMatrix;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactVector;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.RowOrigin;
import de.regelsuche.math.algorithms.linalg.ExactRrefSolver;
import de.regelsuche.representation.RepresentationBridge.Budget;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Independent rational oracle for small centred maps in TaylorPlan column order.
 * Uses full polynomial substitution with repeated multiplication and solves
 * the linear system exactly. Intended for verification, not the numerical path.
 */
public final class ExactTaylorReference {
    private final int n;
    private final int order;
    private final int[][] exponents;
    private final int[][] product;
    private final int[] degree;

    public ExactTaylorReference(int variables, int order) {
        TaylorPlan plan = new TaylorPlan(variables, order);
        if (plan.size() > 256) {
            throw new IllegalArgumentException("Reference limited to 256 columns");
        }
        this.n = variables;
        this.order = order;
        exponents = new int[plan.size()][];
        product = new int[plan.size()][plan.size()];
        degree = new int[plan.size()];
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < plan.size(); i++) {
            exponents[i] = plan.exponents(i);
            degree[i] = Arrays.stream(exponents[i]).sum();
            columns.put(Arrays.toString(exponents[i]), i);
        }
        int[] sum = new int[n];
        for (int i = 0; i < plan.size(); i++) {
            for (int j = 0; j < plan.size() && degree[i] + degree[j] <= order; j++) {
                for (int k = 0; k < n; k++) {
                    sum[k] = exponents[i][k] + exponents[j][k];
                }
                product[i][j] = columns.get(Arrays.toString(sum));
            }
        }
    }

    private ExactRational[] zeros() {
        ExactRational[] row = new ExactRational[degree.length];
        Arrays.fill(row, ExactRational.ZERO);
        return row;
    }

    private void check(ExactRational[][] map) {
        if (map.length != n) {
            throw new IllegalArgumentException("Expected square map");
        }
        for (ExactRational[] row : map) {
            if (row.length != degree.length || !row[0].isZero()) {
                throw new IllegalArgumentException("Expected centred map of matching order");
            }
        }
    }

    private ExactRational[] multiply(ExactRational[] a, ExactRational[] b, int limit) {
        ExactRational[] result = zeros();
        for (int i = 0; i < a.length && degree[i] < limit; i++) {
            if (!a[i].isZero()) {
                for (int j = 1; j < b.length && degree[i] + degree[j] <= limit; j++) {
                    if (!b[j].isZero()) {
                        int column = product[i][j];
                        result[column] = result[column].add(a[i].multiply(b[j]));
                    }
                }
            }
        }
        return result;
    }

    public ExactRational[][] compose(ExactRational[][] outer, ExactRational[][] inner) {
        check(outer);
        check(inner);
        return substitute(outer, inner, order);
    }

    private ExactRational[][] substitute(ExactRational[][] outer, ExactRational[][] inner, int limit) {
        ExactRational[][] result = new ExactRational[n][];
        Arrays.setAll(result, i -> zeros());
        for (int j = 1; j < degree.length && degree[j] <= limit; j++) {
            ExactRational[] term = null;
            for (int i = 0; i < n; i++) {
                if (outer[i][j].isZero()) {
                    continue;
                }
                if (term == null) {
                    term = zeros();
                    term[0] = ExactRational.ONE;
                    for (int v = 0; v < n; v++) {
                        for (int p = 0; p < exponents[j][v]; p++) {
                            term = multiply(term, inner[v], limit);
                        }
                    }
                }
                for (int c = 1; c < degree.length && degree[c] <= limit; c++) {
                    if (!term[c].isZero()) {
                        result[i][c] = result[i][c].add(outer[i][j].multiply(term[c]));
                    }
                }
            }
        }
        return result;
    }

    /** Solve successive homogeneous residuals with the same exact inverse. */
    public ExactRational[][] invert(ExactRational[][] map) {
        check(map);
        ExactRational[][] inverse = linearInverse(map);
        for (int d = 2; d <= order; d++) {
            ExactRational[][] residual = substitute(map, inverse, d);
            for (int c = 1; c < degree.length; c++) {
                if (degree[c] == d) {
                    for (int i = 0; i < n; i++) {
                        for (int j = 0; j < n; j++) {
                            inverse[i][c] = inverse[i][c].subtract(inverse[i][j + 1].multiply(residual[j][c]));
                        }
                    }
                }
            }
        }
        return inverse;
    }

    private ExactRational[][] linearInverse(ExactRational[][] map) {
        List<List<Rational>> rows = new ArrayList<>();
        List<RowOrigin> origins = new ArrayList<>();
        List<String> names = new ArrayList<>();
        ExactRational[][] result = new ExactRational[n][];
        for (int i = 0; i < n; i++) {
            result[i] = zeros();
            rows.add(Arrays.stream(map[i], 1, n + 1).map(Rational::fromExact).toList());
            origins.add(new RowOrigin(i, "Taylor linear row " + i));
            names.add("x" + i);
        }
        ExactMatrix matrix = new ExactMatrix(rows);
        ExactRrefSolver solver = new ExactRrefSolver();
        for (int j = 0; j < n; j++) {
            int column = j;
            ExactVector unit = new ExactVector(IntStream.range(0, n)
                    .mapToObj(i -> i == column ? Rational.ONE : Rational.ZERO).toList());
            var solve = solver.solveCoefficients(matrix, unit, names, origins, new Budget(1_000_000));
            var reduction = solve.reduction().orElseThrow(() -> new ArithmeticException(solve.detailCode()));
            if (reduction.coefficientRank() != n) {
                throw new ArithmeticException("Singular linear part");
            }
            var values = reduction.particularSolution().orElseThrow().values();
            for (int i = 0; i < n; i++) {
                result[i][j + 1] = values.get(i).exactValue();
            }
        }
        return result;
    }
}
