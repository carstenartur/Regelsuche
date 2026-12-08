package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.polynomial.PrimeField;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Recover a candidate in a fixed polynomial-coefficient basis from independent prime images. */
public final class ModularRecurrenceLift {
    private ModularRecurrenceLift() {}

    /** Consecutive observations, using the same starting index and length for every image. */
    public record Image(int prime, int firstIndex, List<Integer> terms) {
        public Image {
            if (!PrimeField.isPrimeModulus(prime)) throw new IllegalArgumentException("nonprime image");
            terms = List.copyOf(terms);
            if (terms.isEmpty() || terms.size() > 4096 || (long) firstIndex + terms.size() - 1 > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("invalid range of indices");
            }
            if (terms.stream().anyMatch(x -> x < 0 || x >= prime)) throw new IllegalArgumentException("noncanonical residue");
        }
    }

    /**
     * Search in increasing order. At each order, locate the least degree with a modular
     * nullspace by binary search, then require a unique lift and withheld predictions
     * in all fields. The first prime proposes the shape and can be unlucky.
     */
    public static Optional<PolynomialRecurrences.Model> search(int maximumOrder, int maximumDegree,
            int holdout, List<Image> observations) {
        List<Image> images = List.copyOf(observations);
        if (maximumOrder < 1 || maximumOrder > 511 || maximumDegree < 0 || maximumDegree > 255
                || holdout < 1 || images.isEmpty() || images.size() > 64) {
            throw new IllegalArgumentException("invalid search bounds or number of images");
        }
        Image first = images.getFirst();
        for (int order = 1; order <= maximumOrder; order++) {
            long training = (long) first.terms().size() - holdout - order;
            int maxColumns = (int) Math.max(0, Math.min(PolynomialRecurrences.MAX_COEFFICIENT_COLUMNS, training - 1));
            int high = Math.min(maximumDegree, maxColumns / (order + 1) - 1);
            if (high < 0 || !hasNullspace(first, order, high, holdout)) continue;
            int low = -1;
            while (high - low > 1) {
                int middle = (high + low) / 2;
                if (hasNullspace(first, order, middle, holdout)) high = middle;
                else low = middle;
            }
            var model = discover(order, high, holdout, images);
            if (model.isPresent()) return model;
        }
        return Optional.empty();
    }

    /**
     * Search the same polynomial model using a window-by-window interpolation basis.
     * Bounds are 16 lags, degree 511, up to 128 aligned fields and 4,096 terms per field.
     * Each field must supply a unique direction at the chosen order and degree.
     */
    public static Optional<PolynomialRecurrences.Model> searchByInterpolation(int maximumOrder, int maximumDegree,
            int holdout, List<Image> observations) {
        List<Image> images = List.copyOf(observations);
        if (maximumOrder < 1 || maximumOrder > 16 || maximumDegree < 0 || maximumDegree > 511
                || holdout < 1 || images.isEmpty() || images.size() > 128) {
            throw new IllegalArgumentException("invalid interpolation bounds or number of images");
        }
        Image first = images.getFirst();
        var seen = new HashSet<Integer>();
        for (Image image : images) {
            requireAlignedImage(first, image, seen);
        }
        for (int order = 1; order <= maximumOrder; order++) {
            long windows = (long) first.terms().size() - holdout - order;
            if (windows < order) break;
            int degreeLimit = Math.min(maximumDegree, (int) ((windows + 1) / (order + 1)) - 1);
            var proposed = PolynomialInterpolationBasis.unique(first, order, degreeLimit, holdout);
            if (proposed == null) continue;
            final int lag = order;
            var model = liftDirections(order, proposed.degree(), holdout, images, image -> {
                if (image == first) return proposed.coefficients();
                var candidate = PolynomialInterpolationBasis.unique(image, lag, proposed.degree(), holdout);
                return candidate != null && candidate.degree() == proposed.degree() ? candidate.coefficients() : null;
            });
            if (model.isPresent()) return model;
        }
        return Optional.empty();
    }

    private static boolean hasNullspace(Image image, int order, int degree, int holdout) {
        return java.util.Arrays.asList(basis(image, order, degree, holdout)).contains(null);
    }

