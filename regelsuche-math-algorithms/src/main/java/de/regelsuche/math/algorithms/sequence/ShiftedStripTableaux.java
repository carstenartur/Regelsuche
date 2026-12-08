package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.math.algorithms.combinatorics.IntegerPartitions;
import de.regelsuche.polynomial.PrimeField;
import java.math.BigInteger;
import java.util.stream.IntStream;

/** Fixed-height counts from winding determinants of the empty exclusion walk. */
public final class ShiftedStripTableaux {
    private ShiftedStripTableaux() {}

    /**
     * Minimal order of a homogeneous linear recurrence in the width of A181196 at a fixed
     * positive height, over the rational functions of the width. The odd-partition theorem
     * identifies this order with the number of partitions of the height into odd parts.
     */
    public static BigInteger minimumWidthRecurrenceOrder(int rows) {
        if (rows < 1) throw new IllegalArgumentException("tableau height must be positive");
        return IntegerPartitions.countIntoOddParts(rows);
    }

    /**
     * Count four-direction increasing rectangle fillings exactly for one through nine rows.
     * Reconstructs a nonnegative count modulo enough distinct primes to exceed the total
     * number of row words. No guessed width recurrence enters the calculation.
     */
    public static BigInteger count(int rows, int width) {
        checkSize(rows, width, 512);
        if (width == 1 || rows == 1) return BigInteger.ONE;
        return reconstruct(rows, width, prime -> residues(rows, width, prime)[rows]);
    }

    /** Independent exact six-row evaluation using a two-index sum of Pfaffian moments. */
    public static BigInteger countSixViaMoments(int width) {
        checkSize(6, width, 512);
        if (width == 1) return BigInteger.ONE;
        return reconstruct(6, width, prime -> ShiftedStripMoments.residue(width, prime));
    }

    /** A single-index, linear field-work count, independently derived from the signed shuffle kernel. */
    public static BigInteger countSixBySingleSum(int width) {
        return countBySingleSum(6, width);
    }

    /** Exact six- or seven-row count from the linear-work-per-prime moment sum. */
    public static BigInteger countBySingleSum(int rows, int width) {
        checkMomentRows(rows);
        if (width < 1 || width > 8192) throw new IllegalArgumentException("exact one-sum width outside 1..8192");
        if (width == 1) return BigInteger.ONE;
        return reconstruct(rows, width, prime -> LinearShiftedStripMoments.residue(rows, width, prime));
    }

    /** One canonical prime image of the six-row count, for widths 1..65536. */
    public static int singleSumResidue(int width, int prime) {
        return singleSumResidue(6, width, prime);
    }

    /** Six- or seven-row count in a single prime field, for widths 1..65536. */
    public static int singleSumResidue(int rows, int width, int prime) {
        checkMomentRows(rows);
        if (width < 1 || width > 65536 || prime <= 8 * width || !PrimeField.isPrimeModulus(prime)) {
            throw new IllegalArgumentException("invalid one-sum width or prime modulus");
        }
        return LinearShiftedStripMoments.residue(rows, width, prime);
    }

    private static void checkMomentRows(int rows) {
        if (rows != 6 && rows != 7) throw new IllegalArgumentException("single sum supports six or seven rows");
    }

    private static BigInteger reconstruct(int rows, int width, java.util.function.IntUnaryOperator source) {
        BigInteger bound = BigInteger.valueOf(rows).pow(rows * width);
        BigInteger product = BigInteger.ONE;
        BigInteger result = BigInteger.ZERO;
        // The largest winding grid ends at 2*width-1. Primes equal to 1 modulo
        // its transform length work for all three grids, including the boundary.
        int stride = rows >= 8 && width >= CauchyGridConvolution.MINIMUM_ROWS
                ? CauchyGridConvolution.transformLength(2 * width - 1) : 2;
        int prime = (1_000_000_006 / stride) * stride + 1;
        while (!PrimeField.isPrimeModulus(prime)) prime -= stride;
        while (product.compareTo(bound) <= 0) {
            BigInteger modulus = BigInteger.valueOf(prime);
            int residue = source.applyAsInt(prime);
            BigInteger delta = BigInteger.valueOf(residue).subtract(result)
                    .multiply(product.modInverse(modulus)).mod(modulus);
            result = result.add(product.multiply(delta));
            product = product.multiply(modulus);
            do { prime -= stride; } while (!PrimeField.isPrimeModulus(prime));
        }
        if (result.compareTo(bound) > 0) throw new ArithmeticException("count exceeds row-word bound");
        return result;
    }

    /**
     * Counts for heights zero through maximumRows in one prime field. Heights eight and nine use
     * the logarithmic derivative and support widths through 8192. Earlier heights support 1024.
     * The prime must exceed max(8, maximumRows + 1) times the width.
     */
    public static int[] residues(int maximumRows, int width, int prime) {
        checkSize(maximumRows, width, maximumRows >= 8 ? 8192 : 1024);
        int multiple = Math.max(8, maximumRows + 1);
        if (prime <= multiple * width || !PrimeField.isPrimeModulus(prime)) {
            throw new IllegalArgumentException("modulus must be prime and greater than " + multiple + " times the width");
        }
        int[] result = new int[maximumRows + 1];
        result[0] = 1;
        result[1] = 1;
        if (width == 1 || maximumRows == 1) {
            java.util.Arrays.fill(result, 1);
            return result;
        }
        var field = new SmallPrimeFactorials(width, prime, multiple);
        var winding = new WindingCoefficients(width, field);
        boolean useLogDerivative = maximumRows >= 8;
        int[] interior = winding.coefficients(IntStream.range(0, width - 1).toArray(), maximumRows / 2, useLogDerivative);
        int oddOrder = (maximumRows - 1) / 2;
        int[] shifted = winding.coefficients(IntStream.rangeClosed(1, width).toArray(), oddOrder, useLogDerivative);
        int[] lastShift = IntStream.range(0, width).toArray();
        lastShift[width - 1] = 2 * width - 1;
        int[] boundary = winding.coefficients(lastShift, oddOrder, useLogDerivative);

        // Even powers come from F(u)F(-u). Odd powers come from the odd part of F(u)^2.
        int[] normalized = new int[result.length];
        normalized[0] = 1;
        normalized[1] = field.inverseFactorial(width);
        for (int h = 2; h <= maximumRows; h++) {
            boolean even = (h & 1) == 0;
            int value = even ? interior[h / 2] : field.add(shifted[h / 2], boundary[h / 2]);
            for (int j = 1; j < h; j++) {
                int term = field.times(normalized[j], normalized[h - j]);
                value = even && (j & 1) != 0 ? field.add(value, term) : field.subtract(value, term);
            }
            normalized[h] = field.times(field.inverse(2), value);
            result[h] = field.times(field.factorial(h * width), normalized[h]);
        }
        return result;
    }

    private static void checkSize(int rows, int width, int maximumWidth) {
        if (rows < 1 || rows > 9 || width < 1 || width > maximumWidth) {
            throw new IllegalArgumentException("supported heights are 1..9 and widths 1.." + maximumWidth);
        }
    }
}
