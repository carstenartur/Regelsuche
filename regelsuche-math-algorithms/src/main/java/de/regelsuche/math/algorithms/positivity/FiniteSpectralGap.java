package de.regelsuche.math.algorithms.positivity;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.RandomAccess;
import java.util.function.BooleanSupplier;

/** Exact finite-dimensional positive-spectrum bounds, with independently checked LDL evidence. */
public final class FiniteSpectralGap {
    private FiniteSpectralGap() {}

    public enum Status { VERIFIED, INVALID, UNAVAILABLE }

    /** Claims H is PSD and every positive eigenvalue of H is at least {@code gap}. */
    public record Problem(List<List<ExactRational>> matrix, ExactRational gap) {
        public Problem {
            Objects.requireNonNull(matrix);
            Objects.requireNonNull(gap);
            if (matrix.isEmpty() || gap.signum() <= 0) throw new IllegalArgumentException("INVALID_GAP_PROBLEM");
            if (!(matrix instanceof SquareMatrix)) matrix = new SquareMatrix(matrix);
        }
    }

    /** A unit lower-triangular L and nonnegative diagonal D, asserting A = LDL^T. */
    public record Factorization(List<List<ExactRational>> lower, List<ExactRational> diagonal) {
        public Factorization {
            lower = snapshot(lower);
            diagonal = List.copyOf(diagonal);
        }
    }

    public record Certificate(Problem source, Factorization hamiltonian, Factorization residual) {
        public Certificate {
            Objects.requireNonNull(source);
            Objects.requireNonNull(hamiltonian);
            Objects.requireNonNull(residual);
        }
    }

    public record Result(Status status, String reason, long work, Optional<Certificate> certificate,
                         int candidatesChecked) {}

