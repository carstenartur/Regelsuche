package de.regelsuche.math.algorithms.modular;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Place strictly increasing integer positions in [0, maximum]. Every listed period
 * must have a residue absent from the selection. A separation at lag j constrains
 * every pair of ranks i, i+j. Neither primality nor coprimality is required.
 *
 * <p>For fixed omissions, greedy propagation gives the componentwise earliest
 * placement. A violated period branches over its possible missing residues.
 * Branches undo changes to a shared array of blocking multiplicities. Search
 * is complete, potentially exponential, and never reports exhaustion as absence.
 */
public final class PeriodicSelection {
    private PeriodicSelection() {}

    public record Separation(int lag, int distance) {
        public Separation {
            if (lag < 1 || distance < 0) throw new IllegalArgumentException("BAD_SEPARATION");
        }
    }

    /** With anchorZero the first selected position has to be zero. */
    public record Request(int count, int maximum, boolean anchorZero,
            List<Integer> periods, List<Separation> separations) {
        public Request {
            if (count < 1 || maximum < 0) throw new IllegalArgumentException("BAD_SELECTION_RANGE");
            periods = List.copyOf(periods);
            separations = List.copyOf(separations);
            for (int p : periods) if (p < 1) throw new IllegalArgumentException("BAD_PERIOD");
        }
    }

    public enum Status { FOUND, IMPOSSIBLE, UNAVAILABLE }

    public record Result(Status status, List<Integer> positions, String reason, long work) {
        public Result {
            Objects.requireNonNull(status);
            Objects.requireNonNull(reason);
            positions = List.copyOf(positions);
            if ((status == Status.FOUND) == positions.isEmpty() || work < 0)
                throw new IllegalArgumentException("BAD_SELECTION_RESULT");
        }
    }

    public static Result search(Request request, IterationLimits limits, BooleanSupplier cancel) {
        Objects.requireNonNull(request);
        var work = new CertificateWork(limits, cancel);
        try {
            work.charge(1);
            if (request.count() > (long) request.maximum() + 1)
                return new Result(Status.IMPOSSIBLE, List.of(), "", work.used());
            work.cells(cells(request));
            var engine = new Engine(request, work);
            if (!engine.find()) {
                work.charge(0);
                return new Result(Status.IMPOSSIBLE, List.of(), "", work.used());
            }
            List<Integer> points = new ArrayList<>(request.count());
            for (int x : engine.points) points.add(x);
            if (!valid(request, points, work)) throw new IllegalStateException("SELECTION_REPLAY");
            work.charge(0);
            return new Result(Status.FOUND, points, "", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, List.of(), stop.getMessage(), work.used());
        }
    }

    /** Check the source constraints directly. False also covers insufficient verifier budget. */
    public static boolean verify(Request request, List<Integer> positions,
            IterationLimits limits, BooleanSupplier cancel) {
        var work = new CertificateWork(limits, cancel);
        try {
            if (positions.size() != request.count()) return false;
            work.cells(3L * request.count());
            var copy = new ArrayList<>(positions);
            if (copy.contains(null)) return false;
            boolean ok = valid(request, copy, work);
            work.charge(0);
            return ok;
        } catch (CertificateWork.Stop stop) {
            return false;
        }
    }

    private static long cells(Request q) {
        return 1L + q.maximum() + 5L * q.count() + 2L * q.periods().size();
    }

    private static boolean valid(Request q, List<Integer> a, CertificateWork w) {
        w.charge(a.size());
        if (q.anchorZero() && a.getFirst() != 0) return false;
        int previous = -1;
        for (int x : a) {
            if (x <= previous || x > q.maximum()) return false;
            previous = x;
        }
        for (Separation s : q.separations()) {
            w.charge(1L + Math.max(0, a.size() - s.lag()));
            for (int i = s.lag(); i < a.size(); i++)
                if (a.get(i) - a.get(i - s.lag()) < s.distance()) return false;
        }
        boolean[] used = new boolean[a.size()];
        for (int p : q.periods()) {
            w.charge(1);
            if (p > a.size()) continue;
            w.charge((long) p + a.size());
            Arrays.fill(used, 0, p, false);
            int distinct = 0;
            for (int x : a) if (!used[x % p]) {
                used[x % p] = true;
                distinct++;
            }
            if (distinct == p) return false;
        }
        return true;
    }

    private static final class Engine {
        private final Request q;
        private final CertificateWork w;
        private final int[] bans, points, modulus, residue;
        private final boolean[] occupied;

        Engine(Request q, CertificateWork w) {
            this.q = q;
            this.w = w;
            w.charge(cells(q));
            bans = new int[q.maximum() + 1];
            points = new int[q.count()];
            occupied = new boolean[q.count()];
            modulus = new int[q.periods().size()];
            residue = new int[q.periods().size()];
        }

        boolean find() {
            int depth = 0;
            while (true) {
                if (place()) {
                    int p = violation();
                    if (p == 0) return true;
                    modulus[depth] = p;
                    residue[depth++] = -1;
                }
                while (depth > 0) {
                    int d = depth - 1;
                    if (residue[d] >= 0) change(modulus[d], residue[d], -1);
                    if (++residue[d] < modulus[d]) {
                        change(modulus[d], residue[d], 1);
                        break;
                    }
                    depth--;
                }
                if (depth == 0) return false;
            }
        }

        private boolean place() {
            for (int i = 0; i < points.length; i++) {
                w.charge(1L + q.separations().size());
                long x = i == 0 ? 0 : points[i-1] + 1L;
                for (Separation s : q.separations()) if (s.lag() <= i)
                    x = Math.max(x, (long) points[i-s.lag()] + s.distance());
                while (x <= q.maximum() && bans[(int) x] != 0) {
                    w.charge(1);
                    x++;
                }
                if (x > q.maximum() || (i == 0 && q.anchorZero() && x != 0)) return false;
                points[i] = (int) x;
            }
            return true;
        }

        private int violation() {
            for (int p : q.periods()) {
                w.charge(1);
                if (p > points.length) continue;
                w.charge((long) p + points.length);
                Arrays.fill(occupied, 0, p, false);
                int missing = p;
                for (int x : points) if (!occupied[x % p]) {
                    occupied[x % p] = true;
                    if (--missing == 0) return p;
                }
            }
            return 0;
        }

        private void change(int p, int r, int delta) {
            w.charge(1L + q.maximum()/p);
            for (int i = r; i < bans.length; i += p) bans[i] += delta;
        }
    }
}
