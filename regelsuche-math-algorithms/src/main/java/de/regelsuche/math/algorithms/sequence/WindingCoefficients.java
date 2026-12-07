package de.regelsuche.math.algorithms.sequence;

/** Coefficients of a small-winding factorial determinant, evaluated in one prime field. */
final class WindingCoefficients {
    private final int width;
    private final int prime;
    private final int[] factorials;
    private final int[] inverseFactorials;
    private final int[] inverses;

    WindingCoefficients(int width, int prime) {
        this.width = width;
        this.prime = prime;
        int size = 8 * width + 1;
        factorials = new int[size];
        inverseFactorials = new int[size];
        inverses = new int[size];
        factorials[0] = 1;
        inverseFactorials[0] = 1;
        inverses[1] = 1;
        for (int n = 1; n < size; n++) {
            if (n > 1) inverses[n] = prime - times(prime / n, inverses[prime % n]);
            factorials[n] = times(factorials[n - 1], n);
            inverseFactorials[n] = times(inverseFactorials[n - 1], inverses[n]);
        }
    }

    int factorial(int n) { return factorials[n]; }
    int inverseFactorial(int n) { return inverseFactorials[n]; }
    int inverse(int n) { return n > 0 ? inverses[n] : prime - inverses[-n]; }
    int times(int a, int b) { return (int) ((long) a * b % prime); }
    int subtract(int a, int b) { return a >= b ? a - b : prime - (b - a); }
    int add(int a, int b) { return a >= prime - b ? a - (prime - b) : a + b; }

    int[] coefficients(int[] rows, int limit) {
        int[] sums = new int[limit + 1];
        if (limit == 0) return sums;
        int base = 1;
        for (int i = 0; i < rows.length; i++) {
            base = times(base, inverseFactorials[rows[i]]);
            for (int j = 0; j < i; j++) base = times(base, rows[i] - rows[j]);
        }
        int[][] weight = new int[limit + 1][rows.length];
        for (int winding = 1; winding <= limit; winding++) {
            for (int i = 0; i < rows.length; i++) {
                weight[winding][i] = singleRowWeight(rows, i, 2 * width * winding);
                sums[winding] = add(sums[winding], weight[winding][i]);
            }
        }
        if (limit >= 2) addMultipleShifts(rows, weight, sums);
        int sign = (width & 1) == 1 ? 4 : prime - 4;
        for (int winding = 1; winding <= limit; winding++) {
            base = times(base, sign);
            sums[winding] = times(sums[winding], base);
        }
        return sums;
    }

    private int singleRowWeight(int[] rows, int i, int shift) {
        int x = rows[i];
        int weight = times(factorials[x], inverseFactorials[x + shift]);
        for (int y : rows) {
            if (x != y) weight = times(weight, times(x + shift - y, inverse(x - y)));
        }
        return weight;
    }

    private int[] pairCorrections(int firstWinding, int secondWinding) {
        int[] values = new int[2 * width];
        int first = 2 * width * firstWinding;
        int second = 2 * width * secondWinding;
        for (int d = 1; d < values.length; d++) {
            int shifted = d + second - first;
            if (shifted < 0) shifted += prime;
            values[d] = times(times(d, shifted), times(inverse(d - first), inverse(d + second)));
        }
        return values;
    }

    private void addMultipleShifts(int[] rows, int[][] weights, int[] sums) {
        int[] equal = pairCorrections(1, 1);
        boolean triples = sums.length > 3;
        int[] left = triples ? pairCorrections(2, 1) : null;
        int[] right = triples ? pairCorrections(1, 2) : null;
        for (int i = 0; i < rows.length; i++) {
            for (int j = i + 1; j < rows.length; j++) {
                int gap = rows[j] - rows[i];
                int pair = times(times(weights[1][i], weights[1][j]), equal[gap]);
                sums[2] = add(sums[2], pair);
                if (triples) {
                    sums[3] = add(sums[3], times(times(weights[2][i], weights[1][j]), left[gap]));
                    sums[3] = add(sums[3], times(times(weights[1][i], weights[2][j]), right[gap]));
                    int remaining = 0;
                    for (int k = j + 1; k < rows.length; k++) {
                        int correction = times(equal[rows[k] - rows[i]], equal[rows[k] - rows[j]]);
                        remaining = add(remaining, times(weights[1][k], correction));
                    }
                    sums[3] = add(sums[3], times(pair, remaining));
                }
            }
        }
    }
}
