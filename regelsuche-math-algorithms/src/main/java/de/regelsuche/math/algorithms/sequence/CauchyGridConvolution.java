package de.regelsuche.math.algorithms.sequence;

/** Exact Toeplitz multiplication on the integer grid underlying a winding determinant. */
final class CauchyGridConvolution {
    private CauchyGridConvolution() {}

    static final int MINIMUM_ROWS = 256;

    static int transformLength(int span) {
        return Integer.highestOneBit(2 * span) << 1;
    }

    /**
     * Return the product with entries 1/(shift+x_i-x_j). The caller uses the direct
     * product for short grids and for primes without the required power-of-two roots.
     * Rows are sorted distinct positions in the checked winding lattice.
     */
    static int[] tryMultiply(int[] rows, int[] vector, int shift, SmallPrimeFactorials field) {
        if (rows.length < MINIMUM_ROWS) return null;
        int span = rows[rows.length - 1] - rows[0];
        int length = transformLength(span);
        if ((field.prime - 1) % length != 0) return null;

        int[] kernel = new int[length];
        int[] values = new int[length];
        kernel[0] = field.inverse(shift);
        for (int d = 1; d <= span; d++) {
            kernel[d] = field.inverse(shift + d);
            kernel[length - d] = field.inverse(shift - d);
        }
        for (int j = 0; j < rows.length; j++) values[rows[j] - rows[0]] = vector[j];

        // A quadratic nonresidue raised to (p-1)/length has order exactly length.
        int nonresidue = 2;
        while (power(nonresidue, (field.prime - 1) / 2, field) == 1) nonresidue++;
        int root = power(nonresidue, (field.prime - 1) / length, field);
        transform(values, root, field);
        transform(kernel, root, field);
        for (int i = 0; i < length; i++) values[i] = field.times(values[i], kernel[i]);
        transform(values, power(root, length - 1, field), field);

        int scale = power(length, field.prime - 2, field);
        int[] output = new int[rows.length];
        for (int i = 0; i < rows.length; i++) {
            output[i] = field.times(values[rows[i] - rows[0]], scale);
        }
        return output;
    }

    private static void transform(int[] data, int root, SmallPrimeFactorials field) {
        int n = data.length;
        for (int i = 1, reversed = 0; i < n; i++) {
            int bit = n >>> 1;
            while ((reversed & bit) != 0) {
                reversed ^= bit;
                bit >>>= 1;
            }
            reversed ^= bit;
            if (i < reversed) {
                int value = data[reversed];
                data[reversed] = data[i];
                data[i] = value;
            }
        }
        for (int block = 2; block <= n; block <<= 1) {
            int step = power(root, n / block, field);
            int half = block / 2;
            for (int start = 0; start < n; start += block) {
                int phase = 1;
                for (int i = start; i < start + half; i++) {
                    int left = data[i];
                    int right = field.times(data[i + half], phase);
                    data[i] = field.add(left, right);
                    data[i + half] = field.subtract(left, right);
                    phase = field.times(phase, step);
                }
            }
        }
    }

    private static int power(int base, int exponent, SmallPrimeFactorials field) {
        int result = 1;
        while (exponent != 0) {
            if ((exponent & 1) != 0) result = field.times(result, base);
            base = field.times(base, base);
            exponent >>>= 1;
        }
        return result;
    }
}
