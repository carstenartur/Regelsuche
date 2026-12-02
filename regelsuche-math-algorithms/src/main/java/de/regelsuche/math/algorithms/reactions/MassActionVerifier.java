package de.regelsuche.math.algorithms.reactions;

import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.math.algorithms.reactions.MassActionNetwork.*;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Checks the certificate directly on the original network, independently of support or LP search. */
public final class MassActionVerifier {
    private MassActionVerifier() {}

    public record Verification(Status status, String reason, long work) {
        public boolean valid() { return status == Status.VERIFIED; }
    }

    public static Verification verify(MassActionNetwork source, Evidence witness,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            var reason = check(Objects.requireNonNull(source), witness, work);
            work.charge(0);
            return new Verification(reason == null ? Status.VERIFIED : Status.INVALID,
                reason == null ? "VERIFIED" : reason, work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    private static String check(MassActionNetwork s, Evidence proof, CertificateWork w) {
        w.charge(1);
        if (proof == null) return "MISSING_CERTIFICATE";
        w.cells(s.storageCells());
        var bound = proof.source();
        long retained = s.storageCells();
        if (s != bound) {
            w.cells(bound.storageCells());
            retained += bound.storageCells();
        }
        var realized = proof.realization();
        retained += 4L + 6L * realized.size();
        w.cells(retained);
        for (var r : realized) {
            w.charge(1);
            retained += r.rate().slopes().size();
            w.cells(retained);
        }
        for (var r : realized) {
            w.charge(1);
            if (r.edge().from() >= s.complexes().size() || r.edge().to() >= s.complexes().size()
                    || r.rate().slopes().size() != s.parameters()) return "WITNESS_SHAPE";
        }
        if (!sameSource(s, bound, w)) return "SOURCE_MISMATCH";
        if (w.check(proof.margin()).signum() <= 0) return "RATE_MARGIN";
        for (var r : s.reactions()) if (extremum(s.box(), r.rate(), true, w).signum() < 0) return "SOURCE_RATE";
        for (var r : realized) if (w.sub(extremum(s.box(), r.rate(), true, w), proof.margin()).signum() < 0)
            return "RATE_MARGIN";
        if (!fieldsAgree(s, realized, w)) return "FIELD_MISMATCH";
        w.cells(retained + 3L * s.complexes().size() + realized.size());
        var edges = new ArrayList<Edge>(realized.size());
        for (var r : realized) { w.charge(1); edges.add(r.edge()); }
        if (!hasReturnPaths(s.complexes().size(), edges, w)) return "NO_RETURN_PATH";
        // Each basis holds one vector per pivot. In the union check the first new pivot
        // ends verification immediately, so that insertion uses only the one temporary row.
        long pivotRows = (long) Math.min(s.species(), s.reactions().size())
            + Math.min(s.species(), realized.size());
        int temporaryRows = s.reactions().isEmpty() && realized.isEmpty() ? 0 : 1;
        w.cells(retained + edges.size() + (2L + pivotRows + temporaryRows) * s.species());
        var originalSpan = new Basis(s, w);
        for (var r : s.reactions()) {
            // A nonnegative affine rate vanishes on the whole box exactly when its maximum is zero.
            if (extremum(s.box(), r.rate(), false, w).signum() > 0) originalSpan.insert(r.edge());
        }
        var realizedSpan = new Basis(s, w);
        for (var r : realized) realizedSpan.insert(r.edge());
        if (originalSpan.rank != realizedSpan.rank) return "STOICHIOMETRIC_SPAN";
        int rank = originalSpan.rank;
        for (var r : realized) {
            originalSpan.insert(r.edge());
            if (originalSpan.rank != rank) return "STOICHIOMETRIC_SPAN";
        }
        return null;
    }

    private static boolean sameSource(MassActionNetwork s, MassActionNetwork bound, CertificateWork w) {
        if (s.complexes().size() != bound.complexes().size() || s.species() != bound.species()
                || s.parameters() != bound.parameters() || s.reactions().size() != bound.reactions().size())
            return false;
        for (int i = 0; i < s.parameters(); i++) {
            if (!w.check(s.box().lower().get(i)).equals(w.check(bound.box().lower().get(i)))
                    || !w.check(s.box().upper().get(i)).equals(w.check(bound.box().upper().get(i)))) return false;
        }
        if (s == bound) return true;
        for (int i = 0; i < s.complexes().size(); i++) for (int j = 0; j < s.species(); j++) {
            w.charge(1);
            if (!s.complexes().get(i).exponents().get(j).equals(bound.complexes().get(i).exponents().get(j)))
                return false;
        }
        for (int i = 0; i < s.reactions().size(); i++) {
            var a = s.reactions().get(i);
            var b = bound.reactions().get(i);
            w.charge(1);
            if (!a.edge().equals(b.edge())) return false;
            for (int j = 0; j <= s.parameters(); j++)
                if (!w.check(a.rate().coefficient(j)).equals(w.check(b.rate().coefficient(j)))) return false;
        }
        return true;
    }

    static ExactRational extremum(Box box, AffineRate rate, boolean minimum, CertificateWork w) {
        var sum = w.check(rate.constant());
        for (int i = 0; i < rate.slopes().size(); i++) {
            var slope = w.check(rate.slopes().get(i));
            boolean useLower = minimum ? slope.signum() >= 0 : slope.signum() < 0;
            var endpoint = useLower ? box.lower().get(i) : box.upper().get(i);
            sum = w.add(sum, w.mul(slope, endpoint));
        }
        return sum;
    }

    /** Distinct source complexes give distinct monomials, including the zero complex. */
    private static boolean fieldsAgree(MassActionNetwork s, List<Reaction> realized, CertificateWork w) {
        for (int i = 0; i < s.complexes().size(); i++) for (int j = 0; j < s.species(); j++)
            for (int k = 0; k <= s.parameters(); k++) {
                w.charge(1);
                var lhs = fieldCoefficient(s, s.reactions(), i, j, k, w);
                var rhs = fieldCoefficient(s, realized, i, j, k, w);
                if (!lhs.equals(rhs)) return false;
            }
        return true;
    }

    private static ExactRational fieldCoefficient(MassActionNetwork s, List<Reaction> reactions,
            int complex, int species, int slot, CertificateWork w) {
        var sum = ZERO;
        for (var r : reactions) {
            w.charge(1);
            if (r.edge().from() == complex)
                sum = w.add(sum, w.mul(s.displacement(r.edge(), species), r.rate().coefficient(slot)));
        }
        return sum;
    }

    static boolean hasReturnPaths(int vertices, List<Edge> edges, CertificateWork w) {
        if (edges.isEmpty()) return true;
        w.charge(2L * vertices);
        var seen = new int[vertices];
        var queue = new int[vertices];
        int stamp = 0;
        for (var e : edges) {
            w.charge(1);
            seen[e.to()] = ++stamp;
            queue[0] = e.to();
            int end = 1;
            for (int at = 0; at < end && seen[e.from()] != stamp; at++) {
                for (var next : edges) {
                    w.charge(1);
                    if (next.from() == queue[at] && seen[next.to()] != stamp) {
                        seen[next.to()] = stamp;
                        queue[end++] = next.to();
                    }
                }
            }
            if (seen[e.from()] != stamp) return false;
        }
        return true;
    }

    /** Row echelon basis indexed by leading coordinate. */
    private static final class Basis {
        private final MassActionNetwork source;
        private final CertificateWork work;
        private final ExactRational[][] rows;
        private int rank;

        Basis(MassActionNetwork source, CertificateWork work) {
            this.source = source;
            this.work = work;
            work.charge(source.species());
            rows = new ExactRational[source.species()][];
        }

        void insert(Edge edge) {
            var v = new ExactRational[rows.length];
            for (int j = 0; j < v.length; j++) v[j] = work.check(source.displacement(edge, j));
            for (int i = 0; i < v.length; i++) {
                var factor = work.check(v[i]);
                if (factor.isZero()) continue;
                if (rows[i] == null) {
                    for (int j = i; j < v.length; j++) v[j] = work.div(v[j], factor);
                    rows[i] = v;
                    rank++;
                    return;
                }
                for (int j = i; j < v.length; j++) v[j] = work.sub(v[j], work.mul(factor, rows[i][j]));
            }
        }
    }
}
