package de.regelsuche.math.algorithms.networks;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap.Factorization;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Bounded synthesis of allowed simple regular graphs, with exact spectral and finite-class optimality checks. */
public final class RegularGraphSearch {
    private RegularGraphSearch() {}

    public record Edge(int u, int v, ExactRational cost) {
        public Edge {
            Objects.requireNonNull(cost);
            if (u < 0 || u >= v) throw new IllegalArgumentException("EDGE_REQUIRES_U_LESS_THAN_V");
        }
    }

    public enum Positivity { SEMIDEFINITE, DEFINITE }

    /** The spectral class is B^T(s I-A^2)B PSD or PD, B=[e_i-e_last]; all vertices are labeled. */
    public record Problem(int vertexCount, int degree, List<Edge> permittedEdges,
                          ExactRational squaredBound, Positivity positivity) {
        public Problem {
            if (degree < 3 || vertexCount <= degree) throw new IllegalArgumentException("REGULAR_GRAPH_DOMAIN");
            permittedEdges = List.copyOf(permittedEdges);
            Objects.requireNonNull(squaredBound); Objects.requireNonNull(positivity);
            if (squaredBound.signum() < 0) throw new IllegalArgumentException("NEGATIVE_SQUARED_BOUND");
            var seen = new HashSet<Long>();
            for (var edge : permittedEdges) {
                if (edge.v() >= vertexCount) throw new IllegalArgumentException("EDGE_OUT_OF_RANGE");
                if (!seen.add(((long) edge.u() << 32) | edge.v())) throw new IllegalArgumentException("DUPLICATE_EDGE");
            }
        }

        /** Strictly |lambda| < 2 sqrt(d-1) on 1-perp; this also excludes disconnected and bipartite regular graphs. */
        public static Problem strictRamanujan(int vertices, int degree, List<Edge> permittedEdges) {
            return new Problem(vertices, degree, permittedEdges, ExactRational.integer(4L * (degree - 1)), Positivity.DEFINITE);
        }
    }

    /** A feasible graph and an exact LDL^T factorization of the specified restriction. */
    public record Certificate(Problem source, List<List<Integer>> adjacency, ExactRational cost, Factorization restriction) {
        public Certificate {
            Objects.requireNonNull(source); Objects.requireNonNull(cost); Objects.requireNonNull(restriction);
            var rows = new ArrayList<List<Integer>>(adjacency.size());
            for (var row : adjacency) rows.add(List.copyOf(row));
            adjacency = List.copyOf(rows);
        }
    }

    /** A compact assertion of exhaustive finite-class optimization, independently re-enumerated before release. */
    public record EnumerationCertificate(Problem source, Optional<Certificate> optimum,
                                         long regularCandidates, long admissibleCandidates) {
        public EnumerationCertificate { Objects.requireNonNull(source); optimum = Objects.requireNonNull(optimum); }
    }

    public enum Status { OPTIMAL, FEASIBLE, EMPTY, INVALID, UNAVAILABLE }
    public record Result(Status status, String reason, long work, long candidatesChecked,
                         Optional<Certificate> graph, Optional<EnumerationCertificate> enumeration) {}

