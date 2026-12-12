package de.regelsuche.math.algorithms.scientific;

/** Small column-pivoted QR for regressions with an implicit intercept. Input arrays are work buffers. */
final class CenteredLeastSquares {
    private CenteredLeastSquares() {
    }

    /**
     * Returns the slopes on the original scales. Every column has response.length rows.
     * Constant and numerically dependent directions receive zero slope.
     */
    static double[] solve(double[][] columns, double[] response) {
        return solve(columns, response, true);
    }

    /** Fits the same rank-revealing regression with an optional intercept. */
    static double[] solve(double[][] columns, double[] response, boolean withIntercept) {
        return solve(columns, response, withIntercept, false);
    }

    /** Rejects designs with dependent or constant columns instead of dropping an unidentifiable coefficient. */
    static double[] solveFullRank(double[][] columns, double[] response) {
        return solve(columns, response, true, true);
    }

    /** Fixed zero intercept for explicit constant columns and physical balance equations. */
    static double[] solveUncenteredFullRank(double[][] columns, double[] response) {
        return solve(columns, response, false, true);
    }

    private static double[] solve(double[][] columns, double[] response, boolean withIntercept, boolean fullRank) {
        int count = columns.length;
        double[] magnitude = new double[count];
        double[] norms = new double[count];
        int[] order = new int[count];
        for (int c = 0; c < count; c++) {
            magnitude[c] = scale(columns[c], withIntercept);
            norms[c] = Math.sqrt(dot(columns[c], columns[c]));
            if (norms[c] > 0) {
                divide(columns[c], norms[c]);
            }
            order[c] = c;
        }
        double targetScale = scale(response, withIntercept);
        double[] slopes = new double[count];
        if (targetScale == 0 && !fullRank) {
            return slopes;
        }

        double[][] upper = new double[count][count];
        double[] projected = new double[count];
        int rank = 0;
        for (int k = 0; k < count; k++) {
            int pivot = k;
            double largest = -1;
            for (int j = k; j < count; j++) {
                double[] col = columns[order[j]];
                double normSquared = dot(col, col);
                if (normSquared > largest) {
                    largest = normSquared;
                    pivot = j;
                }
            }
            // Each nonconstant column started with unit norm. Truncating the numerical rank
            // avoids huge exponents from two variables that convey the same information.
            if (largest <= 1e-20) {
                break;
            }
            int pivotColumn = order[pivot];
            order[pivot] = order[k];
            order[k] = pivotColumn;
            double[] q = columns[pivotColumn];
            upper[k][pivotColumn] = Math.sqrt(largest);
            divide(q, upper[k][pivotColumn]);
            projected[k] = dot(q, response);
            // In an uncentered full design, even the constant is an explicit column. Deflate the
            // response with the design so its large offset cannot leak back into near-dependent terms.
            if (fullRank && !withIntercept) subtractProjection(response, q, projected[k]);
            for (int j = k + 1; j < count; j++) {
                double[] v = columns[order[j]];
                double projection = dot(q, v);
                subtractProjection(v, q, projection);
                double correction = dot(q, v);
                subtractProjection(v, q, correction);
                upper[k][order[j]] = projection + correction;
            }
            rank++;
        }

        if (fullRank && rank != count) return null;
        for (int i = rank - 1; i >= 0; i--) {
            double remainder = projected[i];
            for (int j = i + 1; j < rank; j++) {
                remainder -= upper[i][order[j]] * slopes[order[j]];
            }
            slopes[order[i]] = remainder / upper[i][order[i]];
        }
        for (int i = 0; i < rank; i++) {
            int c = order[i];
            slopes[c] = (slopes[c] / norms[c]) * targetScale / magnitude[c];
        }
        return slopes;
    }

    private static double scale(double[] values, boolean center) {
        double magnitude = 0;
        for (double v : values) {
            magnitude = Math.max(magnitude, Math.abs(v));
        }
        if (magnitude == 0) {
            return 0;
        }
        if (!center) {
            divide(values, magnitude);
            return magnitude;
        }
        // Use an origin to keep exactly constant columns exactly zero after centering.
        double origin = values[0] / magnitude;
        double sum = 0;
        for (int i = 0; i < values.length; i++) {
            values[i] = values[i] / magnitude - origin;
            sum += values[i];
        }
        double mean = sum / values.length;
        for (int i = 0; i < values.length; i++) {
            values[i] -= mean;
        }
        return magnitude;
    }

    private static void divide(double[] values, double norm) {
        for (int i = 0; i < values.length; i++) {
            values[i] /= norm;
        }
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }

    private static void subtractProjection(double[] values, double[] direction, double factor) {
        for (int i = 0; i < values.length; i++) {
            values[i] -= factor * direction[i];
        }
    }
}
