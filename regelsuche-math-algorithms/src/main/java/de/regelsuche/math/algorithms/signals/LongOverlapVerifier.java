package de.regelsuche.math.algorithms.signals;

import de.regelsuche.scalar.ExactRational;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Exact zero-extended correlation on equal cells with nonnegative signed-long heights. */
public final class LongOverlapVerifier {
    private LongOverlapVerifier() {}

    // Each prime is 1 mod 2^25 and its generator has order p-1.
    private record Field(int prime, int generator) {}

    private static final List<Field> FIELDS =
            List.of(
                    new Field(2013265921, 31),
                    new Field(1811939329, 13),
                    new Field(2113929217, 5),
                    new Field(1711276033, 29),
                    new Field(1107296257, 10));

    /**
     * Total payload of primitive work arrays, including the private input snapshot. JVM headers are
     * additional.
     */
    public static long requiredWorkspaceBytes(int cells, long denominator) {
        int size = transformSize(cells);
        int fields = requiredFields(cells, denominator).size();
        return 6L * size + (9L + 4L * fields) * cells + 4L * fields;
    }

    /**
     * At signed shift k evaluate sum_i a[i]*(D-a[i+k]), omitting indices outside the grid. Equal
     * maxima select the least signed shift. Fixed mass is checked before the transforms.
     */
    public static MinimumOverlap.Certificate certify(
            long[] heights, long denominator, long maxWorkspaceBytes) {
        int n = heights.length;
        int size = transformSize(n);
        List<Field> fields = requiredFields(n, denominator);
        if (maxWorkspaceBytes < requiredWorkspaceBytes(n, denominator)) {
            throw new IllegalArgumentException(
                    "insufficient primitive workspace for exact transforms");
        }
        long[] cells = heights.clone();
        byte[] signs = selectLargerDirection(cells, denominator);
        int[] work = new int[size], roots = new int[size / 2], inverses = new int[fields.size()];
        int[][] digits = new int[fields.size()][n];
        for (int i = 0; i < fields.size(); i++) {
            Field field = fields.get(i);
            overlapsModulo(cells, denominator, signs, field, work, roots, digits[i]);
            for (int j = 0; j < i; j++)
                inverses[j] =
                        power(fields.get(j).prime % field.prime, field.prime - 2, field.prime);
            convertToMixedRadix(digits, i, inverses, field.prime);
        }
        int best = bestLagIndex(digits, signs);
        BigInteger maximum = BigInteger.ZERO;
        for (int i = fields.size() - 1; i >= 0; i--) {
            maximum =
                    maximum.multiply(BigInteger.valueOf(fields.get(i).prime))
                            .add(BigInteger.valueOf(digits[i][best]));
        }
        int shift = signs[best] * best;
        if (!direct(cells, denominator, shift).equals(maximum))
            throw new IllegalStateException("winning lag failed direct replay");
        BigInteger scale = BigInteger.valueOf(n).multiply(BigInteger.valueOf(denominator).pow(2));
        return new MinimumOverlap.Certificate(
                new ExactRational(maximum.shiftLeft(1), scale), shift);
    }

    private static int transformSize(int cells) {
        if (cells < 1 || cells > (1 << 24))
            throw new IllegalArgumentException("supported cell count is 1..2^24");
        return cells == 1 ? 1 : Integer.highestOneBit(2 * cells - 2) << 1;
    }

    private static List<Field> requiredFields(int cells, long denominator) {
        if (denominator <= 0) throw new IllegalArgumentException("positive denominator required");
        BigInteger bound =
                BigInteger.valueOf(cells).multiply(BigInteger.valueOf(denominator).pow(2));
        BigInteger product = BigInteger.ONE;
        List<Field> fields = new ArrayList<>();
        for (Field field : FIELDS) {
            product = product.multiply(BigInteger.valueOf(field.prime));
            fields.add(field);
            if (product.compareTo(bound) > 0) return fields;
        }
        throw new IllegalArgumentException("insufficient CRT capacity");
    }

    // prefix and suffix may exceed signed 64 bits. Their high limbs remain below the cell count.
    private static final class Mass {
        long lo;
        int hi;

        void add(long x) {
            long next = lo + x;
            if (Long.compareUnsigned(next, lo) < 0) hi++;
            lo = next;
        }

        boolean larger(Mass other) {
            return hi > other.hi || (hi == other.hi && Long.compareUnsigned(lo, other.lo) > 0);
        }

        BigInteger value() {
            BigInteger high = BigInteger.valueOf(hi).shiftLeft(64),
                    low = BigInteger.valueOf(lo & Long.MAX_VALUE);
            return high.add(lo < 0 ? low.setBit(63) : low);
        }
    }

