package de.regelsuche.math.algorithms.scientific;

/** Rows that identify the inverse response y/m(x). Every row still constrains the forward formula. */
final class CoordinateFactorRows {
    private static final int MIN_IDENTIFYING_ROWS = 24;
    private final int[] indices;

    private CoordinateFactorRows(int[] indices) {
        this.indices = indices;
    }

    static CoordinateFactorRows from(double[] y, double[] factor) {
        if (factor == null) return null;
        int count = 0;
        for (int i = 0; i < y.length; i++) {
            if (!Double.isFinite(factor[i])) return null;
            if (factor[i] != 0) count++;
            else if (y[i] != 0) return null;
        }
        if (count < MIN_IDENTIFYING_ROWS) return null;
        if (count == y.length) return new CoordinateFactorRows(null);
        int[] indices = new int[count];
        int next = 0;
        for (int i = 0; i < y.length; i++) if (factor[i] != 0) indices[next++] = i;
        return new CoordinateFactorRows(indices);
    }

    boolean complete() { return indices == null; }

    double[] select(double[] values) {
        if (complete()) return values;
        double[] selected = new double[indices.length];
        for (int i = 0; i < indices.length; i++) selected[i] = values[indices[i]];
        return selected;
    }
}
