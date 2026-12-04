package de.regelsuche.math.algorithms.approximation;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.math.algorithms.positivity.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Proposal construction and bounded exact arithmetic; no acceptance decision is delegated to search. */
final class ApproximationArithmetic {
    private ApproximationArithmetic() {}

    static long sourceCells(PolynomialApproximationSearch.Problem source) {
        long n = source.domain().dimension();
        return 3 * n * n + n + source.reference().coefficients().size() + 16;
    }

    static long certificateCells(PolynomialApproximationSearch.Certificate certificate, CertificateWork work) {
        long cells = sourceCells(certificate.source()) + certificate.candidate().coefficients().size() + 16;
        switch (certificate.evidence()) {
            case PolynomialApproximationSearch.EqualPolynomial ignored -> { }
            case PolynomialApproximationSearch.FixedMatrix fixed -> {
                work.cells(cells + fixed.residual().size() + fixed.lower().size() + fixed.diagonal().size());
                cells += fixed.diagonal().size() + fixed.residual().size() + fixed.lower().size();
                for (var row : fixed.residual()) { work.charge(1); cells += row.size(); }
                for (var row : fixed.lower()) { work.charge(1); cells += row.size(); }
            }
            case PolynomialApproximationSearch.NumericalRange range -> {
                var proof = range.margin();
                work.cells(cells + proof.steps().size() + 3L * proof.source().polynomial().terms().size());
                cells += 32 + 3L * proof.source().polynomial().terms().size() + proof.steps().size();
                for (var step : proof.steps()) {
                    work.charge(1);
                    if (step instanceof BernsteinPositivity.Leaf leaf)
                        cells += leaf.coefficients().size() + 4L * leaf.box().size();
                }
            }
        }
        work.cells(cells);
        return cells;
    }

    static void validate(PolynomialApproximationSearch.Problem source, CertificateWork work) {
        work.cells(sourceCells(source));
        work.check(source.maximumError());
        for (var coefficient : source.reference().coefficients()) work.check(coefficient);
        for (var row : source.domain().entries()) {
            for (var interval : row) { work.check(interval.lower()); work.check(interval.upper()); }
        }
    }

    static PolynomialApproximationSearch.Cost cost(int dimension, int degree) {
        long n = dimension;
        long products = Math.multiplyExact(degree, Math.multiplyExact(n, n));
        return new PolynomialApproximationSearch.Cost(degree,
            Math.addExact(products, Math.multiplyExact(degree + 1L, n)), products);
    }

    static boolean fixed(PolynomialApproximationSearch.MatrixBox domain, CertificateWork work) {
        for (var row : domain.entries()) {
            for (var interval : row) { work.charge(1); if (!interval.singleton()) return false; }
        }
        return true;
    }

    /** Gershgorin bounds for (A+A^T)/2 and (A-A^T)/(2i), uniformly over independent entry intervals. */
    static PolynomialApproximationSearch.Rectangle rectangle(PolynomialApproximationSearch.MatrixBox domain,
            CertificateWork work) {
        ExactRational lower = null;
        ExactRational upper = null;
        var imaginaryRadius = ZERO;
        var two = ExactRational.integer(2);
        for (int i = 0; i < domain.dimension(); i++) {
            var realRadius = ZERO;
            var skewRadius = ZERO;
            for (int j = 0; j < domain.dimension(); j++) {
                work.charge(1);
                if (i == j) continue;
                var a = domain.entries().get(i).get(j);
                var b = domain.entries().get(j).get(i);
                var sumLower = work.div(work.add(a.lower(), b.lower()), two);
                var sumUpper = work.div(work.add(a.upper(), b.upper()), two);
                realRadius = work.add(realRadius, maximumAbsolute(sumLower, sumUpper, work));
                var diffLower = work.div(work.sub(a.lower(), b.upper()), two);
                var diffUpper = work.div(work.sub(a.upper(), b.lower()), two);
                skewRadius = work.add(skewRadius, maximumAbsolute(diffLower, diffUpper, work));
            }
            var lo = work.sub(domain.entries().get(i).get(i).lower(), realRadius);
            var hi = work.add(domain.entries().get(i).get(i).upper(), realRadius);
            if (lower == null || lo.compareTo(lower) < 0) lower = lo;
            if (upper == null || hi.compareTo(upper) > 0) upper = hi;
            if (skewRadius.compareTo(imaginaryRadius) > 0) imaginaryRadius = skewRadius;
        }
        return new PolynomialApproximationSearch.Rectangle(new PolynomialApproximationSearch.Interval(lower, upper),
            new PolynomialApproximationSearch.Interval(work.sub(ZERO, imaginaryRadius), imaginaryRadius));
    }

