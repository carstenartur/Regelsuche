package de.regelsuche.math.algorithms.sequence;

/** Coefficients of the winding determinant from its rank-one logarithmic derivative. */
final class WindingLogDerivative {
    private final int width;
    private final int[] rows;
    private final SmallPrimeFactorials field;
    private final int[] begin;
    private final int[] end;
    private final int runs;

    WindingLogDerivative(int width, int[] rows, SmallPrimeFactorials field) {
        this.width = width;
        this.rows = rows;
        this.field = field;
        begin = new int[rows.length];
        end = new int[rows.length];
        int count = 0;
        for (int i = 0; i < rows.length; i++) {
            if (i == 0 || rows[i] != rows[i - 1] + 1) begin[count++] = rows[i];
            end[count - 1] = rows[i];
        }
        runs = count;
    }

    int[] coefficients(int order) {
        int[] det = new int[order + 1];
        det[0] = 1;
        int[][] weights = new int[order + 1][rows.length];
        int[][] vectors = new int[order + 1][];
        int[] trace = new int[order + 1];
        int base = prepareWeights(order, weights);
        for (int q = 1; q <= order; q++) {
            // g = M^{-1} u, where u_q(i) is the numerator of the q-th Cauchy matrix.
            int[] g = weights[q].clone();
            for (int t = 1; t < q; t++) {
                int[] projection = cauchyProduct(2 * width * t, vectors[q - t]);
                for (int i = 0; i < rows.length; i++) {
                    g[i] = field.subtract(g[i], field.times(weights[t][i], projection[i]));
                }
            }
            vectors[q] = g;
            for (int value : g) trace[q] = field.add(trace[q], value);
            int derivative = 0;
            for (int t = 1; t <= q; t++) {
                derivative = field.add(derivative, field.times(trace[t], det[q - t]));
            }
            det[q] = field.times(derivative, field.inverse(2 * width * q));
        }
        int sign = (width & 1) == 1 ? 4 : field.prime - 4;
        for (int q = 1; q <= order; q++) {
            base = field.times(base, sign);
            det[q] = field.times(det[q], base);
        }
        // The callers consume positive windings only, as with WindingCoefficients.
        det[0] = 0;
        return det;
    }

    private int[] cauchyProduct(int shift, int[] vector) {
        int[] transformed = CauchyGridConvolution.tryMultiply(rows, vector, shift, field);
        if (transformed != null) return transformed;
        int[] result = new int[rows.length];
        for (int i = 0; i < rows.length; i++) {
            int sum = 0;
            for (int j = 0; j < rows.length; j++) {
                sum = field.add(sum, field.times(vector[j], field.inverse(shift + rows[i] - rows[j])));
            }
            result[i] = sum;
        }
        return result;
    }

    /**
     * For P(x) = product(x - row), the Cauchy numerator is
     * x! P(x+shift) / ((x+shift)! P'(x)). Consecutive rows form factorial quotients.
     * The tableau source has only one or two such runs per matrix.
     */
    private int prepareWeights(int order, int[][] weights) {
        int base = 1;
        for (int i = 0; i < rows.length; i++) {
            int x = rows[i];
            int inverseDerivative = 1;
            int vandermonde = 1;
            for (int k = 0; k < runs; k++) {
                int a = begin[k];
                int b = end[k];
                if (b < x) {
                    int earlier = field.times(field.factorial(x - a), field.inverseFactorial(x - b - 1));
                    vandermonde = field.times(vandermonde, earlier);
                    inverseDerivative = field.times(inverseDerivative,
                            field.times(field.inverseFactorial(x - a), field.factorial(x - b - 1)));
                } else if (a > x) {
                    inverseDerivative = field.times(inverseDerivative,
                            field.times(field.factorial(a - x - 1), field.inverseFactorial(b - x)));
                } else {
                    vandermonde = field.times(vandermonde, field.factorial(x - a));
                    inverseDerivative = field.times(inverseDerivative,
                            field.times(field.inverseFactorial(x - a), field.inverseFactorial(b - x)));
                }
            }
            if (((rows.length - 1 - i) & 1) != 0) inverseDerivative = field.subtract(0, inverseDerivative);
            base = field.times(base, field.times(vandermonde, field.inverseFactorial(x)));
            int numerator = field.times(field.factorial(x), inverseDerivative);
            for (int q = 1; q <= order; q++) {
                int shifted = x + 2 * width * q;
                int value = field.times(numerator, field.inverseFactorial(shifted));
                for (int k = 0; k < runs; k++) {
                    value = field.times(value, field.times(field.factorial(shifted - begin[k]),
                            field.inverseFactorial(shifted - end[k] - 1)));
                }
                weights[q][i] = value;
            }
        }
        return base;
    }
}
