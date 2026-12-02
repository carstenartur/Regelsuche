package de.regelsuche.math.algorithms.positivity;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap.Certificate;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap.Factorization;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap.Problem;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap.Status;
import de.regelsuche.scalar.ExactRational;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.BooleanSupplier;

/** Reconstructs both supplied Gram factorizations directly, without running LDL search. */
public final class FiniteSpectralGapVerifier {
    private FiniteSpectralGapVerifier() {}

    public record Verification(Status status, String reason, long work,
                               OptionalInt positiveEigenvalues, OptionalInt zeroEigenvalues) {
        public boolean valid() { return status == Status.VERIFIED; }
    }

    /**
     * A verified rank zero result is a vacuous positive-spectrum bound. A full-rank result
     * has no zero ground state. The claim only concerns the supplied finite matrix.
     */
    public static Verification verify(Problem source, Certificate certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(1);
            if (certificate == null) return invalid("MISSING_CERTIFICATE", work);
            int n = source.matrix().size();
            work.cells(n);
            work.charge(n);
            if (n != certificate.source().matrix().size()) return invalid("SOURCE_MISMATCH", work);
            if (!shape(certificate.hamiltonian(), n) || !shape(certificate.residual(), n)) {
                return invalid("FACTOR_SHAPE", work);
            }
            long matrixCells = FiniteSpectralGap.matrixCells(n);
            // Original matrix and gap, two lower matrices and their diagonal vectors.
            long cells = 3 * matrixCells + 2L * n + 1;
            if (source != certificate.source()) cells++; // separate claimed gap
            if (source.matrix() != certificate.source().matrix()) cells += matrixCells;
            work.cells(cells);
            if (!work.check(source.gap()).equals(work.check(certificate.source().gap()))) return invalid("SOURCE_MISMATCH", work);
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    var value = work.check(source.matrix().get(i).get(j));
                    if (!value.equals(work.check(certificate.source().matrix().get(i).get(j)))) return invalid("SOURCE_MISMATCH", work);
                    if (!value.equals(work.check(source.matrix().get(j).get(i)))) return invalid("ASYMMETRIC_MATRIX", work);
                }
            }
            int rank = checkFactor(source, certificate.hamiltonian(), false, work);
            if (rank < 0) return invalid("H_FACTORIZATION", work);
            if (checkFactor(source, certificate.residual(), true, work) < 0) return invalid("GAP_FACTORIZATION", work);
            work.charge(0);
            return new Verification(Status.VERIFIED, rank == 0 ? "VERIFIED_ZERO_OPERATOR" : "VERIFIED",
                work.used(), OptionalInt.of(rank), OptionalInt.of(n - rank));
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used(), OptionalInt.empty(), OptionalInt.empty());
        }
    }

    private static boolean shape(Factorization factor, int n) {
        if (factor.lower().size() != n || factor.diagonal().size() != n) return false;
        for (var row : factor.lower()) if (row.size() != n) return false;
        return true;
    }

    private static int checkFactor(Problem source, Factorization factor, boolean residual, CertificateWork work) {
        int n = source.matrix().size();
        int rank = 0;
        for (int i = 0; i < n; i++) {
            var weight = work.check(factor.diagonal().get(i));
            if (weight.signum() < 0) return -1;
            if (!weight.isZero()) rank++;
            for (int j = 0; j < n; j++) {
                var value = work.check(factor.lower().get(i).get(j));
                if (j > i && !value.isZero() || j == i && !value.equals(ONE)) return -1;
            }
        }
        for (int i = 0; i < n; i++) {
            for (int j = i; j < n; j++) {
                var reconstructed = ZERO;
                for (int k = 0; k <= i; k++) {
                    var product = work.mul(factor.lower().get(i).get(k), factor.lower().get(j).get(k));
                    reconstructed = work.add(reconstructed, work.mul(product, factor.diagonal().get(k)));
                }
                ExactRational expected = source.matrix().get(i).get(j);
                if (residual) {
                    var square = ZERO;
                    for (int k = 0; k < n; k++) {
                        square = work.add(square, work.mul(source.matrix().get(i).get(k), source.matrix().get(k).get(j)));
                    }
                    expected = work.sub(square, work.mul(source.gap(), expected));
                }
                if (!reconstructed.equals(expected)) return -1;
            }
        }
        return rank;
    }

    private static Verification invalid(String reason, CertificateWork work) {
        work.charge(0);
        return new Verification(Status.INVALID, reason, work.used(), OptionalInt.empty(), OptionalInt.empty());
    }
}
