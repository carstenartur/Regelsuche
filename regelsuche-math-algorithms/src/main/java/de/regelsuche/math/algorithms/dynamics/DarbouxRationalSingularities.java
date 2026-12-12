package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;

/**
 * Exact rational singularities of separated quadratic or bilinear planar fields.
 * Bilinear elimination reduces to a univariate polynomial of degree at most two.
 * Unsupported fields, nonisolated sets and resource stops are explicitly inconclusive.
 * Completeness concerns rational points; algebraic irrational points are outside this contract.
 */
public final class DarbouxRationalSingularities {
    private DarbouxRationalSingularities() { }
    public enum Status { COMPLETE_RATIONAL_POINTS, INCONCLUSIVE }
    public record Result(DarbouxPolynomials.Field source, Status status, List<DarbouxPolynomials.Point> points,
            String reason, long work) {
        public Result { Objects.requireNonNull(source); Objects.requireNonNull(status); points = List.copyOf(points); }
    }
    private record BilinearCoefficients(ExactRational constant, ExactRational x, ExactRational y, ExactRational xy) { }

    public static Result discover(DarbouxPolynomials.Field field, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(field);
        var work = new CertificateWork(limits, cancellation);
        var points = new ArrayList<DarbouxPolynomials.Point>();
        try {
            work.charge(1);
            String reason = "RATIONAL_SINGULARITIES_COMPLETE";
            if (separated(field.dx(), 0, work) && separated(field.dy(), 1, work)) {
                reason = discoverSeparated(field, points, work);
            } else if (bilinear(field.dx(), work) && bilinear(field.dy(), work)) {
                discoverBilinear(field, points, work);
            } else throw new CertificateWork.Stop("UNSUPPORTED_RATIONAL_SINGULARITY_FIELD");
            return new Result(field, Status.COMPLETE_RATIONAL_POINTS, points, reason, work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(field, Status.INCONCLUSIVE, points, stop.getMessage(), work.used());
        }
    }

    private static String discoverSeparated(DarbouxPolynomials.Field field, List<DarbouxPolynomials.Point> points,
            CertificateWork work) {
        var xs = roots(coordinate(field.dx(), 0, work), work);
        var ys = roots(coordinate(field.dy(), 1, work), work);
        if (xs != null && xs.isEmpty() || ys != null && ys.isEmpty()) return "NO_RATIONAL_SINGULARITIES";
        if (xs == null || ys == null) throw new CertificateWork.Stop("NONISOLATED_RATIONAL_SINGULARITIES");
        for (var x : xs) for (var y : ys) retain(field, x, y, points, work);
        return "RATIONAL_SINGULARITIES_COMPLETE";
    }

    private static void discoverBilinear(DarbouxPolynomials.Field field, List<DarbouxPolynomials.Point> points,
            CertificateWork work) {
        var first = bilinearCoefficients(field.dx(), work);
        var second = bilinearCoefficients(field.dy(), work);
        var xs = roots(eliminant(first, second, work), work);
        if (xs == null) throw new CertificateWork.Stop("SINGULARITY_ELIMINANT_IDENTICALLY_ZERO");
        for (var x : xs) retainBilinearPoint(field, first, second, x, points, work);
    }

    private static BilinearCoefficients bilinearCoefficients(SparsePolynomial<ExactRational> polynomial, CertificateWork work) {
        return new BilinearCoefficients(coefficient(polynomial, 0, 0, work), coefficient(polynomial, 1, 0, work),
            coefficient(polynomial, 0, 1, work), coefficient(polynomial, 1, 1, work));
    }

    /** For A(x)+B(x)y=0 and C(x)+E(x)y=0, every singular point satisfies A(x)E(x)-C(x)B(x)=0. */
    private static ExactRational[] eliminant(BilinearCoefficients first, BilinearCoefficients second, CertificateWork work) {
        return new ExactRational[]{work.sub(work.mul(first.constant(), second.y()), work.mul(second.constant(), first.y())),
            work.sub(work.add(work.mul(first.constant(), second.xy()), work.mul(first.x(), second.y())),
                work.add(work.mul(second.constant(), first.xy()), work.mul(second.x(), first.y()))),
            work.sub(work.mul(first.x(), second.xy()), work.mul(second.x(), first.xy()))};
    }

    private static void retainBilinearPoint(DarbouxPolynomials.Field field, BilinearCoefficients first,
            BilinearCoefficients second, ExactRational x, List<DarbouxPolynomials.Point> points, CertificateWork work) {
        var firstConstant = work.add(first.constant(), work.mul(first.x(), x));
        var firstSlope = work.add(first.y(), work.mul(first.xy(), x));
        var secondConstant = work.add(second.constant(), work.mul(second.x(), x));
        var secondSlope = work.add(second.y(), work.mul(second.xy(), x));
        if (firstSlope.isZero() && secondSlope.isZero()) {
            if (firstConstant.isZero() && secondConstant.isZero())
                throw new CertificateWork.Stop("NONISOLATED_RATIONAL_SINGULARITIES");
            return;
        }
        var y = firstSlope.isZero() ? work.div(secondConstant.negate(), secondSlope)
            : work.div(firstConstant.negate(), firstSlope);
        retain(field, x, y, points, work);
    }

    private static boolean separated(SparsePolynomial<ExactRational> polynomial, int axis, CertificateWork work) {
        work.charge(polynomial.termCount());
        return polynomial.totalDegree() <= 2 && polynomial.terms().keySet().stream().allMatch(m -> m.exponent(1 - axis) == 0);
    }
    private static boolean bilinear(SparsePolynomial<ExactRational> polynomial, CertificateWork work) {
        work.charge(polynomial.termCount());
        return polynomial.terms().keySet().stream().allMatch(m -> m.exponent(0) <= 1 && m.exponent(1) <= 1);
    }
    private static ExactRational[] coordinate(SparsePolynomial<ExactRational> polynomial, int axis, CertificateWork work) {
        var result = new ExactRational[3];
        for (int i = 0; i <= 2; i++) result[i] = coefficient(polynomial, axis == 0 ? i : 0, axis == 1 ? i : 0, work);
        return result;
    }
    private static ExactRational coefficient(SparsePolynomial<ExactRational> polynomial, int x, int y, CertificateWork work) {
        return work.check(polynomial.terms().getOrDefault(Monomial.of(x, y), ExactRational.ZERO));
    }

    /** Null denotes the identically zero polynomial; an empty list denotes no rational root. */
    private static List<ExactRational> roots(ExactRational[] coefficients, CertificateWork work) {
        var a = coefficients[2]; var b = coefficients[1]; var c = coefficients[0];
        if (a.isZero()) {
            if (b.isZero()) return c.isZero() ? null : List.of();
            return List.of(work.div(c.negate(), b));
        }
        var discriminant = work.sub(work.mul(b, b), work.mul(ExactRational.integer(4), work.mul(a, c)));
        if (discriminant.numerator().signum() < 0) return List.of();
        var numerator = work.check(discriminant.numerator().sqrt());
        var denominator = work.check(discriminant.denominator().sqrt());
        if (!numerator.multiply(numerator).equals(discriminant.numerator())
                || !denominator.multiply(denominator).equals(discriminant.denominator())) return List.of();
        var root = new ExactRational(numerator, denominator); var divisor = work.mul(ExactRational.integer(2), a);
        var result = new TreeSet<ExactRational>();
        result.add(work.div(work.add(b.negate(), root), divisor));
        result.add(work.div(work.sub(b.negate(), root), divisor));
        return List.copyOf(result);
    }

    private static void retain(DarbouxPolynomials.Field field, ExactRational x, ExactRational y,
            List<DarbouxPolynomials.Point> points, CertificateWork work) {
        if (Math.max(Math.max(x.numerator().abs().bitLength(), x.denominator().bitLength()),
                Math.max(y.numerator().abs().bitLength(), y.denominator().bitLength())) > DarbouxPolynomials.MAX_INPUT_BITS)
            throw new CertificateWork.Stop("SINGULARITY_INPUT_BIT_LIMIT");
        var point = new DarbouxPolynomials.Point(x, y);
        if (!DarbouxArithmetic.evaluate(field.dx(), point, work).isZero()
                || !DarbouxArithmetic.evaluate(field.dy(), point, work).isZero()) return;
        work.cells(3L * (points.size() + 1));
        if (!points.contains(point)) points.add(point);
    }
}