    private static ExactRational maximumAbsolute(ExactRational a, ExactRational b, CertificateWork work) {
        var first = work.check(a.abs());
        var second = work.check(b.abs());
        return first.compareTo(second) >= 0 ? first : second;
    }

    static PolynomialApproximationSearch.Polynomial truncate(PolynomialApproximationSearch.Polynomial polynomial,
            int degree, CertificateWork work) {
        int size = Math.min(polynomial.coefficients().size(), degree + 1);
        work.charge(size);
        return new PolynomialApproximationSearch.Polynomial(polynomial.coefficients().subList(0, size));
    }

    static PolynomialApproximationSearch.Polynomial subtract(PolynomialApproximationSearch.Polynomial a,
            PolynomialApproximationSearch.Polynomial b, long retained, CertificateWork work) {
        int size = Math.max(a.coefficients().size(), b.coefficients().size());
        work.cells(retained + 6L * size + 32);
        var result = new ArrayList<ExactRational>(size);
        for (int i = 0; i < size; i++) result.add(work.sub(i < a.coefficients().size() ? a.coefficients().get(i) : ZERO,
            i < b.coefficients().size() ? b.coefficients().get(i) : ZERO));
        return new PolynomialApproximationSearch.Polynomial(result);
    }

    static ExactRational evaluate(PolynomialApproximationSearch.Polynomial polynomial, ExactRational x, CertificateWork work) {
        var result = polynomial.coefficients().getLast();
        for (int i = polynomial.degree() - 1; i >= 0; i--) result = work.add(work.mul(result, x), polynomial.coefficients().get(i));
        return result;
    }

    /** Newton interpolation at exact equally spaced real nodes; constants use the midpoint. */
    static PolynomialApproximationSearch.Polynomial interpolate(PolynomialApproximationSearch.Polynomial reference,
            PolynomialApproximationSearch.Interval interval, int degree, long retained, CertificateWork work) {
        work.cells(retained + 12L * (degree + 1L) + 32);
        if (degree == 0 || interval.singleton()) {
            var middle = work.div(work.add(interval.lower(), interval.upper()), ExactRational.integer(2));
            return new PolynomialApproximationSearch.Polynomial(List.of(evaluate(reference, middle, work)));
        }
        var nodes = new ExactRational[degree + 1];
        var differences = new ExactRational[degree + 1];
        var width = work.sub(interval.upper(), interval.lower());
        for (int i = 0; i <= degree; i++) {
            nodes[i] = work.add(interval.lower(), work.div(work.mul(width, ExactRational.integer(i)), ExactRational.integer(degree)));
            differences[i] = evaluate(reference, nodes[i], work);
        }
        for (int order = 1; order <= degree; order++) {
            for (int i = degree; i >= order; i--) differences[i] = work.div(work.sub(differences[i], differences[i - 1]),
                work.sub(nodes[i], nodes[i - order]));
        }
        var coefficients = new ArrayList<ExactRational>();
        coefficients.add(differences[degree]);
        for (int k = degree - 1; k >= 0; k--) {
            var next = new ArrayList<ExactRational>();
            next.add(work.sub(differences[k], work.mul(nodes[k], coefficients.getFirst())));
            for (int j = 1; j < coefficients.size(); j++)
                next.add(work.sub(coefficients.get(j - 1), work.mul(nodes[k], coefficients.get(j))));
            next.add(coefficients.getLast());
            coefficients = next;
        }
        return new PolynomialApproximationSearch.Polynomial(coefficients);
    }

