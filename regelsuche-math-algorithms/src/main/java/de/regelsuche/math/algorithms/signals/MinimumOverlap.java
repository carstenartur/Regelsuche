package de.regelsuche.math.algorithms.signals;

import de.regelsuche.math.algorithms.numeric.RadixTwoFourier;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;

/** Cross-correlation of a density and its complement, both zero outside an interval of length two. */
public final class MinimumOverlap {
    private MinimumOverlap() {}

    public record Certificate(ExactRational maximum, int signedCellShift) {}

    /**
     * Certifies all shifts of an equal-cell step function using a carry-free integer convolution.
     * Between consecutive grid shifts the overlap is affine. Ties return the least signed shift.
     * maxPackedBytes bounds each packed operand plus the product-sized byte representation.
     */
    public static Certificate certify(List<BigInteger> heights, BigInteger denominator, long maxPackedBytes) {
        var cells = List.copyOf(heights);
        int n = cells.size();
        if (n == 0 || denominator.signum() <= 0 || maxPackedBytes < 1) {
            throw new IllegalArgumentException("expected a nonempty grid, positive denominator and byte budget");
        }
        BigInteger mass = BigInteger.ZERO;
        for (var height : cells) {
            if (height.signum() < 0 || height.compareTo(denominator) > 0) {
                throw new IllegalArgumentException("height outside [0,1]");
            }
            mass = mass.add(height);
        }
        var count = BigInteger.valueOf(n);
        if (!mass.shiftLeft(1).equals(count.multiply(denominator))) {
            throw new IllegalArgumentException("grid mass must be exactly one");
        }
        // Each product digit is at most n*D^2, so base 256^width admits no carry.
        int bits = count.multiply(denominator.pow(2)).bitLength();
        int width = Math.toIntExact((bits + 7L) / 8);
        long bytes = (long) n * width;
        if (bytes > maxPackedBytes / 4 || bytes > (Integer.MAX_VALUE - 8L) / 16) {
            throw new IllegalArgumentException("packed correlation exceeds the supported size or budget");
        }
        byte[] source = new byte[(int) bytes];
        byte[] complement = new byte[(int) bytes];
        for (int i = 0; i < n; i++) {
            BigInteger value = cells.get(i);
            putDigit(source, i, width, value);
            putDigit(complement, n - 1 - i, width, denominator.subtract(value));
        }
        byte[] product = new BigInteger(1, source).multiply(new BigInteger(1, complement)).toByteArray();
        BigInteger maximum = BigInteger.ZERO;
        int bestShift = 1 - n;
        for (int digit = 0; digit < 2 * n - 1; digit++) {
            int end = product.length - digit * width;
            if (end <= 0) break;
            int start = Math.max(0, end - width);
            var value = new BigInteger(1, product, start, end - start);
            if (value.compareTo(maximum) > 0) {
                maximum = value;
                bestShift = digit - (n - 1);
            }
        }
        return new Certificate(new ExactRational(maximum.shiftLeft(1), count.multiply(denominator.pow(2))), bestShift);
    }

    private static void putDigit(byte[] packed, int index, int width, BigInteger value) {
        byte[] magnitude = value.toByteArray();
        int skip = magnitude[0] == 0 ? 1 : 0;
        int length = magnitude.length - skip;
        System.arraycopy(magnitude, skip, packed, (index + 1) * width - length, length);
    }

    /** Approximate ranking only. Zero padding turns the circular FFT into a linear correlation. */
    static double estimate(double[] values) {
        int n = values.length;
        int size = Integer.highestOneBit(2 * n - 1) << 1;
        double[] real = new double[size];
        double[] imaginary = new double[size];
        System.arraycopy(values, 0, real, 0, n);
        RadixTwoFourier.forward(real, imaginary);
        for (int i = 0; i < size; i++) {
            real[i] = real[i] * real[i] + imaginary[i] * imaginary[i];
            imaginary[i] = 0;
        }
        RadixTwoFourier.forward(real, imaginary);
        double prefix = 0;
        double suffix = 0;
        double peak = 0;
        for (int count = 1; count <= n; count++) {
            prefix += values[count - 1];
            suffix += values[n - count];
            double autocorrelation = real[n - count] / size;
            peak = Math.max(peak, Math.max(prefix, suffix) - autocorrelation);
        }
        return 2 * peak / n;
    }
}