    public static Result certify(Problem source, List<List<Integer>> adjacency,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source); Objects.requireNonNull(adjacency);
        var work = new CertificateWork(limits, cancellation);
        try {
            long retained = GraphSupport.inspect(source, work);
            var certificate = construct(source, adjacency, retained, work, cancellation);
            work.charge(0);
            return new Result(Status.FEASIBLE, "VERIFIED_GRAPH", work.used(), 1, Optional.of(certificate), Optional.empty());
        } catch (GraphSupport.Invalid invalid) {
            return new Result(Status.INVALID, invalid.getMessage(), work.used(), 1, Optional.empty(), Optional.empty());
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, stop.getMessage(), work.used(), 0, Optional.empty(), Optional.empty());
        }
    }

    public static Result search(Problem source, int maximumCandidates, IterationLimits limits,
            BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        var session = new Search(source, maximumCandidates, work, cancellation);
        try {
            session.retained = GraphSupport.inspect(source, work) + 10L * source.permittedEdges().size()
                + 6L * source.vertexCount() + 16;
            work.cells(session.retained + 24L * GraphSupport.matrixCells(source.vertexCount()));
            session.enumerate();
            var enumeration = new EnumerationCertificate(source, Optional.ofNullable(session.best), session.checked, session.admissible);
            var check = RegularGraphVerifier.verifyOptimality(source, enumeration, maximumCandidates,
                work.remainingLimits(session.retained + 6L * GraphSupport.matrixCells(source.vertexCount())), cancellation);
            work.chargeCompleted(check.work());
            if (check.status() == RegularGraphVerifier.Status.UNAVAILABLE) throw new CertificateWork.Stop(check.reason());
            if (!check.valid()) throw new IllegalStateException("GRAPH_ENUMERATION_REJECTED: " + check.reason());
            work.charge(0);
            return new Result(session.best == null ? Status.EMPTY : Status.OPTIMAL,
                session.best == null ? "VERIFIED_EMPTY_DECLARED_CLASS" : "VERIFIED_FINITE_CLASS_MINIMUM",
                work.used(), session.checked, Optional.ofNullable(session.best), Optional.of(enumeration));
        } catch (CertificateWork.Stop stop) {
            return new Result(session.best == null ? Status.UNAVAILABLE : Status.FEASIBLE, stop.getMessage(), work.used(),
                session.checked, Optional.ofNullable(session.best), Optional.empty());
        }
    }

    private static Certificate construct(Problem source, List<List<Integer>> adjacency, long retained,
            CertificateWork work, BooleanSupplier cancellation) {
        int n = source.vertexCount();
        work.cells(retained + 18L * GraphSupport.matrixCells(n) + 8L * n);
        var a = inspectAdjacency(source, adjacency, work);
        var cost = ZERO;
        for (var edge : source.permittedEdges()) {
            work.charge(1);
            if (a[edge.u()][edge.v()] == 1) cost = work.add(cost, edge.cost());
        }
        var factor = factor(restriction(source, a, work), source.positivity(), work);
        var certificate = new Certificate(source, snapshot(a, work), cost, factor);
        var check = RegularGraphVerifier.verify(source, certificate,
            work.remainingLimits(retained + 12L * GraphSupport.matrixCells(n)), cancellation);
        work.chargeCompleted(check.work());
        if (check.status() == RegularGraphVerifier.Status.UNAVAILABLE) throw new CertificateWork.Stop(check.reason());
        if (!check.valid()) throw new IllegalStateException("GRAPH_CERTIFICATE_REJECTED: " + check.reason());
        work.charge(0);
        return certificate;
    }

    private static int[][] inspectAdjacency(Problem source, List<List<Integer>> adjacency, CertificateWork work) {
        int n = source.vertexCount();
        if (adjacency.size() != n) throw new GraphSupport.Invalid("ADJACENCY_SHAPE");
        for (var row : adjacency) { work.charge(1); if (row.size() != n) throw new GraphSupport.Invalid("ADJACENCY_SHAPE"); }
        var allowed = new boolean[n][n];
        work.charge((long) n * n);
        for (var edge : source.permittedEdges()) { work.charge(1); allowed[edge.u()][edge.v()] = allowed[edge.v()][edge.u()] = true; }
        var a = new int[n][n];
        for (int i = 0; i < n; i++) {
            int degree = 0;
            for (int j = 0; j < n; j++) {
                work.charge(1);
                int entry = adjacency.get(i).get(j);
                if (entry < 0 || entry > 1 || entry != adjacency.get(j).get(i)) throw new GraphSupport.Invalid("NOT_SIMPLE_SYMMETRIC");
                if (entry == 1 && (i == j || !allowed[i][j])) throw new GraphSupport.Invalid("FORBIDDEN_EDGE");
                degree += entry; a[i][j] = entry;
            }
            if (degree != source.degree()) throw new GraphSupport.Invalid("DEGREE_MISMATCH");
        }
        return a;
    }

    private static ExactRational[][] restriction(Problem source, int[][] a, CertificateWork work) {
        int n = source.vertexCount();
        var square = new int[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) for (int k = 0; k < n; k++) {
            work.charge(1); square[i][j] += a[i][k] * a[k][j];
        }
        var q = new ExactRational[n - 1][n - 1];
        for (int i = 0; i < n - 1; i++) for (int j = 0; j < n - 1; j++) {
            long projectedSquare = (long) square[i][j] - square[i][n - 1] - square[n - 1][j] + square[n - 1][n - 1];
            q[i][j] = work.sub(work.mul(source.squaredBound(), ExactRational.integer(i == j ? 2 : 1)), ExactRational.integer(projectedSquare));
        }
        return q;
    }

    private static List<List<Integer>> snapshot(int[][] matrix, CertificateWork work) {
        var rows = new ArrayList<List<Integer>>(matrix.length);
        for (var row : matrix) {
            var values = new ArrayList<Integer>(row.length);
            for (int value : row) { work.charge(1); values.add(value); }
            rows.add(values);
        }
        work.charge(GraphSupport.matrixCells(matrix.length));
        return rows;
    }

    /** Exact unpivoted PSD LDL: a zero pivot is permitted precisely when its remaining row vanishes. */
    private static Factorization factor(ExactRational[][] q, Positivity positivity, CertificateWork work) {
        int n = q.length;
        var lower = new ExactRational[n][n];
        var diagonal = new ExactRational[n];
        work.charge((long) n * n + n);
        for (int i = 0; i < n; i++) { Arrays.fill(lower[i], ZERO); lower[i][i] = ONE; }
        for (int k = 0; k < n; k++) {
            var pivot = work.check(q[k][k]);
            if (pivot.signum() < 0 || pivot.isZero() && positivity == Positivity.DEFINITE)
                throw new GraphSupport.Invalid("SPECTRAL_RESTRICTION_NOT_POSITIVE");
            diagonal[k] = pivot;
            eliminateColumn(q, lower, k, pivot, work);
        }
        var rows = new ArrayList<List<ExactRational>>(n);
        for (var row : lower) rows.add(List.of(row));
        work.charge((long) n * n + n);
        return new Factorization(rows, List.of(diagonal));
    }

    private static void eliminateColumn(ExactRational[][] q, ExactRational[][] lower, int k,
            ExactRational pivot, CertificateWork work) {
        if (pivot.isZero()) {
            for (int j = k + 1; j < q.length; j++) if (!work.check(q[k][j]).isZero())
                throw new GraphSupport.Invalid("SPECTRAL_RESTRICTION_NOT_POSITIVE");
            return;
        }
        for (int i = k + 1; i < q.length; i++) {
            lower[i][k] = work.div(q[k][i], pivot);
            for (int j = i; j < q.length; j++) q[i][j] = work.sub(q[i][j], work.mul(lower[i][k], q[k][j]));
        }
    }

    private static final class Search {
        private final Problem source;
        private final int maximumCandidates;
        private final CertificateWork work;
        private final BooleanSupplier cancellation;
        private long retained;
        private long checked;
        private long admissible;
        private Certificate best;

        private Search(Problem source, int maximumCandidates, CertificateWork work, BooleanSupplier cancellation) {
            this.source = source; this.maximumCandidates = maximumCandidates; this.work = work; this.cancellation = cancellation;
        }

        /** Explicit stack avoids Java call-stack growth; only mathematically impossible degree prefixes are pruned. */
        private void enumerate() {
            int n = source.vertexCount(), m = source.permittedEdges().size();
            if (((long) n * source.degree() & 1) != 0) return;
            int[] degrees = new int[n], remaining = new int[n], state = new int[m + 1];
            boolean[] chosen = new boolean[m];
            work.charge(2L * n + 2L * m + 1);
            for (var edge : source.permittedEdges()) { work.charge(1); remaining[edge.u()]++; remaining[edge.v()]++; }
            int depth = 0;
            while (depth >= 0) {
                work.charge(1);
                if (state[depth] == 0) {
                    if (!possible(degrees, remaining)) { depth--; continue; }
                    if (depth == m) { candidate(chosen); depth--; continue; }
                    var edge = source.permittedEdges().get(depth);
                    remaining[edge.u()]--; remaining[edge.v()]--;
                    state[depth] = 1; chosen[depth] = false;
                    depth++; state[depth] = 0;
                } else if (state[depth] == 1) {
                    var edge = source.permittedEdges().get(depth);
                    degrees[edge.u()]++; degrees[edge.v()]++; chosen[depth] = true;
                    state[depth] = 2; depth++; state[depth] = 0;
                } else {
                    var edge = source.permittedEdges().get(depth);
                    degrees[edge.u()]--; degrees[edge.v()]--;
                    remaining[edge.u()]++; remaining[edge.v()]++; chosen[depth] = false;
                    state[depth] = 0; depth--;
                }
            }
        }

        private boolean possible(int[] degrees, int[] remaining) {
            for (int vertex = 0; vertex < degrees.length; vertex++) {
                work.charge(1);
                if (degrees[vertex] > source.degree() || degrees[vertex] + remaining[vertex] < source.degree()) return false;
            }
            return true;
        }

        private void candidate(boolean[] chosen) {
            if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            checked++;
            int n = source.vertexCount();
            var matrix = new int[n][n];
            work.charge((long) n * n + chosen.length);
            for (int i = 0; i < chosen.length; i++) if (chosen[i]) {
                var edge = source.permittedEdges().get(i); matrix[edge.u()][edge.v()] = matrix[edge.v()][edge.u()] = 1;
            }
            try {
                var candidate = construct(source, snapshot(matrix, work), retained + 6L * GraphSupport.matrixCells(n), work, cancellation);
                admissible++;
                if (best == null || work.sub(candidate.cost(), best.cost()).signum() < 0) best = candidate;
            } catch (GraphSupport.Invalid ignored) {
                // Exact rejection concerns this graph; no budget stop is mistaken for infeasibility.
            }
        }
    }
}
