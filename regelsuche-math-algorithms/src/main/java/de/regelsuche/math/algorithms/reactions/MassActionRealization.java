package de.regelsuche.math.algorithms.reactions;

import static de.regelsuche.scalar.ExactRational.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Optimal;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Problem;
import de.regelsuche.math.algorithms.linalg.LinearProgramSearch;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.*;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Bounded fixed-topology, affine-rate realization over a finite pool of complexes. */
public final class MassActionRealization {
    private MassActionRealization() {}

    public record Result(Status status, String reason, long work, Optional<Evidence> evidence) {}

    /** Try the caller's exact supports in order. */
    public static Result search(MassActionNetwork source, List<List<Edge>> supports,
            IterationLimits limits, BooleanSupplier cancellation) {
        return search(source, supports, Integer.MAX_VALUE, limits, cancellation);
    }

    public static Result search(MassActionNetwork source, List<List<Edge>> supports, int maxSupports,
            IterationLimits limits, BooleanSupplier cancellation) {
        if (maxSupports < 1) throw new IllegalArgumentException("INVALID_SUPPORT_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            int count = supports.size();
            // The input, its outer snapshot, the row sizes and the final outer list coexist.
            long retained = source.storageCells() + 4L * count + 4;
            work.cells(retained + count);
            work.charge(2L * count);
            if (supports.size() != count) throw new CertificateWork.Stop("SOURCE_CHANGED");
            var rows = List.copyOf(supports);
            var sizes = new int[count];
            long edges = 0;
            int longest = 0;
            for (int i = 0; i < count; i++) {
                work.charge(1);
                sizes[i] = rows.get(i).size();
                edges += sizes[i];
                longest = Math.max(longest, sizes[i]);
                // Three source cells per edge plus its reference in the copied row.
                work.cells(retained + 4L * edges);
            }
            retained += 4L * edges;
            work.cells(retained + longest);
            work.charge(2L * edges + count);
            var fixed = new ArrayList<List<Edge>>(count);
            for (int i = 0; i < count; i++) {
                var row = rows.get(i);
                if (row.size() != sizes[i]) throw new CertificateWork.Stop("SOURCE_CHANGED");
                fixed.add(List.copyOf(row));
            }
            var solver = new Search(source, retained, work, cancellation);
            for (int i = 0; i < fixed.size(); i++) {
                if (i == maxSupports) return stopped("SUPPORT_LIMIT", work);
                var support = fixed.get(i);
                work.cells(solver.retained + 6L * support.size());
                var unique = new HashSet<Edge>();
                for (var e : support) {
                    work.charge(1);
                    if (e.from() >= source.complexes().size() || e.to() >= source.complexes().size() || !unique.add(e))
                        throw new IllegalArgumentException("INVALID_SUPPORT");
                }
                var answer = solver.trySupport(support, 6L * support.size());
                if (answer != null) return verified(answer, work);
            }
            return stopped("SUPPORT_POLICY_EXHAUSTED", work);
        } catch (CertificateWork.Stop stop) {
            return stopped(stop.getMessage(), work);
        }
    }

    /** Enumerate loop-free edge subsets in increasing cardinality and then lexical endpoint order. */
    public static Result discover(MassActionNetwork source, int maxEdges, int maxSupports,
            IterationLimits limits, BooleanSupplier cancellation) {
        if (maxEdges < 0 || maxSupports < 1) throw new IllegalArgumentException("INVALID_SUPPORT_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            var solver = new Search(source, source.storageCells(), work, cancellation);
            int n = source.complexes().size();
            long edges = (long) n * (n - 1);
            int tried = 0;
            for (int size = 0; size <= Math.min((long) maxEdges, edges); size++) {
                if (tried == maxSupports) return stopped("SUPPORT_LIMIT", work);
                work.cells(solver.retained + 4L * size);
                work.charge(size);
                var indices = new long[size];
                for (int i = 0; i < size; i++) indices[i] = i;
                do {
                    if (tried++ == maxSupports) return stopped("SUPPORT_LIMIT", work);
                    var support = new ArrayList<Edge>(size);
                    for (long index : indices) {
                        work.charge(1);
                        int from = (int) (index / (n - 1));
                        int to = (int) (index % (n - 1));
                        support.add(new Edge(from, to < from ? to : to + 1));
                    }
                    var answer = solver.trySupport(support, 4L * size);
                    if (answer != null) return verified(answer, work);
                } while (advance(indices, edges, work));
            }
            return stopped("SUPPORT_POLICY_EXHAUSTED", work);
        } catch (CertificateWork.Stop stop) {
            return stopped(stop.getMessage(), work);
        }
    }

