package de.regelsuche.measurement;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.Objects;

/** Exact effective resistance between selected vertices of a small undirected conductance network. */
public final class EffectiveResistance {
    /** Dense elimination uses quadratic storage and cubic integer-arithmetic work. */
    public static final int MAX_VERTICES = 64;

    private EffectiveResistance() {}

    /**
     * Returns the largest pairwise effective resistance between the distinct supplied terminals.
     * A single terminal gives zero. Other components, including isolated unused vertices, have no effect.
     * Off-diagonal entries of the Laplacian are minus the integer conductances and each row sums to zero.
     * Throws IllegalArgumentException for a malformed Laplacian, invalid terminals, or disconnected terminals.
     */
    public static Fraction maximum(int[][] laplacian, int[] terminals) {
        int[][] graph = checkedLaplacian(laplacian);
        int[] selected = checkedTerminals(terminals, graph.length);
        if (selected.length == 1) return new Fraction(BigInteger.ZERO, BigInteger.ONE);

        int[] vertices = component(graph, selected[0]);
        int[] reducedIndex = new int[graph.length];
        Arrays.fill(reducedIndex, -1);
        // Ground the first terminal; the remaining component vertices index the grounded inverse.
        for (int k = 1; k < vertices.length; k++) reducedIndex[vertices[k]] = k - 1;
        for (int i = 1; i < selected.length; i++) {
            if (reducedIndex[selected[i]] < 0) throw new IllegalArgumentException("Terminals are disconnected");
        }

        int dimension = vertices.length - 1;
        BigInteger[][] augmented = new BigInteger[dimension][2 * dimension];
        for (int i = 0; i < dimension; i++) {
            Arrays.fill(augmented[i], BigInteger.ZERO);
            for (int j = 0; j < dimension; j++) {
                augmented[i][j] = BigInteger.valueOf(graph[vertices[i+1]][vertices[j+1]]);
            }
            augmented[i][dimension + i] = BigInteger.ONE;
        }
        BigInteger determinant = fractionFreeInverse(augmented);
        BigInteger maximum = BigInteger.ZERO;
        for (int a = 1; a < selected.length; a++) {
            int i = reducedIndex[selected[a]];
            maximum = maximum.max(augmented[i][dimension + i]); // pair with ground
            for (int b = 1; b < a; b++) {
                int j = reducedIndex[selected[b]];
                BigInteger contrast = augmented[i][dimension + i].add(augmented[j][dimension + j])
                        .subtract(augmented[i][dimension + j].shiftLeft(1));
                maximum = maximum.max(contrast);
            }
        }
        return new Fraction(maximum, determinant);
    }

    private static int[][] checkedLaplacian(int[][] source) {
        Objects.requireNonNull(source, "laplacian");
        int n = source.length;
        if (n == 0 || n > MAX_VERTICES) throw new IllegalArgumentException("Supply 1 to " + MAX_VERTICES + " vertices");
        int[][] graph = new int[n][];
        for (int i = 0; i < n; i++) {
            if (source[i] == null || source[i].length != n) throw new IllegalArgumentException("Laplacian must be square");
            graph[i] = source[i].clone();
        }
        for (int i = 0; i < n; i++) {
            long sum = 0;
            for (int j = 0; j < n; j++) {
                int entry = graph[i][j];
                if (i != j && (entry > 0 || entry != graph[j][i])) {
                    throw new IllegalArgumentException("Expected symmetric nonpositive off-diagonal entries");
                }
                sum += entry;
            }
            if (sum != 0) throw new IllegalArgumentException("Laplacian row sums must be zero");
        }
        return graph;
    }

    private static int[] checkedTerminals(int[] source, int vertexCount) {
        Objects.requireNonNull(source, "terminals");
        if (source.length == 0 || source.length > vertexCount) throw new IllegalArgumentException("Invalid terminal count");
        int[] selected = source.clone();
        boolean[] seen = new boolean[vertexCount];
        for (int v : selected) {
            if (v < 0 || v >= vertexCount || seen[v]) throw new IllegalArgumentException("Invalid or repeated terminal");
            seen[v] = true;
        }
        return selected;
    }

    private static int[] component(int[][] graph, int ground) {
        boolean[] seen = new boolean[graph.length];
        int[] vertices = new int[graph.length];
        vertices[0] = ground;
        seen[ground] = true;
        int count = 1;
        for (int i = 0; i < count; i++) {
            for (int j = 0; j < graph.length; j++) {
                if (!seen[j] && graph[vertices[i]][j] < 0) {
                    seen[j] = true;
                    vertices[count++] = j;
                }
            }
        }
        return Arrays.copyOf(vertices, count);
    }

    /** Fraction-free Gauss-Jordan on [A|I]. The grounded component is SPD and all leading pivots are positive. */
    private static BigInteger fractionFreeInverse(BigInteger[][] m) {
        BigInteger previous = BigInteger.ONE;
        for (int k = 0; k < m.length; k++) {
            BigInteger pivot = m[k][k];
            for (int i = 0; i < m.length; i++) {
                if (i == k) continue;
                BigInteger factor = m[i][k];
                for (int j = 0; j < m[i].length; j++) {
                    if (j != k) m[i][j] = pivot.multiply(m[i][j]).subtract(factor.multiply(m[k][j])).divide(previous);
                }
                m[i][k] = BigInteger.ZERO;
            }
            previous = pivot;
        }
        return previous;
    }
}