    private static byte[] selectLargerDirection(long[] cells, long denominator) {
        int n = cells.length;
        byte[] signs = new byte[n];
        Mass prefix = new Mass(), suffix = new Mass();
        for (int i = 0; i < n; i++) {
            if (cells[i] < 0 || cells[i] > denominator)
                throw new IllegalArgumentException("height outside [0,D]");
            // Check both ends before using them as unsigned addends.
            long last = cells[n - 1 - i];
            if (last < 0 || last > denominator)
                throw new IllegalArgumentException("height outside [0,D]");
            prefix.add(cells[i]);
            suffix.add(last);
            signs[n - 1 - i] = (byte) (prefix.larger(suffix) ? 1 : -1);
        }
        if (!prefix.value()
                .shiftLeft(1)
                .equals(BigInteger.valueOf(n).multiply(BigInteger.valueOf(denominator)))) {
            throw new IllegalArgumentException("grid mass must be exactly one");
        }
        return signs;
    }

    private static int add(int a, int b, int p) {
        return a >= p - b ? a - (p - b) : a + b;
    }

    private static int subtract(int a, int b, int p) {
        return a >= b ? a - b : p - (b - a);
    }

    private static int multiply(int a, int b, int p) {
        return (int) ((long) a * b % p);
    }

    private static int power(int base, int exponent, int p) {
        int result = 1;
        while (exponent != 0) {
            if ((exponent & 1) != 0) result = multiply(result, base, p);
            base = multiply(base, base, p);
            exponent >>>= 1;
        }
        return result;
    }

    /**
     * For lag d≥0 the two overlaps are D times the prefix or suffix mass of length n-d, minus the
     * identical autocorrelation at d. Its transform is F(k)F(-k), and zero padding removes
     * wraparound. The spectrum is even, so the second forward transform divided by its length is
     * the inverse. One residue per absolute lag suffices.
     */
    private static void overlapsModulo(
            long[] cells,
            long denominator,
            byte[] signs,
            Field f,
            int[] work,
            int[] roots,
            int[] residues) {
        int n = cells.length, size = work.length, p = f.prime;
        for (int i = 0; i < n; i++) work[i] = (int) (cells[i] % p);
        java.util.Arrays.fill(work, n, size, 0);
        transform(work, roots, f);
        work[0] = multiply(work[0], work[0], p);
        for (int i = 1; i < size / 2; i++) {
            int product = multiply(work[i], work[size - i], p);
            work[i] = product;
            work[size - i] = product;
        }
        if (size > 1) work[size / 2] = multiply(work[size / 2], work[size / 2], p);
        transform(work, roots, f);
        int inverse = power(size, p - 2, p), d = (int) (denominator % p), prefix = 0, suffix = 0;
        for (int i = 0; i < n; i++) {
            int lag = n - 1 - i;
            prefix = add(prefix, (int) (cells[i] % p), p);
            suffix = add(suffix, (int) (cells[lag] % p), p);
            int mass = signs[lag] > 0 ? prefix : suffix;
            residues[lag] = subtract(multiply(mass, d, p), multiply(work[lag], inverse, p), p);
        }
    }

    private static void transform(int[] values, int[] roots, Field f) {
        int n = values.length, p = f.prime;
        for (int i = 1, j = 0; i < n; i++) {
            int b = n >>> 1;
            while ((j & b) != 0) {
                j ^= b;
                b >>>= 1;
            }
            j ^= b;
            if (i < j) {
                int swap = values[i];
                values[i] = values[j];
                values[j] = swap;
            }
        }
        for (int size = 2; size <= n; size <<= 1) {
            int half = size / 2, omega = power(f.generator, (p - 1) / size, p);
            roots[0] = 1;
            for (int j = 1; j < half; j++) roots[j] = multiply(roots[j - 1], omega, p);
            for (int start = 0; start < n; start += size) {
                for (int j = 0; j < half; j++) {
                    int even = values[start + j],
                            odd = multiply(values[start + j + half], roots[j], p);
                    values[start + j] = add(even, odd, p);
                    values[start + j + half] = subtract(even, odd, p);
                }
            }
        }
    }

    /**
     * Garner reconstruction in increasing prime order, with digits reused for subsequent stages.
     */
    private static void convertToMixedRadix(int[][] digits, int i, int[] inverses, int p) {
        for (int j = 0; j < i; j++) {
            for (int lag = 0; lag < digits[i].length; lag++) {
                long delta = (long) digits[i][lag] - digits[j][lag];
                long r = delta * inverses[j] % p;
                digits[i][lag] = (int) (r < 0 ? r + p : r);
            }
        }
    }

    private static int bestLagIndex(int[][] digits, byte[] signs) {
        int best = 0;
        for (int lag = 1; lag < signs.length; lag++) {
            int cmp = 0;
            for (int i = digits.length - 1; i >= 0 && cmp == 0; i--)
                cmp = Integer.compare(digits[i][lag], digits[i][best]);
            if (cmp > 0 || (cmp == 0 && signs[lag] * lag < signs[best] * best)) best = lag;
        }
        return best;
    }

    private static BigInteger direct(long[] cells, long denominator, int shift) {
        BigInteger sum = BigInteger.ZERO;
        for (int i = Math.max(0, -shift); i < Math.min(cells.length, cells.length - shift); i++) {
            sum =
                    sum.add(
                            BigInteger.valueOf(cells[i])
                                    .multiply(BigInteger.valueOf(denominator - cells[i + shift])));
        }
        return sum;
    }
}