    private static boolean advance(long[] indices, long edges, CertificateWork work) {
        for (int i = indices.length - 1; i >= 0; i--) {
            work.charge(1);
            if (indices[i] == edges - indices.length + i) continue;
            indices[i]++;
            for (int j = i + 1; j < indices.length; j++) { work.charge(1); indices[j] = indices[j - 1] + 1; }
            return true;
        }
        return false;
    }

    private static Result stopped(String reason, CertificateWork work) {
        return new Result(Status.UNAVAILABLE, reason, work.used(), Optional.empty());
    }

    private static Result verified(Evidence witness, CertificateWork work) {
        work.charge(0);
        return new Result(Status.VERIFIED, "VERIFIED", work.used(), Optional.of(witness));
    }

    /** Each source monomial constrains only the affine rates leaving that complex. */
    private static final class Search {
        private final MassActionNetwork s;
        private final CertificateWork w;
        private final BooleanSupplier cancellation;
        private final ExactRational[][] field;
        private final long retained;

        Search(MassActionNetwork source, long retained, CertificateWork work, BooleanSupplier cancellation) {
            s = source;
            w = work;
            this.cancellation = cancellation;
            w.cells(retained);
            int n = s.complexes().size();
            long row = (long) s.species() * (s.parameters() + 1L);
            w.cells(row);
            this.retained = retained + n * (row + 1);
            w.cells(this.retained);
            for (int p = 0; p < s.parameters(); p++) {
                w.check(s.box().lower().get(p));
                w.check(s.box().upper().get(p));
            }
            w.charge(n * row);
            field = new ExactRational[n][(int) row];
            for (var coefficients : field) Arrays.fill(coefficients, ZERO);
            for (var r : s.reactions()) {
                if (MassActionVerifier.extremum(s.box(), r.rate(), true, w).signum() < 0)
                    throw new IllegalArgumentException("SOURCE_RATE");
                var coefficients = field[r.edge().from()];
                int i = 0;
                for (int j = 0; j < s.species(); j++) for (int p = 0; p <= s.parameters(); p++, i++)
                    coefficients[i] = w.add(coefficients[i], w.mul(s.displacement(r.edge(), j), r.rate().coefficient(p)));
            }
        }

        Evidence trySupport(List<Edge> support, long extra) {
            w.charge(1);
            long live = retained + extra + support.size() * (s.parameters() + 12L) + 8;
            w.cells(live + 2L * s.complexes().size());
            if (!MassActionVerifier.hasReturnPaths(s.complexes().size(), support, w)) return null;
            var reactions = new ArrayList<Reaction>(support.size());
            var margin = ONE;
            for (int from = 0; from < field.length; from++) {
                w.charge(1);
                var outgoing = new ArrayList<Edge>();
                for (var e : support) { w.charge(1); if (e.from() == from) outgoing.add(e); }
                if (outgoing.isEmpty()) {
                    for (var entry : field[from]) if (!w.check(entry).isZero()) return null;
                    continue;
                }
                var optimum = solve(from, outgoing, live);
                if (optimum == null) return null;
                var point = optimum.x();
                var local = point.getLast();
                if (w.sub(local, margin).signum() < 0) margin = local;
                int stride = 1 + 2 * s.parameters();
                for (int e = 0; e < outgoing.size(); e++) {
                    int start = e * stride;
                    w.charge(1L + s.parameters());
                    reactions.add(new Reaction(outgoing.get(e), new AffineRate(point.get(start),
                        point.subList(start + 1, start + 1 + s.parameters()))));
                }
            }
            w.charge(reactions.size());
            var proof = new Evidence(s, reactions, margin);
            // The checker also accounts for the shared source and witness. Reserve other live search data.
            var result = MassActionVerifier.verify(s, proof, w.remainingLimits(live - s.storageCells()), cancellation);
            w.chargeCompleted(result.work());
            w.charge(0);
            if (result.status() == Status.UNAVAILABLE) throw new CertificateWork.Stop(result.reason());
            return result.valid() ? proof : null;
        }