    /** Expand real/imaginary parts by the binomial theorem, square, and substitute singleton axes. */
    static BernsteinPositivity.Request margin(ExactRational epsilon, PolynomialApproximationSearch.Polynomial residual,
            PolynomialApproximationSearch.Rectangle rectangle, long retained, CertificateWork work) {
        int degree = residual.degree();
        long width = 2L * degree + 1;
        work.cells(retained + 16 * width * width + 32);
        var parts = complexCoefficients(residual, work);
        var terms = new TreeMap<SparsePolynomial.Exponent, ExactRational>();
        var target = work.div(work.mul(ExactRational.integer(4), work.mul(epsilon, epsilon)), ExactRational.integer(25));
        terms.put(new SparsePolynomial.Exponent(0, 0), target);
        subtractSquare(parts.real(), terms, work);
        subtractSquare(parts.imaginary(), terms, work);
        boolean x = !rectangle.real().singleton();
        boolean y = !rectangle.imaginary().singleton();
        var substituted = substituteAxes(terms, rectangle, work);
        int boundDegree = 2 * degree;
        var degrees = x && y ? List.of(boundDegree, boundDegree) : List.of(x || y ? boundDegree : 0);
        return new BernsteinPositivity.Request(new SparsePolynomial(degrees, substituted), activeBox(rectangle));
    }

    private record ComplexCoefficients(Map<SparsePolynomial.Exponent, ExactRational> real,
                                       Map<SparsePolynomial.Exponent, ExactRational> imaginary) {}

    private static ComplexCoefficients complexCoefficients(PolynomialApproximationSearch.Polynomial residual, CertificateWork work) {
        int degree = residual.degree();
        var real = new TreeMap<SparsePolynomial.Exponent, ExactRational>();
        var imaginary = new TreeMap<SparsePolynomial.Exponent, ExactRational>();
        for (int k = 0; k <= degree; k++) {
            var binomial = BigInteger.ONE;
            for (int j = 0; j <= k; j++) {
                work.charge(1);
                var coefficient = work.mul(residual.coefficients().get(k), ExactRational.integer(binomial));
                if (j % 4 >= 2) coefficient = work.sub(ZERO, coefficient);
                if (!coefficient.isZero()) (j % 2 == 0 ? real : imaginary).put(new SparsePolynomial.Exponent(k - j, j), coefficient);
                if (j < k) {
                    work.charge(2);
                    binomial = work.check(work.check(binomial.multiply(BigInteger.valueOf(k - j))).divide(BigInteger.valueOf(j + 1L)));
                }
            }
        }
        return new ComplexCoefficients(real, imaginary);
    }

    private static Map<SparsePolynomial.Exponent, ExactRational> substituteAxes(
            Map<SparsePolynomial.Exponent, ExactRational> terms, PolynomialApproximationSearch.Rectangle rectangle,
            CertificateWork work) {
        boolean x = !rectangle.real().singleton();
        boolean y = !rectangle.imaginary().singleton();
        var substituted = new TreeMap<SparsePolynomial.Exponent, ExactRational>();
        for (var term : terms.entrySet()) {
            work.charge(1);
            var value = term.getValue();
            if (!x) value = work.mul(value, pow(rectangle.real().lower(), term.getKey().x(), work));
            if (!y) value = work.mul(value, pow(rectangle.imaginary().lower(), term.getKey().y(), work));
            var exponent = new SparsePolynomial.Exponent(x ? term.getKey().x() : y ? term.getKey().y() : 0,
                x && y ? term.getKey().y() : 0);
            substituted.put(exponent, work.add(substituted.getOrDefault(exponent, ZERO), value));
        }
        return substituted;
    }

    static List<BernsteinPositivity.Interval> activeBox(PolynomialApproximationSearch.Rectangle rectangle) {
        var box = new ArrayList<BernsteinPositivity.Interval>();
        if (!rectangle.real().singleton()) box.add(new BernsteinPositivity.Interval(rectangle.real().lower(), rectangle.real().upper()));
        if (!rectangle.imaginary().singleton()) box.add(new BernsteinPositivity.Interval(rectangle.imaginary().lower(), rectangle.imaginary().upper()));
        if (box.isEmpty()) box.add(new BernsteinPositivity.Interval(ExactRational.NEGATIVE_ONE, ONE));
        return List.copyOf(box);
    }

    private static void subtractSquare(Map<SparsePolynomial.Exponent, ExactRational> part,
            Map<SparsePolynomial.Exponent, ExactRational> result, CertificateWork work) {
        for (var a : part.entrySet()) {
            for (var b : part.entrySet()) {
                var exponent = new SparsePolynomial.Exponent(a.getKey().x() + b.getKey().x(), a.getKey().y() + b.getKey().y());
                result.put(exponent, work.sub(result.getOrDefault(exponent, ZERO), work.mul(a.getValue(), b.getValue())));
            }
        }
    }

