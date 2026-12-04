package de.regelsuche.math.algorithms.approximation;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.math.algorithms.positivity.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Independently checks the original operator domain, polynomial error, evidence and executable cost. */
public final class PolynomialApproximationVerifier {
    private PolynomialApproximationVerifier() {}

    public record Verification(boolean valid, String reason, long work) {}
    public record Preparation(boolean valid, String reason, long work, Optional<RationalHornerPlan> plan) {}

    public static Verification verify(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.Certificate certificate, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            ApproximationArithmetic.validate(source, work);
            long retained = ApproximationArithmetic.sourceCells(source) + ApproximationArithmetic.certificateCells(certificate, work);
            work.cells(retained + 32);
            if (!sameSource(source, certificate.source(), work)) return rejected("SOURCE_MISMATCH", work);
            for (var coefficient : certificate.candidate().coefficients()) work.check(coefficient);
            int n = source.domain().dimension();
            int degree = certificate.candidate().degree();
            long expectedAdditions = (long) degree * n * n;
            long expectedProducts = (long) n * (degree * (long) n + degree + 1L);
            var cost = certificate.cost();
            if (cost.matrixVectorProducts() != degree || cost.scalarMultiplications() != expectedProducts
                    || cost.scalarAdditions() != expectedAdditions) return rejected("COST_MISMATCH", work);
            var residual = difference(source.reference(), certificate.candidate(), retained, work);
            retained += residual.coefficients().size();
            boolean accepted;
            switch (certificate.evidence()) {
                case PolynomialApproximationSearch.EqualPolynomial ignored ->
                    accepted = residual.degree() == 0 && residual.coefficients().getFirst().isZero();
                case PolynomialApproximationSearch.FixedMatrix fixed ->
                    accepted = fixedMatrix(source, residual, fixed, retained, work);
                case PolynomialApproximationSearch.NumericalRange range -> {
                    var rectangle = replayRectangle(source.domain(), work);
                    if (!sameRectangle(rectangle, range.rectangle(), work)) return rejected("NUMERICAL_RANGE_MISMATCH", work);
                    if (!marginIdentity(source.maximumError(), residual, rectangle, range.margin().source(), retained, work))
                        return rejected("RESIDUAL_POLYNOMIAL_IDENTITY", work);
                    var replay = BernsteinPositivity.verify(range.margin().source(), range.margin(),
                        work.remainingLimits(retained + 4L * residual.coefficients().size() + 64), cancellation);
                    work.chargeCompleted(replay.work());
                    if (!replay.valid()) return rejected("CONTINUUM_" + replay.reason(), work);
                    accepted = true;
                }
                default -> throw new IllegalStateException("UNKNOWN_EVIDENCE");
            }
            work.charge(0);
            return new Verification(accepted, accepted ? "VERIFIED_OPERATOR_ERROR" : "ERROR_EVIDENCE_MISMATCH", work.used());
        } catch (CertificateWork.Stop stop) {
            return rejected(stop.getMessage(), work);
        }
    }

    /** A plan is created only after the entire certificate has been independently accepted. */
    public static Preparation prepare(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.Certificate certificate, IterationLimits limits, BooleanSupplier cancellation) {
        var verified = verify(source, certificate, limits, cancellation);
        return new Preparation(verified.valid(), verified.reason(), verified.work(), verified.valid()
            ? Optional.of(new RationalHornerPlan(source, certificate.candidate(), certificate.cost())) : Optional.empty());
    }

    private static boolean sameSource(PolynomialApproximationSearch.Problem a,
            PolynomialApproximationSearch.Problem b, CertificateWork work) {
        ApproximationArithmetic.validate(b, work);
        if (!a.maximumError().equals(b.maximumError()) || a.domain().dimension() != b.domain().dimension()
                || a.reference().coefficients().size() != b.reference().coefficients().size()) return false;
        for (int i = 0; i < a.reference().coefficients().size(); i++) {
            work.charge(1);
            if (!a.reference().coefficients().get(i).equals(b.reference().coefficients().get(i))) return false;
        }
        for (int i = 0; i < a.domain().dimension(); i++) {
            for (int j = 0; j < a.domain().dimension(); j++) {
                work.charge(1);
                if (!a.domain().entries().get(i).get(j).equals(b.domain().entries().get(i).get(j))) return false;
            }
        }
        return true;
    }

    private static PolynomialApproximationSearch.Polynomial difference(PolynomialApproximationSearch.Polynomial a,
            PolynomialApproximationSearch.Polynomial b, long retained, CertificateWork work) {
        int size = Math.max(a.coefficients().size(), b.coefficients().size());
        // The builder and immutable snapshots coexist before canonical trailing-zero removal.
        work.cells(retained + 6L * size + 32);
        var coefficients = new ArrayList<ExactRational>(size);
        for (int k = 0; k <= Math.max(a.degree(), b.degree()); k++) {
            var left = k <= a.degree() ? a.coefficients().get(k) : ZERO;
            var right = k <= b.degree() ? b.coefficients().get(k) : ZERO;
            coefficients.add(work.sub(left, right));
        }
        return new PolynomialApproximationSearch.Polynomial(coefficients);
    }

    /** Independent power-sum evaluation, followed by direct LDL product reconstruction. */
    private static boolean fixedMatrix(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.Polynomial residual, PolynomialApproximationSearch.FixedMatrix evidence,
            long retained, CertificateWork work) {
        int n = source.domain().dimension();
        work.cells(retained + 12L * n * (n + 1L) + 32);
        if (!fixedShapeAndSigns(source, evidence, work)) return false;
        var sum = powerSum(source.domain(), residual, work);
        return normIdentity(source.maximumError(), sum, evidence, work);
    }

    private static boolean fixedShapeAndSigns(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.FixedMatrix evidence, CertificateWork work) {
        int n = source.domain().dimension();
        if (evidence.residual().size() != n || evidence.lower().size() != n || evidence.diagonal().size() != n) return false;
        for (int i = 0; i < n; i++) {
            if (evidence.residual().get(i).size() != n || evidence.lower().get(i).size() != n) return false;
            if (work.check(evidence.diagonal().get(i)).signum() < 0) return false;
            for (int j = 0; j < n; j++) {
                work.charge(1);
                if (!source.domain().entries().get(i).get(j).singleton()) return false;
                var value = work.check(evidence.lower().get(i).get(j));
                work.check(evidence.residual().get(i).get(j));
                if (j > i && !value.isZero() || i == j && !value.isOne()) return false;
            }
        }
        return true;
    }

    private static ExactRational[][] powerSum(PolynomialApproximationSearch.MatrixBox domain,
            PolynomialApproximationSearch.Polynomial residual, CertificateWork work) {
        int n = domain.dimension();
        var sum = zeros(n, work);
        var power = zeros(n, work);
        for (int i = 0; i < n; i++) power[i][i] = ONE;
        for (int exponent = 0; exponent <= residual.degree(); exponent++) {
            var coefficient = residual.coefficients().get(exponent);
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) sum[i][j] = work.add(sum[i][j], work.mul(coefficient, power[i][j]));
            }
            if (exponent != residual.degree()) {
                power = nextPower(domain, power, work);
            }
        }
        return sum;
    }

    private static ExactRational[][] nextPower(PolynomialApproximationSearch.MatrixBox domain,
            ExactRational[][] power, CertificateWork work) {
        int n = domain.dimension();
        var next = zeros(n, work);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                for (int k = 0; k < n; k++) next[i][j] = work.add(next[i][j],
                    work.mul(domain.entries().get(i).get(k).lower(), power[k][j]));
            }
        }
        return next;
    }

    private static boolean normIdentity(ExactRational epsilon, ExactRational[][] sum,
            PolynomialApproximationSearch.FixedMatrix evidence, CertificateWork work) {
        int n = sum.length;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                work.charge(1);
                if (!sum[i][j].equals(evidence.residual().get(i).get(j))) return false;
            }
        }
        var epsilonSquared = work.mul(epsilon, epsilon);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                var expected = i == j ? epsilonSquared : ZERO;
                var reconstructed = ZERO;
                for (int k = 0; k < n; k++) {
                    expected = work.sub(expected, work.mul(sum[k][i], sum[k][j]));
                    reconstructed = work.add(reconstructed, work.mul(work.mul(evidence.lower().get(i).get(k),
                        evidence.diagonal().get(k)), evidence.lower().get(j).get(k)));
                }
                if (!expected.equals(reconstructed)) return false;
            }
        }
        return true;
    }

    /** Replays twice the Hermitian row bounds, dividing only after each row is accumulated. */
    private static PolynomialApproximationSearch.Rectangle replayRectangle(PolynomialApproximationSearch.MatrixBox domain,
            CertificateWork work) {
        var two = ExactRational.integer(2);
        ExactRational left = null;
        ExactRational right = null;
        var radius = ZERO;
        for (int row = domain.dimension() - 1; row >= 0; row--) {
            var lo = work.mul(two, domain.entries().get(row).get(row).lower());
            var hi = work.mul(two, domain.entries().get(row).get(row).upper());
            var skew = ZERO;
            for (int column = domain.dimension() - 1; column >= 0; column--) {
                if (row == column) continue;
                var a = domain.entries().get(row).get(column);
                var b = domain.entries().get(column).get(row);
                var first = work.check(work.add(a.lower(), b.lower()).abs());
                var second = work.check(work.add(a.upper(), b.upper()).abs());
                var sumRadius = first.compareTo(second) >= 0 ? first : second;
                lo = work.sub(lo, sumRadius);
                hi = work.add(hi, sumRadius);
                first = work.check(work.sub(a.lower(), b.upper()).abs());
                second = work.check(work.sub(a.upper(), b.lower()).abs());
                skew = work.add(skew, first.compareTo(second) >= 0 ? first : second);
            }
            lo = work.div(lo, two);
            hi = work.div(hi, two);
            skew = work.div(skew, two);
            if (left == null || lo.compareTo(left) < 0) left = lo;
            if (right == null || hi.compareTo(right) > 0) right = hi;
            if (skew.compareTo(radius) > 0) radius = skew;
        }
        return new PolynomialApproximationSearch.Rectangle(new PolynomialApproximationSearch.Interval(left, right),
            new PolynomialApproximationSearch.Interval(work.sub(ZERO, radius), radius));
    }

    private static boolean sameRectangle(PolynomialApproximationSearch.Rectangle a,
            PolynomialApproximationSearch.Rectangle b, CertificateWork work) {
        work.check(b.real().lower()); work.check(b.real().upper());
        work.check(b.imaginary().lower()); work.check(b.imaginary().upper());
        return a.equals(b);
    }

    /**
     * A full rational interpolation grid proves the bounded-degree identity. This grid is only
     * an algebraic identity check; the separate Bernstein replay supplies the continuum inequality.
     */
    private static boolean marginIdentity(ExactRational epsilon, PolynomialApproximationSearch.Polynomial residual,
            PolynomialApproximationSearch.Rectangle rectangle, BernsteinPositivity.Request margin,
            long retained, CertificateWork work) {
        boolean realActive = !rectangle.real().singleton();
        boolean imaginaryActive = !rectangle.imaginary().singleton();
        long twiceDegree = 2L * residual.degree();
        work.cells(retained + 4L * (twiceDegree + 1) * (twiceDegree + 1) + 32);
        int dx = realActive || imaginaryActive ? (int) twiceDegree : 0;
        int dy = realActive && imaginaryActive ? (int) twiceDegree : 0;
        var expectedDegrees = realActive && imaginaryActive ? List.of(dx, dy) : List.of(dx);
        if (!margin.polynomial().degrees().equals(expectedDegrees)) return false;
        var expectedBox = new ArrayList<BernsteinPositivity.Interval>();
        if (realActive) expectedBox.add(new BernsteinPositivity.Interval(rectangle.real().lower(), rectangle.real().upper()));
        if (imaginaryActive) expectedBox.add(new BernsteinPositivity.Interval(rectangle.imaginary().lower(), rectangle.imaginary().upper()));
        if (expectedBox.isEmpty()) expectedBox.add(new BernsteinPositivity.Interval(ExactRational.NEGATIVE_ONE, ONE));
        if (!margin.box().equals(expectedBox)) return false;
        var threshold = work.div(work.mul(work.mul(epsilon, epsilon), ExactRational.integer(4)), ExactRational.integer(25));
        for (int i = 0; i <= dx; i++) {
            var x = point(expectedBox.getFirst(), i, dx, work);
            for (int j = 0; j <= dy; j++) {
                var y = dy == 0 ? ZERO : point(expectedBox.getLast(), j, dy, work);
                var point = complexPoint(rectangle, x, y, realActive, imaginaryActive);
                var expected = scalarMargin(residual, point.real(), point.imaginary(), threshold, work);
                var actual = sparseValue(margin.polynomial(), x, y, work);
                if (!expected.equals(actual)) return false;
            }
        }
        return true;
    }

    private record ComplexPoint(ExactRational real, ExactRational imaginary) {}

    private static ComplexPoint complexPoint(PolynomialApproximationSearch.Rectangle rectangle,
            ExactRational x, ExactRational y, boolean realActive, boolean imaginaryActive) {
        var real = realActive ? x : rectangle.real().lower();
        var imaginary = imaginaryActive ? realActive ? y : x : rectangle.imaginary().lower();
        return new ComplexPoint(real, imaginary);
    }

    private static ExactRational scalarMargin(PolynomialApproximationSearch.Polynomial residual,
            ExactRational real, ExactRational imaginary, ExactRational threshold, CertificateWork work) {
        var re = residual.coefficients().getLast();
        var im = ZERO;
        for (int k = residual.degree() - 1; k >= 0; k--) {
            var nextReal = work.add(work.sub(work.mul(re, real), work.mul(im, imaginary)), residual.coefficients().get(k));
            im = work.add(work.mul(re, imaginary), work.mul(im, real));
            re = nextReal;
        }
        return work.sub(work.sub(threshold, work.mul(re, re)), work.mul(im, im));
    }

    private static ExactRational sparseValue(SparsePolynomial polynomial, ExactRational x, ExactRational y, CertificateWork work) {
        var result = ZERO;
        for (var term : polynomial.terms().entrySet()) {
            result = work.add(result, work.mul(work.check(term.getValue()), work.mul(
                ApproximationArithmetic.pow(x, term.getKey().x(), work),
                ApproximationArithmetic.pow(y, term.getKey().y(), work))));
        }
        return result;
    }

    private static ExactRational point(BernsteinPositivity.Interval interval, int index, int degree, CertificateWork work) {
        return degree == 0 ? interval.lower() : work.add(interval.lower(), work.div(
            work.mul(work.sub(interval.upper(), interval.lower()), ExactRational.integer(index)), ExactRational.integer(degree)));
    }

    private static ExactRational[][] zeros(int n, CertificateWork work) {
        work.charge((long) n * n);
        var matrix = new ExactRational[n][n];
        for (var row : matrix) Arrays.fill(row, ZERO);
        return matrix;
    }

    private static Verification rejected(String reason, CertificateWork work) {
        return new Verification(false, reason, work.used());
    }
}