        /**
         * Maximize a common lower bound capped at one. Auxiliary t[e,p] lies below both
         * endpoint products of slope[e,p], so constant[e] + sum(t[e,p]) bounds the rate on the box.
         */
        Optimal solve(int from, List<Edge> outgoing, long live) {
            int m = outgoing.size(), q = s.parameters();
            long width = m * (1L + 2L * q) + 1;
            w.cells(width);
            int vars = (int) width, stride = 1 + 2 * q;
            long maxRows = 2L * field[from].length + m * (2L * q + 1) + 1;
            w.cells(maxRows);
            long matrixCells = maxRows * (width + 3) + width;
            // Rows, bounds, objective and their immutable Problem copies coexist at construction.
            w.cells(live + 2 * matrixCells + 2 * width);
            var rows = new ArrayList<List<ExactRational>>();
            var bounds = new ArrayList<ExactRational>();
            for (int j = 0; j < s.species(); j++) for (int p = 0; p <= q; p++) {
                var row = zeros(vars);
                boolean nonzero = false;
                for (int e = 0; e < m; e++) {
                    var value = w.check(s.displacement(outgoing.get(e), j));
                    row[e * stride + p] = value;
                    nonzero |= !value.isZero();
                }
                var rhs = field[from][j * (q + 1) + p];
                if (!nonzero && !rhs.isZero()) return null;
                if (!nonzero) continue;
                rows.add(Arrays.asList(row));
                bounds.add(rhs);
                var opposite = zeros(vars);
                for (int e = 0; e < m; e++) opposite[e * stride + p] = w.sub(ZERO, row[e * stride + p]);
                rows.add(Arrays.asList(opposite));
                bounds.add(w.sub(ZERO, rhs));
            }
            for (int e = 0; e < m; e++) {
                int start = e * stride;
                var floor = zeros(vars);
                floor[start] = NEGATIVE_ONE;
                floor[vars - 1] = ONE;
                for (int p = 0; p < q; p++) {
                    int slope = start + 1 + p;
                    int auxiliary = slope + q;
                    floor[auxiliary] = NEGATIVE_ONE;
                    for (var endpoint : List.of(s.box().lower().get(p), s.box().upper().get(p))) {
                        var row = zeros(vars);
                        row[auxiliary] = ONE;
                        row[slope] = w.sub(ZERO, endpoint);
                        rows.add(Arrays.asList(row));
                        bounds.add(ZERO);
                    }
                }
                rows.add(Arrays.asList(floor));
                bounds.add(ZERO);
            }
            var cap = zeros(vars);
            cap[vars - 1] = ONE;
            rows.add(Arrays.asList(cap));
            bounds.add(ONE);
            long actualCells = rows.size() * (width + 3L) + width;
            w.charge(actualCells);
            var problem = new Problem(rows, bounds, Arrays.asList(cap));
            var result = LinearProgramSearch.search(problem, w.remainingLimits(live + actualCells), cancellation);
            w.chargeCompleted(result.work());
            w.charge(0);
            if (result.status() == Status.UNAVAILABLE) throw new CertificateWork.Stop(result.reason());
            return result.certificate().orElseThrow() instanceof Optimal optimum
                && w.check(optimum.x().getLast()).signum() > 0 ? optimum : null;
        }

        private ExactRational[] zeros(int width) {
            w.charge(width);
            var row = new ExactRational[width];
            Arrays.fill(row, ZERO);
            return row;
        }
    }
}
