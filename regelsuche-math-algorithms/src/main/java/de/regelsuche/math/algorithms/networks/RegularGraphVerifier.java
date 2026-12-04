package de.regelsuche.math.algorithms.networks;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.networks.RegularGraphSearch.Certificate;
import de.regelsuche.math.algorithms.networks.RegularGraphSearch.EnumerationCertificate;
import de.regelsuche.math.algorithms.networks.RegularGraphSearch.Positivity;
import de.regelsuche.math.algorithms.networks.RegularGraphSearch.Problem;
import de.regelsuche.scalar.ExactRational;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Reconstructs projected Gram entries directly and checks optimum claims by independent fixed-size subset enumeration. */
public final class RegularGraphVerifier {
    private RegularGraphVerifier() {}
    public enum Status { VERIFIED, INVALID, UNAVAILABLE }
    public record Verification(Status status, String reason, long work) {
        public boolean valid() { return status == Status.VERIFIED; }
    }

    public static Verification verify(Problem source, Certificate certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source); Objects.requireNonNull(certificate);
        var work = new CertificateWork(limits, cancellation);
        try {
            if (!GraphSupport.sameSource(source, certificate.source(), work)) throw new GraphSupport.Invalid("SOURCE_MISMATCH");
            int n = source.vertexCount();
            work.cells(2L * GraphSupport.inspect(source, work) + 7L * GraphSupport.matrixCells(n) + 6L * n);
            checkShape(certificate, n, work);
            var adjacency = checkGraph(source, certificate, work);
            checkFactorShape(source, certificate, work);
            checkFactor(certificate, restriction(source, adjacency, work), work);
            work.charge(0);
            return new Verification(Status.VERIFIED, "VERIFIED_DEGREES_COST_AND_SPECTRUM", work.used());
        } catch (GraphSupport.Invalid invalid) {
            return new Verification(Status.INVALID, invalid.getMessage(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    private static void checkShape(Certificate certificate, int n, CertificateWork work) {
        int size = n - 1;
        if (certificate.adjacency().size() != n || certificate.restriction().lower().size() != size
                || certificate.restriction().diagonal().size() != size) throw new GraphSupport.Invalid("CERTIFICATE_SHAPE");
        for (var row : certificate.adjacency()) { work.charge(1); if (row.size() != n) throw new GraphSupport.Invalid("ADJACENCY_SHAPE"); }
        for (var row : certificate.restriction().lower()) { work.charge(1); if (row.size() != size) throw new GraphSupport.Invalid("FACTOR_SHAPE"); }
    }

    private static int[][] checkGraph(Problem source, Certificate certificate, CertificateWork work) {
        int n = source.vertexCount();
        var permitted = new boolean[n][n];
        work.charge((long) n * n);
        var cost = ZERO;
        for (var edge : source.permittedEdges()) {
            work.charge(1);
            permitted[edge.u()][edge.v()] = permitted[edge.v()][edge.u()] = true;
            if (certificate.adjacency().get(edge.u()).get(edge.v()) == 1) cost = work.add(cost, edge.cost());
        }
        if (!cost.equals(work.check(certificate.cost()))) throw new GraphSupport.Invalid("COST_MISMATCH");
        var a = new int[n][n];
        for (int i = 0; i < n; i++) {
            int degree = 0;
            for (int j = 0; j < n; j++) {
                work.charge(1);
                int value = certificate.adjacency().get(i).get(j);
                if (value != 0 && value != 1 || value != certificate.adjacency().get(j).get(i))
                    throw new GraphSupport.Invalid("NOT_SIMPLE_SYMMETRIC");
                if (value == 1 && (i == j || !permitted[i][j])) throw new GraphSupport.Invalid("FORBIDDEN_EDGE");
                a[i][j] = value; degree += value;
            }
            if (degree != source.degree()) throw new GraphSupport.Invalid("DEGREE_MISMATCH");
        }
        return a;
    }

    private static void checkFactorShape(Problem source, Certificate certificate, CertificateWork work) {
        int size = source.vertexCount() - 1;
        for (int i = 0; i < size; i++) {
            var value = work.check(certificate.restriction().diagonal().get(i));
            if (value.signum() < 0 || value.isZero() && source.positivity() == Positivity.DEFINITE)
                throw new GraphSupport.Invalid("DIAGONAL_NOT_POSITIVE");
            for (int j = 0; j < size; j++) {
                var entry = work.check(certificate.restriction().lower().get(i).get(j));
                if (j > i && !entry.isZero() || j == i && !entry.equals(ONE)) throw new GraphSupport.Invalid("NOT_UNIT_LOWER_TRIANGULAR");
            }
        }
    }

    private static void checkFactor(Certificate certificate, ExactRational[][] expected, CertificateWork work) {
        var lower = certificate.restriction().lower();
        var diagonal = certificate.restriction().diagonal();
        for (int i = 0; i < expected.length; i++) for (int j = i; j < expected.length; j++) {
            var reconstructed = ZERO;
            for (int k = 0; k <= i; k++) reconstructed = work.add(reconstructed,
                work.mul(diagonal.get(k), work.mul(lower.get(i).get(k), lower.get(j).get(k))));
            if (!reconstructed.equals(expected[i][j])) throw new GraphSupport.Invalid("RESTRICTION_FACTORIZATION");
        }
    }

    public static Verification verifyOptimality(Problem source, EnumerationCertificate certificate, int maximumCandidates,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source); Objects.requireNonNull(certificate);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            if (!GraphSupport.sameSource(source, certificate.source(), work)) throw new GraphSupport.Invalid("SOURCE_MISMATCH");
            int n = source.vertexCount(), m = source.permittedEdges().size();
            long retained = 2L * GraphSupport.inspect(source, work) + 12L * GraphSupport.matrixCells(n) + 6L * m + 8L * n;
            work.cells(retained);
            if (certificate.optimum().isPresent()) {
                var check = verify(source, certificate.optimum().orElseThrow(), work.remainingLimits(retained), cancellation);
                work.chargeCompleted(check.work());
                if (check.status() == Status.UNAVAILABLE) throw new CertificateWork.Stop(check.reason());
                if (!check.valid()) throw new GraphSupport.Invalid("OPTIMUM_" + check.reason());
            }
            var audit = new EnumerationAudit(source, certificate, maximumCandidates, work);
            audit.enumerate();
            if (audit.regular != certificate.regularCandidates() || audit.admissible != certificate.admissibleCandidates())
                throw new GraphSupport.Invalid("ENUMERATION_COUNTS_MISMATCH");
            if (audit.admissible == 0 && certificate.optimum().isPresent()) throw new GraphSupport.Invalid("EMPTY_WITH_OPTIMUM");
            work.charge(0);
            return new Verification(Status.VERIFIED, "VERIFIED_COMPLETE_DECLARED_GRAPH_CLASS", work.used());
        } catch (GraphSupport.Invalid invalid) {
            return new Verification(Status.INVALID, invalid.getMessage(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    private static final class EnumerationAudit {
        private final Problem source;
        private final EnumerationCertificate certificate;
        private final int maximumCandidates;
        private final CertificateWork work;
        private long regular;
        private long admissible;

        private EnumerationAudit(Problem source, EnumerationCertificate certificate, int maximumCandidates, CertificateWork work) {
            this.source = source; this.certificate = certificate; this.maximumCandidates = maximumCandidates; this.work = work;
        }

        private void enumerate() {
            int n = source.vertexCount(), m = source.permittedEdges().size();
            long degreeSum = (long) n * source.degree();
            if ((degreeSum & 1) != 0 || degreeSum / 2 > m) return;
            int k = (int) (degreeSum / 2);
            var combination = new int[k]; var degrees = new int[n];
            work.charge(k + n);
            for (int i = 0; i < k; i++) combination[i] = i;
            do {
                if (isRegular(combination, degrees)) inspectCandidate(combination);
            } while (advance(combination, m, work));
        }

        private boolean isRegular(int[] combination, int[] degrees) {
            work.charge(degrees.length); Arrays.fill(degrees, 0);
            for (int selected : combination) {
                work.charge(1); var edge = source.permittedEdges().get(selected);
                degrees[edge.u()]++; degrees[edge.v()]++;
            }
            for (int degree : degrees) { work.charge(1); if (degree != source.degree()) return false; }
            return true;
        }

        private void inspectCandidate(int[] combination) {
            if (regular == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            regular++;
            int n = source.vertexCount();
            work.charge((long) n * n);
            var adjacency = new int[n][n]; var cost = ZERO;
            for (int selected : combination) {
                work.charge(1); var edge = source.permittedEdges().get(selected);
                adjacency[edge.u()][edge.v()] = adjacency[edge.v()][edge.u()] = 1;
                cost = work.add(cost, edge.cost());
            }
            if (!positive(restriction(source, adjacency, work), source.positivity(), work)) return;
            admissible++;
            if (certificate.optimum().isEmpty()) throw new GraphSupport.Invalid("MISSING_FEASIBLE_GRAPH");
            if (work.sub(cost, certificate.optimum().orElseThrow().cost()).signum() < 0)
                throw new GraphSupport.Invalid("BETTER_FEASIBLE_GRAPH_EXISTS");
        }
    }

    private static boolean advance(int[] combination, int m, CertificateWork work) {
        int k = combination.length, pivot = k - 1;
        while (pivot >= 0 && combination[pivot] == m - k + pivot) { work.charge(1); pivot--; }
        if (pivot < 0) return false;
        work.charge(1); combination[pivot]++;
        for (int i = pivot + 1; i < k; i++) { work.charge(1); combination[i] = combination[i - 1] + 1; }
        return true;
    }

    private static ExactRational[][] restriction(Problem source, int[][] adjacency, CertificateWork work) {
        int n = source.vertexCount();
        var q = new ExactRational[n - 1][n - 1];
        for (int i = 0; i < n - 1; i++) for (int j = 0; j < n - 1; j++) {
            long gram = 0;
            for (int row = 0; row < n; row++) {
                work.charge(1);
                gram += (adjacency[row][i] - adjacency[row][n - 1]) * (adjacency[row][j] - adjacency[row][n - 1]);
            }
            q[i][j] = work.sub(work.mul(source.squaredBound(), ExactRational.integer(i == j ? 2 : 1)), ExactRational.integer(gram));
        }
        return q;
    }

    /** Complete independent symmetric-pivot Schur test: a zero diagonal block must be identically zero for PSD. */
    private static boolean positive(ExactRational[][] matrix, Positivity positivity, CertificateWork work) {
        int n = matrix.length;
        for (int k = 0; k < n; k++) {
            int pivot = choosePivot(matrix, k, work);
            if (pivot == -2) return false;
            if (pivot == -1) return zeroBlock(matrix, k, work) && positivity == Positivity.SEMIDEFINITE;
            if (pivot != k) swap(matrix, k, pivot, work);
            reduce(matrix, k, work);
        }
        return true;
    }

    private static int choosePivot(ExactRational[][] matrix, int k, CertificateWork work) {
        int pivot = -1;
        for (int i = k; i < matrix.length; i++) {
            int sign = work.check(matrix[i][i]).signum();
            if (sign < 0) return -2;
            if (sign > 0 && pivot < 0) pivot = i;
        }
        return pivot;
    }

    private static boolean zeroBlock(ExactRational[][] matrix, int k, CertificateWork work) {
        for (int i = k; i < matrix.length; i++) for (int j = k; j < matrix.length; j++)
            if (!work.check(matrix[i][j]).isZero()) return false;
        return true;
    }

    private static void swap(ExactRational[][] matrix, int k, int pivot, CertificateWork work) {
        work.charge(1); var row = matrix[k]; matrix[k] = matrix[pivot]; matrix[pivot] = row;
        for (int i = 0; i < matrix.length; i++) {
            work.charge(1); var value = matrix[i][k]; matrix[i][k] = matrix[i][pivot]; matrix[i][pivot] = value;
        }
    }

    private static void reduce(ExactRational[][] matrix, int k, CertificateWork work) {
        var diagonal = matrix[k][k];
        for (int i = k + 1; i < matrix.length; i++) for (int j = i; j < matrix.length; j++) {
            var value = work.sub(matrix[i][j], work.div(work.mul(matrix[i][k], matrix[j][k]), diagonal));
            matrix[i][j] = matrix[j][i] = value;
        }
    }
}