    /** Empty if the fitting nullspace is not unique, lifting fails or a withheld value disagrees.
     * Bounds limit a fit to 1024 columns, 64 prime fields and 4,096 observations per field.
     * Finite congruences can establish a candidate only. */
    public static Optional<PolynomialRecurrences.Model> discover(int order, int degree,
            int holdout, List<Image> observations) {
        if (order < 1 || order > 511 || degree < 0 || degree > 255 || holdout < 1
                || ((long) order + 1) * (degree + 1) > PolynomialRecurrences.MAX_COEFFICIENT_COLUMNS) {
            throw new IllegalArgumentException("unsupported recurrence shape or holdout");
        }
        List<Image> images = List.copyOf(observations);
        if (images.isEmpty() || images.size() > 64) throw new IllegalArgumentException("expected 1..64 distinct images");
        return liftDirections(order, degree, holdout, images, image -> direction(image, order, degree, holdout));
    }

    private static Optional<PolynomialRecurrences.Model> liftDirections(int order, int degree, int holdout,
            List<Image> images, Function<Image, int[]> directions) {
        int columns = (order + 1) * (degree + 1);
        Image first = images.getFirst();
        if ((long) first.terms().size() - holdout - order < columns - 1) return Optional.empty();
        BigInteger[] residues = new BigInteger[columns];
        java.util.Arrays.fill(residues, BigInteger.ZERO);
        BigInteger product = BigInteger.ONE;
        var seen = new HashSet<Integer>();
        int anchor = -1;
        for (Image image : images) {
            requireAlignedImage(first, image, seen);
            int[] direction = directions.apply(image);
            if (direction == null) return Optional.empty();
            int current = lastNonzero(direction);
            if (anchor >= 0 && anchor != current) return Optional.empty();
            anchor = current;
            product = mergeResidues(residues, product, image.prime(), direction);
        }
        var coefficients = lift(residues, product);
        if (!normalizeAndValidate(coefficients, anchor, order, degree, holdout, images)) return Optional.empty();
        return Optional.of(new PolynomialRecurrences.Model(order, degree, 0, coefficients, Long.MAX_VALUE, 1_048_576));
    }

    private static void requireAlignedImage(Image first, Image image, HashSet<Integer> seen) {
        if (!seen.add(image.prime()) || image.firstIndex() != first.firstIndex()
                || image.terms().size() != first.terms().size()) {
            throw new IllegalArgumentException("expected aligned observations at distinct primes");
        }
    }

    private static int lastNonzero(int[] direction) {
        int current = direction.length - 1;
        while (direction[current] == 0) current--;
        return current;
    }

    private static BigInteger mergeResidues(BigInteger[] residues, BigInteger product, int prime, int[] direction) {
        BigInteger modulus = BigInteger.valueOf(prime);
        BigInteger reciprocal = product.modInverse(modulus);
        for (int i = 0; i < residues.length; i++) {
            BigInteger increment = BigInteger.valueOf(direction[i]).subtract(residues[i])
                    .multiply(reciprocal).mod(modulus);
            residues[i] = residues[i].add(product.multiply(increment));
        }
        return product.multiply(modulus);
    }

    private static boolean normalizeAndValidate(BigInteger[] coefficients, int anchor, int order,
            int degree, int holdout, List<Image> images) {
        if (coefficients == null || java.util.Arrays.stream(coefficients, 0, degree + 1)
                .allMatch(BigInteger.ZERO::equals) || anchor < order * (degree + 1)) return false;
        if (coefficients[anchor].signum() < 0) {
            for (int i = 0; i < coefficients.length; i++) coefficients[i] = coefficients[i].negate();
        }
        for (Image image : images) {
            if (!validates(image, order, degree, holdout, coefficients)) return false;
        }
        return true;
    }

