package de.regelsuche.math.algorithms.sequence;

/** Coefficients of a small-winding factorial determinant, evaluated in one prime field. */
final class WindingCoefficients {
    private final int width;
    private final SmallPrimeFactorials field;

    WindingCoefficients(int width, SmallPrimeFactorials field) {
        this.width = width;
        this.field = field;
    }

    int[] coefficients(int[] rows, int limit) {
        int[] sums = new int[limit + 1];
        if (limit == 0) return sums;
        int base = 1;
        for (int i = 0; i < rows.length; i++) {
            base = field.times(base, field.inverseFactorial(rows[i]));
            for (int j = 0; j < i; j++) base = field.times(base, rows[i] - rows[j]);
        }
        int[][] weight = new int[limit + 1][rows.length];
        for (int winding = 1; winding <= limit; winding++) {
            for (int i = 0; i < rows.length; i++) {
                weight[winding][i] = singleRowWeight(rows, i, 2 * width * winding);
                sums[winding] = field.add(sums[winding], weight[winding][i]);
            }
        }
        if (limit >= 2) addMultipleShifts(rows, weight, sums);
        int sign = (width & 1) == 1 ? 4 : field.prime - 4;
        for (int winding = 1; winding <= limit; winding++) {
            base = field.times(base, sign);
            sums[winding] = field.times(sums[winding], base);
        }
        return sums;
    }

    private int singleRowWeight(int[] rows, int i, int shift) {
        int x = rows[i];
        int weight = field.times(field.factorial(x), field.inverseFactorial(x + shift));
        for (int y : rows) {
            if (x != y) weight = field.times(weight, field.times(x + shift - y, field.inverse(x - y)));
        }
        return weight;
    }

    private int[] pairCorrections(int firstWinding, int secondWinding) {
        int[] values = new int[2 * width];
        int first = 2 * width * firstWinding;
        int second = 2 * width * secondWinding;
        for (int d = 1; d < values.length; d++) {
            int shifted = d + second - first;
            if (shifted < 0) shifted += field.prime;
            values[d] = field.times(field.times(d, shifted), field.times(field.inverse(d - first), field.inverse(d + second)));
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
                int pair = field.times(field.times(weights[1][i], weights[1][j]), equal[gap]);
                sums[2] = field.add(sums[2], pair);
                if (triples) {
                    sums[3] = field.add(sums[3], field.times(field.times(weights[2][i], weights[1][j]), left[gap]));
                    sums[3] = field.add(sums[3], field.times(field.times(weights[1][i], weights[2][j]), right[gap]));
                    int remaining = 0;
                    for (int k = j + 1; k < rows.length; k++) {
                        int correction = field.times(equal[rows[k] - rows[i]], equal[rows[k] - rows[j]]);
                        remaining = field.add(remaining, field.times(weights[1][k], correction));
                    }
                    sums[3] = field.add(sums[3], field.times(pair, remaining));
                }
            }
        }
    }
}