    public static Result certify(Problem problem, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            var certificate = construct(problem, work, cancellation, 0);
            return new Result(Status.VERIFIED, "VERIFIED", work.used(), Optional.of(certificate), 1);
        } catch (InvalidMatrix invalid) {
            return new Result(Status.INVALID, invalid.getMessage(), work.used(), Optional.empty(), 1);
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, stop.getMessage(), work.used(), Optional.empty(), 0);
        }
    }

    /**
     * Returns the largest verified bound in the supplied finite list. All attempts are paid.
     * An interrupted search returns no certificate; an exhausted list is not a no-gap theorem.
     */
    public static Result search(List<List<ExactRational>> matrix, List<ExactRational> candidates,
            IterationLimits limits, BooleanSupplier cancellation) {
        return search(matrix, candidates, Math.max(1, candidates.size()), limits, cancellation);
    }

    /** Limits candidate attempts as well as arithmetic; a cutoff leaves the requested search open. */
    public static Result search(List<List<ExactRational>> matrix, List<ExactRational> candidates,
            int maximumCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(matrix);
        Objects.requireNonNull(candidates);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        int checked = 0;
        try {
            int n = matrix.size();
            work.cells(n);
            int candidateCount = candidates.size();
            long inputCells = matrixCells(n) + candidateCount;
            // Keep the caller inputs, both snapshots and a transient row/candidate copy.
            work.cells(2L * inputCells + Math.max(n, candidateCount));
            work.charge(2L * inputCells);
            if (n != matrix.size() || candidateCount != candidates.size())
                throw new CertificateWork.Stop("SOURCE_CHANGED");
            var fixedMatrix = new SquareMatrix(matrix);
            var fixedCandidates = List.copyOf(candidates);
            Certificate best = null;
            for (var gap : fixedCandidates) {
                work.charge(0);
                if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                work.check(gap);
                if (gap.signum() <= 0) return new Result(Status.INVALID, "NONPOSITIVE_GAP", work.used(), Optional.empty(), checked);
                // construct already counts fixedMatrix in its source. A retained best shares it.
                long retained = inputCells + candidateCount
                    + (best == null ? 0 : 2L * matrixCells(n) + 2L * n + 1);
                var problem = new Problem(fixedMatrix, gap);
                try {
                    var certificate = construct(problem, work, cancellation, retained);
                    if (best == null || work.sub(gap, best.source().gap()).signum() > 0) best = certificate;
                } catch (InvalidMatrix ignored) {
                    // The failure concerns this finite candidate; subsequent bounds remain eligible.
                }
                checked++;
            }
            work.charge(0);
            return best == null
                ? new Result(Status.UNAVAILABLE, "NO_VERIFIED_CANDIDATE", work.used(), Optional.empty(), checked)
                : new Result(Status.VERIFIED, "VERIFIED_FINITE_CANDIDATE_MAXIMUM", work.used(), Optional.of(best), checked);
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, stop.getMessage(), work.used(), Optional.empty(), checked);
        }
    }

    private static Certificate construct(Problem problem, CertificateWork work,
            BooleanSupplier cancellation, long retained) {
        Objects.requireNonNull(problem);
        int n = problem.matrix().size();
        work.cells(n);
        // Source, residual, Schur buffers, factors and immutable snapshots can coexist.
        work.cells(retained + 12L * matrixCells(n) + 6L * n + 1);
        work.check(problem.gap());
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                var value = work.check(problem.matrix().get(i).get(j));
                if (!value.equals(work.check(problem.matrix().get(j).get(i)))) throw new InvalidMatrix("ASYMMETRIC_MATRIX");
            }
        }
        var h = factor(problem.matrix(), work, "H_NOT_PSD");
        var residual = new ArrayList<List<ExactRational>>(n);
        for (int i = 0; i < n; i++) {
            var row = new ArrayList<ExactRational>(n);
            for (int j = 0; j < n; j++) {
                var entry = ZERO;
                for (int k = 0; k < n; k++) {
                    entry = work.add(entry, work.mul(problem.matrix().get(i).get(k), problem.matrix().get(k).get(j)));
                }
                row.add(work.sub(entry, work.mul(problem.gap(), problem.matrix().get(i).get(j))));
            }
            residual.add(List.copyOf(row));
        }
        var certificate = new Certificate(problem, h, factor(residual, work, "GAP_RESIDUAL_NOT_PSD"));
        var verified = FiniteSpectralGapVerifier.verify(problem, certificate,
            work.remainingLimits(retained + 8L * matrixCells(n) + 4L * n), cancellation);
        work.chargeCompleted(verified.work());
        if (!verified.valid()) throw new CertificateWork.Stop("OUTPUT_" + verified.reason());
        work.charge(0);
        return certificate;
    }

    private static Factorization factor(List<List<ExactRational>> matrix, CertificateWork work, String failure) {
        int n = matrix.size();
        var schur = new ExactRational[n][];
        var lower = new ExactRational[n][];
        var diagonal = new ExactRational[n];
        work.charge(2L * n * n + n);
        for (int i = 0; i < n; i++) {
            schur[i] = matrix.get(i).toArray(ExactRational[]::new);
            lower[i] = new ExactRational[n];
            Arrays.fill(lower[i], ZERO);
            lower[i][i] = ONE;
        }
        for (int k = 0; k < n; k++) {
            var pivot = work.check(schur[k][k]);
            if (pivot.signum() < 0) throw new InvalidMatrix(failure);
            diagonal[k] = pivot;
            if (pivot.isZero()) {
                for (int j = k + 1; j < n; j++) {
                    if (!work.check(schur[k][j]).isZero()) throw new InvalidMatrix(failure);
                }
            } else {
                for (int i = k + 1; i < n; i++) {
                    lower[i][k] = work.div(schur[k][i], pivot);
                    for (int j = i; j < n; j++) {
                        schur[i][j] = work.sub(schur[i][j], work.mul(lower[i][k], schur[k][j]));
                    }
                }
            }
        }
        var rows = new ArrayList<List<ExactRational>>(n);
        for (var row : lower) rows.add(List.of(row));
        work.charge((long) n * n + n);
        return new Factorization(rows, List.of(diagonal));
    }

    static long matrixCells(int n) { return (long) n * (n + 1L); }

    /** Owned square snapshot shared by all candidate Problems in one search. */
    private static final class SquareMatrix extends AbstractList<List<ExactRational>> implements RandomAccess {
        private final List<List<ExactRational>> rows;

        private SquareMatrix(List<List<ExactRational>> matrix) {
            int n = matrix.size();
            rows = new ArrayList<>(n);
            for (var row : matrix) {
                if (row.size() != n) throw new IllegalArgumentException("MATRIX_SHAPE");
                rows.add(List.copyOf(row));
            }
        }

        @Override public int size() { return rows.size(); }
        @Override public List<ExactRational> get(int index) { return rows.get(index); }
    }

    private static List<List<ExactRational>> snapshot(List<List<ExactRational>> matrix) {
        var result = new ArrayList<List<ExactRational>>(matrix.size());
        for (var row : matrix) result.add(List.copyOf(row));
        return List.copyOf(result);
    }

    private static final class InvalidMatrix extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private InvalidMatrix(String reason) { super(reason, null, false, false); }
    }
}