    static ExactRational pow(ExactRational value, int exponent, CertificateWork work) {
        var result = ONE;
        while (exponent > 0) {
            if ((exponent & 1) != 0) result = work.mul(result, value);
            exponent >>>= 1;
            if (exponent != 0) value = work.mul(value, value);
        }
        return result;
    }

    static Optional<PolynomialApproximationSearch.FixedMatrix> fixedEvidence(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.Polynomial residual, long retained, CertificateWork work) {
        int n = source.domain().dimension();
        work.cells(retained + 20L * n * (n + 1L) + 4L * residual.coefficients().size() + 32);
        var value = evaluateFixedMatrix(source, residual, work);
        var schur = normMargin(value, source.maximumError(), work);
        return factorNormMargin(value, schur, work);
    }

    private static ExactRational[][] evaluateFixedMatrix(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.Polynomial residual, CertificateWork work) {
        int n = source.domain().dimension();
        var matrix = new ExactRational[n][n];
        var value = zeroMatrix(n, work);
        for (int i = 0; i < n; i++) {
            value[i][i] = residual.coefficients().getLast();
            for (int j = 0; j < n; j++) { work.charge(1); matrix[i][j] = source.domain().entries().get(i).get(j).lower(); }
        }
        for (int degree = residual.degree() - 1; degree >= 0; degree--) {
            value = multiply(value, matrix, work);
            for (int i = 0; i < n; i++) value[i][i] = work.add(value[i][i], residual.coefficients().get(degree));
        }
        return value;
    }

    private static ExactRational[][] normMargin(ExactRational[][] value, ExactRational epsilon, CertificateWork work) {
        int n = value.length;
        var schur = zeroMatrix(n, work);
        var epsilonSquared = work.mul(epsilon, epsilon);
        for (int i = 0; i < n; i++) {
            for (int j = i; j < n; j++) {
                var entry = i == j ? epsilonSquared : ZERO;
                for (int k = 0; k < n; k++) entry = work.sub(entry, work.mul(value[k][i], value[k][j]));
                schur[i][j] = entry;
            }
        }
        return schur;
    }

    private static Optional<PolynomialApproximationSearch.FixedMatrix> factorNormMargin(
            ExactRational[][] value, ExactRational[][] schur, CertificateWork work) {
        int n = value.length;
        var lower = zeroMatrix(n, work);
        var diagonal = new ExactRational[n];
        for (int k = 0; k < n; k++) {
            lower[k][k] = ONE;
            var pivot = work.check(schur[k][k]);
            if (pivot.signum() < 0) return Optional.empty();
            diagonal[k] = pivot;
            if (pivot.isZero()) {
                for (int j = k + 1; j < n; j++) { work.charge(1); if (!schur[k][j].isZero()) return Optional.empty(); }
            } else {
                for (int i = k + 1; i < n; i++) {
                    lower[i][k] = work.div(schur[k][i], pivot);
                    for (int j = i; j < n; j++) schur[i][j] = work.sub(schur[i][j], work.mul(lower[i][k], schur[k][j]));
                }
            }
        }
        return Optional.of(new PolynomialApproximationSearch.FixedMatrix(snapshot(value, work), snapshot(lower, work), List.of(diagonal)));
    }

    private static ExactRational[][] zeroMatrix(int n, CertificateWork work) {
        work.charge((long) n * n);
        var result = new ExactRational[n][n];
        for (var row : result) Arrays.fill(row, ZERO);
        return result;
    }

    private static ExactRational[][] multiply(ExactRational[][] a, ExactRational[][] b, CertificateWork work) {
        var result = zeroMatrix(a.length, work);
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < a.length; j++) {
                for (int k = 0; k < a.length; k++) result[i][j] = work.add(result[i][j], work.mul(a[i][k], b[k][j]));
            }
        }
        return result;
    }

    private static List<List<ExactRational>> snapshot(ExactRational[][] matrix, CertificateWork work) {
        var result = new ArrayList<List<ExactRational>>();
        for (var row : matrix) { work.charge(row.length); result.add(List.of(row)); }
        return List.copyOf(result);
    }
}
