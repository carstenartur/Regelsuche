package de.regelsuche.math.algorithms.approximation;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** A verified, reusable exact-rational matrix-vector Horner plan. This is not a floating-point contract. */
public final class RationalHornerPlan {
    private final PolynomialApproximationSearch.Problem source;
    private final PolynomialApproximationSearch.Polynomial polynomial;
    private final PolynomialApproximationSearch.Cost cost;

    RationalHornerPlan(PolynomialApproximationSearch.Problem source,
            PolynomialApproximationSearch.Polynomial polynomial, PolynomialApproximationSearch.Cost cost) {
        this.source = source;
        this.polynomial = polynomial;
        this.cost = cost;
    }

    public PolynomialApproximationSearch.Problem source() { return source; }
    public PolynomialApproximationSearch.Polynomial polynomial() { return polynomial; }
    public PolynomialApproximationSearch.Cost cost() { return cost; }

    public enum Status { APPLIED, OUTSIDE_DOMAIN, UNAVAILABLE }
    public record Application(Status status, String reason, long work, Optional<List<ExactRational>> value) {}

    /** Snapshots inputs, checks every matrix entry against the certified box, then executes p(A)v exactly. */
    public Application apply(List<List<ExactRational>> matrix, List<ExactRational> vector,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(matrix);
        Objects.requireNonNull(vector);
        var work = new CertificateWork(limits, cancellation);
        try {
            int n = source.domain().dimension();
            work.cells(ApproximationArithmetic.sourceCells(source) + polynomial.coefficients().size()
                + 4L * n * (n + 1L) + 8L * n + 32);
            work.charge(1);
            if (matrix.size() != n || vector.size() != n) return outside("INPUT_SHAPE", work);
            var ownedMatrix = new ArrayList<List<ExactRational>>(n);
            var ownedVector = new ArrayList<ExactRational>(n);
            for (int i = 0; i < n; i++) {
                var row = matrix.get(i);
                if (row.size() != n) return outside("INPUT_SHAPE", work);
                var ownedRow = new ArrayList<ExactRational>(n);
                for (int j = 0; j < n; j++) {
                    var value = work.check(row.get(j));
                    var interval = source.domain().entries().get(i).get(j);
                    work.check(interval.lower()); work.check(interval.upper());
                    if (value.compareTo(interval.lower()) < 0 || value.compareTo(interval.upper()) > 0)
                        return outside("MATRIX_OUTSIDE_CERTIFIED_BOX", work);
                    ownedRow.add(value);
                }
                ownedMatrix.add(List.copyOf(ownedRow));
                ownedVector.add(work.check(vector.get(i)));
            }
            var accumulator = new ArrayList<ExactRational>(n);
            for (var value : ownedVector) accumulator.add(work.mul(polynomial.coefficients().getLast(), value));
            for (int degree = polynomial.degree() - 1; degree >= 0; degree--) {
                var next = new ArrayList<ExactRational>(n);
                for (int i = 0; i < n; i++) {
                    var sum = work.mul(ownedMatrix.get(i).getFirst(), accumulator.getFirst());
                    for (int j = 1; j < n; j++) sum = work.add(sum, work.mul(ownedMatrix.get(i).get(j), accumulator.get(j)));
                    next.add(work.add(sum, work.mul(polynomial.coefficients().get(degree), ownedVector.get(i))));
                }
                accumulator = next;
            }
            work.charge(n);
            return new Application(Status.APPLIED, "EXACT_RATIONAL_APPLICATION", work.used(), Optional.of(List.copyOf(accumulator)));
        } catch (CertificateWork.Stop stop) {
            return new Application(Status.UNAVAILABLE, stop.getMessage(), work.used(), Optional.empty());
        }
    }

    private static Application outside(String reason, CertificateWork work) {
        return new Application(Status.OUTSIDE_DOMAIN, reason, work.used(), Optional.empty());
    }
}
