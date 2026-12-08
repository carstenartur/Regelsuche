package de.regelsuche.math.algorithms.sequence;

/** Single-sum Pfaffian source replay for six or seven rows. No guessed width recurrence is used. */
final class LinearShiftedStripMoments {
    private LinearShiftedStripMoments() {}

    // Residues of the signed shuffle kernel after eliminating the first and third powers.
    // Fields encode H(an+bs) H(cn+ds) P(s/n)/D(s/n). P is in ascending power order.
    record Pole(int a, int b, int c, int d, int... coefficients) {
        int evaluate(int n, int s, int y, int origin, int[] moments, SmallPrimeFactorials field) {
            int value = 0;
            for (int j = coefficients.length - 1; j >= 0; j--) {
                value = field.add(field.times(value, y), Math.floorMod(coefficients[j], field.prime));
            }
            return field.times(value, field.times(moments[origin + a * n + b * s], moments[origin + c * n + d * s]));
        }
    }

    private static final Pole[] POLES = {
        new Pole(1, 0, 3, 0, -135, -270, -120, 30, 15),
        new Pole(1, 0, 5, 0, 300, 60, -300, -60),
        new Pole(1, 0, 2, 1, 60, 180, 180, 60),
        new Pole(3, 0, -1, 0, -315, 180, 170, -20, -15),
        new Pole(3, 0, 1, 0, 765, -90, -220, 10, 15),
        new Pole(3, 0, 5, 0, 900, 180, -100, -20),
        new Pole(5, 0, -3, 0, -900, -180, 100, 20),
        new Pole(5, 0, -1, 0, -300, -60, 300, 60),
        new Pole(5, 0, 1, 0, 300, 60, -300, -60),
        new Pole(5, 0, 3, 0, 900, 180, -100, -20),
        new Pole(2, 1, 1, 0, 120, 360, 360, 120),
        new Pole(2, 1, 2, -1, 0, -1600, -320),
        new Pole(2, 1, 4, 1, -1920, -320, 320),
        new Pole(4, 1, -2, -1, 1920, 320, -320),
        new Pole(4, 1, 2, 1, -1920, -320, 320),
    };
    private static final int[] SINGLE_POLES = {-3, -1, 1, 3, 5};

    /** Internal caller supplies n>=1 and prime>8n as required by SmallPrimeFactorials. */
    static int residue(int rows, int n, int prime) {
        if (n == 1) return 1;

        var f = new SmallPrimeFactorials(n, prime);
        int[] weights = weights(n, f);
        int origin = (rows - 3) * n;
        int[] moments = moments(n, weights, origin, (rows - 1) * n, f);
        Pole[] poles = rows == 6 ? POLES : SevenRowPoles.POLES;
        int[] denominatorShifts = rows == 6 ? SINGLE_POLES : SevenRowPoles.SINGLE_POLES;
        int total = 0;
        for (int s = 0; s < n; s++) {
            int y = f.times(s, f.inverse(n));
            int terms = 0;
            for (Pole pole : poles) {
                terms = f.add(terms, pole.evaluate(n, s, y, origin, moments, f));
            }
            int invDen = 1;
            for (int shift : denominatorShifts) {
                invDen = f.times(invDen, f.times(n, f.inverse(s + shift * n)));
            }
            total = f.add(total, f.times(weights[s], f.times(terms, invDen)));
        }
        int scale = f.times(f.factorial(rows * n), f.inverseFactorial(rows));
        for (int i = 0; i < rows; i++) scale = f.times(scale, f.inverseFactorial(n));
        return f.times(total, f.times(scale, f.times(n, n)));
    }

    private static int[] weights(int n, SmallPrimeFactorials f) {
        int[] weights = new int[n];
        weights[0] = 1;
        int value = 1;
        for (int r = 1; r < n; r++) {
            value = f.subtract(0, f.times(value, f.times(n - r, f.inverse(n - 1 + r))));
            weights[r] = f.add(value, value);
        }
        return weights;
    }

    private static int[] moments(int n, int[] weights, int origin, int maximumArgument, SmallPrimeFactorials f) {
        int m = n - 1;
        int[] values = new int[origin + maximumArgument + 1];
        values[origin + n] = f.times(f.inverse(n), f.inverse(2 * n - 1));
        // At negative arguments the recurrence crosses poles if started from zero.
        // Initialize its entire separate regular interval directly at t=-n.
        for (int r = 0; r < n; r++) {
            values[origin - n] = f.subtract(values[origin - n], f.times(weights[r], f.inverse(n - r)));
        }
        for (int t = n; t < maximumArgument; t++) {
            int rhs = f.times(m, f.times(f.inverse(t), f.inverse(t + 1)));
            int previous = f.times(t - m, values[origin + t]);
            values[origin + t + 1] = f.times(f.add(previous, rhs), f.inverse(m + t + 1));
        }
        for (int t = -n - 1; t >= -origin; t--) {
            int rhs = f.times(m, f.times(f.inverse(-t), f.inverse(-t - 1)));
            int next = f.times(-(m + t + 1), values[origin + t + 1]);
            values[origin + t] = f.times(f.add(rhs, next), f.inverse(m - t));
        }
        return values;
    }
}
