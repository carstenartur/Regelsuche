package de.regelsuche.math.algorithms.scientific;

/** Propose omitting one column by the lowest distance correlation of midranks. */
final class RankProjection {
    private static final int LIMIT = 40;

    private RankProjection() {}

    // Conservative fixed charge for ranking, double centering, comparisons and copying.
    static long cost(int rows, int dimensions) {
        int n = Math.min(LIMIT, rows);
        return (dimensions + 1L) * (n * n * 12L + rows + 4);
    }

    private static double[] distances(double[][] x, double[] y, int field, int n) {
        double[] rank = new double[n];
        for (int i = 0; i < n; i++) {
            double a = field < 0 ? y[i] : x[i][field];
            for (int j = 0; j < n; j++) {
                double b = field < 0 ? y[j] : x[j][field];
                rank[i] += b < a ? 1 : b == a ? .5 : 0;
            }
        }
        double[] row = new double[n];
        double mean = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) row[i] += Math.abs(rank[i] - rank[j]);
            row[i] /= n;
            mean += row[i];
        }
        mean /= n;
        double[] out = new double[n * n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) out[i * n + j] = Math.abs(rank[i] - rank[j]) - row[i] - row[j] + mean;
        }
        return out;
    }

    /** Use only fitting data. The normalization of the response is common to all columns. */
    static int omit(double[][] x, double[] y) {
        if (x[0].length <= 1) return -1;
        int n = Math.min(LIMIT, y.length);
        double[] outcomes = distances(x, y, -1, n);
        int drop = 0;
        double lowest = Double.POSITIVE_INFINITY;
        for (int column = 0; column < x[0].length; column++) {
            double[] v = distances(x, y, column, n);
            double dot = 0, norm = 0;
            for (int i = 0; i < v.length; i++) {
                dot += outcomes[i] * v[i];
                norm += v[i] * v[i];
            }
            double score = norm == 0 ? 0 : dot / Math.sqrt(norm);
            if (score < lowest) {
                drop = column;
                lowest = score;
            }
        }
        return drop;
    }

    static double[][] project(double[][] x, int drop) {
        if (drop < 0) return x;
        int k = x[0].length - 1;
        double[][] reduced = new double[x.length][k];
        for (int i = 0; i < x.length; i++) {
            System.arraycopy(x[i], 0, reduced[i], 0, drop);
            System.arraycopy(x[i], drop + 1, reduced[i], drop, k - drop);
        }
        return reduced;
    }
}