    private static int[][] basis(Image image, int order, int degree, int holdout) {
        int columns = (order + 1) * (degree + 1);
        int length = image.terms().size() - order - holdout;
        int p = image.prime();
        int[][] basis = new int[columns][];
        int rank = 0;
        for (int start = 0; start < length; start++) {
            int[] row = row(image, start, order, degree);
            for (int j = 0; j < columns; j++) {
                int leading = row[j];
                if (leading == 0) continue;
                int[] pivot = basis[j];
                if (pivot == null) {
                    long reciprocal = BigInteger.valueOf(leading).modInverse(BigInteger.valueOf(p)).longValueExact();
                    for (int k = j; k < columns; k++) row[k] = (int) (row[k] * reciprocal % p);
                    basis[j] = row;
                    rank++;
                    break;
                }
                for (int k = j; k < columns; k++) {
                    row[k] = (int) Math.floorMod(row[k] - (long) leading * pivot[k], (long) p);
                }
            }
            if (rank == columns) break;
        }
        return basis;
    }

    private static int[] direction(Image image, int order, int degree, int holdout) {
        int[][] basis = basis(image, order, degree, holdout);
        int columns = basis.length;
        int p = image.prime();
        if (java.util.Arrays.stream(basis).filter(java.util.Objects::isNull).count() != 1) return null;
        int[] kernel = new int[columns];
        for (int j = columns - 1; j >= 0; j--) {
            if (basis[j] == null) {
                kernel[j] = 1;
            } else {
                long sum = 0;
                for (int k = j + 1; k < columns; k++) sum = (sum + (long) basis[j][k] * kernel[k]) % p;
                kernel[j] = (int) ((p - sum) % p);
            }
        }
        return kernel;
    }

    private static int[] row(Image image, int start, int order, int degree) {
        int[] result = new int[(order + 1) * (degree + 1)];
        int index = Math.floorMod(image.firstIndex() + start, image.prime());
        for (int lag = 0; lag <= order; lag++) {
            long term = image.terms().get(start + lag);
            for (int j = 0; j <= degree; j++) {
                result[lag * (degree + 1) + j] = (int) term;
                term = term * index % image.prime();
            }
        }
        return result;
    }

    private static boolean validates(Image image, int order, int degree, int holdout, BigInteger[] coefficients) {
        int p = image.prime();
        var modulus = BigInteger.valueOf(p);
        var weights = java.util.Arrays.stream(coefficients).mapToInt(c -> c.mod(modulus).intValueExact()).toArray();
        boolean predicted = false;
        for (int start = 0; start < image.terms().size() - order; start++) {
            long sum = 0;
            int[] terms = row(image, start, order, degree);
            for (int i = 0; i < weights.length; i++) sum = (sum + (long) weights[i] * terms[i]) % p;
            if (sum != 0) return false;
            if (start >= image.terms().size() - order - holdout) {
                int n = Math.floorMod(image.firstIndex() + start, p);
                long leading = 0;
                for (int j = degree; j >= 0; j--) {
                    leading = (leading * n + weights[order * (degree + 1) + j]) % p;
                }
                predicted |= leading != 0;
            }
        }
        return predicted;
    }

    private static BigInteger[] lift(BigInteger[] residues, BigInteger product) {
        var bound = product.divide(BigInteger.TWO).sqrt();
        var denominators = new ArrayList<BigInteger>(residues.length);
        var result = new BigInteger[residues.length];
        var common = BigInteger.ONE;
        for (int i = 0; i < residues.length; i++) {
            BigInteger a = product, b = residues[i], c = BigInteger.ZERO, d = BigInteger.ONE;
            while (b.compareTo(bound) > 0) {
                var division = a.divideAndRemainder(b);
                a = b;
                b = division[1];
                var next = c.subtract(division[0].multiply(d));
                c = d;
                d = next;
            }
            if (d.signum() == 0 || d.abs().compareTo(bound) > 0 || !b.gcd(d).equals(BigInteger.ONE)
                    || !d.gcd(product).equals(BigInteger.ONE)) return null;
            result[i] = d.signum() < 0 ? b.negate() : b;
            denominators.add(d.abs());
            common = common.divide(common.gcd(d)).multiply(d.abs());
        }
        for (int i = 0; i < result.length; i++) result[i] = result[i].multiply(common.divide(denominators.get(i)));
        return result;
    }
}
