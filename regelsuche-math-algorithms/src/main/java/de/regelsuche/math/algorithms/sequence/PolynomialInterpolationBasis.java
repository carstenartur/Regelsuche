package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;

/** Interpolate the module of polynomial relations on consecutive modular windows. */
final class PolynomialInterpolationBasis {
    private PolynomialInterpolationBasis() {}

    record Direction(int degree, int[] coefficients) {}

    static Direction unique(ModularRecurrenceLift.Image image, int order, int degreeLimit, int holdout) {
        int size = order + 1;
        int[][][] rows = new int[size][size][degreeLimit + 1];
        int[] degrees = new int[size];
        int[] deltas = new int[size];
        int[] terms = image.terms().stream().mapToInt(Integer::intValue).toArray();
        int prime = image.prime();
        for (int i = 0; i < size; i++) rows[i][i][0] = 1;

        for (int start = 0; start < terms.length - order - holdout; start++) {
            int n = Math.floorMod(image.firstIndex() + start, prime);
            int pivot = -1;
            for (int i = 0; i < size; i++) {
                if (degrees[i] > degreeLimit) continue;
                deltas[i] = discrepancy(rows[i], degrees[i], terms, start, n, prime);
                if (deltas[i] != 0 && (pivot < 0 || degrees[i] < degrees[pivot])) pivot = i;
            }
            if (pivot < 0) continue;
            // Break degree ties by increasing leading position. The leading
            // position of each nonpivot row is then preserved by elimination.
            long inverse = BigInteger.valueOf(deltas[pivot]).modInverse(BigInteger.valueOf(prime)).longValueExact();
            for (int i = 0; i < size; i++) {
                if (i == pivot || degrees[i] > degreeLimit || deltas[i] == 0) continue;
                long factor = deltas[i] * inverse % prime;
                subtractMultiple(rows[i], rows[pivot], degrees[pivot], factor, prime);
            }
            // The pivot's multiplier must vanish at n. Once its degree passes
            // the limit, distinct leading positions exclude it from any bounded solution.
            if (++degrees[pivot] <= degreeLimit) multiplyByLinear(rows[pivot], degrees[pivot], n, prime);
        }

        int smallest = degreeLimit + 1;
        int selected = -1;
        for (int i = 0; i < size; i++) {
            if (degrees[i] < smallest) {
                smallest = degrees[i];
                selected = i;
            } else if (degrees[i] == smallest) {
                selected = -1;
            }
        }
        if (selected < 0) return null;
        int width = smallest + 1;
        int[] vector = new int[size * width];
        for (int lag = 0; lag < size; lag++) {
            System.arraycopy(rows[selected][lag], 0, vector, lag * width, width);
        }
        int last = vector.length - 1;
        while (vector[last] == 0) last--;
        long scale = BigInteger.valueOf(vector[last]).modInverse(BigInteger.valueOf(prime)).longValueExact();
        for (int i = 0; i <= last; i++) vector[i] = (int) (vector[i] * scale % prime);
        return new Direction(smallest, vector);
    }

    private static int discrepancy(int[][] row, int degree, int[] terms, int start, int n, int prime) {
        long sum = 0;
        for (int lag = 0; lag < row.length; lag++) {
            long value = 0;
            for (int d = degree; d >= 0; d--) value = (value * n + row[lag][d]) % prime;
            sum = (sum + value * terms[start + lag]) % prime;
        }
        return (int) sum;
    }

    private static void subtractMultiple(int[][] target, int[][] pivot, int degree, long factor, int prime) {
        for (int lag = 0; lag < target.length; lag++) {
            for (int d = 0; d <= degree; d++) {
                int value = target[lag][d] - (int) (factor * pivot[lag][d] % prime);
                target[lag][d] = value < 0 ? value + prime : value;
            }
        }
    }

    private static void multiplyByLinear(int[][] row, int degree, int root, int prime) {
        for (int[] polynomial : row) {
            for (int d = degree; d >= 0; d--) {
                int shifted = d == 0 ? 0 : polynomial[d - 1];
                int value = shifted - (int) ((long) root * polynomial[d] % prime);
                polynomial[d] = value < 0 ? value + prime : value;
            }
        }
    }
}
