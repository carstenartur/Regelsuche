package de.regelsuche.math.algorithms.modular;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Choose residue classes whose union contains every supplied position. Moduli need not be coprime. */
public final class ResidueCoverSearch {
    private ResidueCoverSearch() {}

    public record Quota(int modulus, int maximumClasses) {
        public Quota {
            if (modulus < 1 || maximumClasses < 1 || maximumClasses > modulus)
                throw new IllegalArgumentException("INVALID_QUOTA");
        }
    }

    /** Each modulus occurs once. Input order determines the deterministic search order. */
    public record Request(List<Long> positions, List<Quota> quotas) {
        public Request {
            positions = List.copyOf(positions);
            quotas = List.copyOf(quotas);
            if (Set.copyOf(positions).size() != positions.size())
                throw new IllegalArgumentException("DUPLICATE_POSITION");
            var moduli = new HashSet<Integer>();
            for (var quota : quotas)
                if (!moduli.add(quota.modulus())) throw new IllegalArgumentException("DUPLICATE_MODULUS");
        }
    }

    public record Choice(int modulus, int residue) {}
    public enum Status { FOUND, IMPOSSIBLE, UNAVAILABLE }
    public record Result(Status status, List<Choice> witness, String reason, long work) {
        public Result { witness = List.copyOf(witness); }
    }
    public enum Verdict { VALID, INVALID, UNAVAILABLE }
    public record Verification(Verdict verdict, String reason, long work) {}

    /** Only exhaustion of the finite search establishes impossibility. Verification shares the budget. */
    public static Result search(Request request, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            var witness = solve(request, work);
            if (witness != null && !covers(request, witness, work)) throw new IllegalStateException("BAD_COVER");
            work.charge(0);
            return witness == null ? new Result(Status.IMPOSSIBLE, List.of(), "EXHAUSTED", work.used())
                    : new Result(Status.FOUND, witness, "VERIFIED", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, List.of(), stop.getMessage(), work.used());
        }
    }

    /**
     * Bounded local repair of a one-class-per-period cover. Locked choices stay fixed.
     * Each proposal moves one mutable class to a currently uncovered position.
     * A failed attempt is not evidence that the covering problem has no solution.
     */
    public static Result repair(Request request, List<Choice> initial, Set<Integer> locked,
            long seed, int attempts, IterationLimits limits, BooleanSupplier cancellation) {
        if (attempts < 0) throw new IllegalArgumentException("NEGATIVE_ATTEMPTS");
        var work = new CertificateWork(limits, cancellation);
        try {
            RepairState state = prepareRepair(request, initial, locked, work);
            var random = new java.util.Random(seed);
            for (int round = 0; ; round++) {
                work.charge(1L + state.count().length);
                int pivot = randomGap(state.count(), random);
                if (pivot < 0) {
                    if (!covers(request, state.choices(), work)) throw new IllegalStateException("BAD_REPAIR");
                    work.charge(0);
                    return new Result(Status.FOUND, state.choices(), "VERIFIED", work.used());
                }
                if (round == attempts || state.mutable().isEmpty())
                    return new Result(Status.UNAVAILABLE, List.of(), "NO_REPAIR", work.used());
                tryMove(request.positions(), state, pivot, random, work);
            }
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, List.of(), stop.getMessage(), work.used());
        }
    }

    private record RepairState(List<Choice> choices, List<Integer> mutable, int[] count) {}

    private static RepairState prepareRepair(Request request, List<Choice> initial, Set<Integer> locked,
            CertificateWork work) {
        int n = request.positions().size(), m = request.quotas().size();
        work.cells(3L * n + 7L * m + initial.size() + locked.size());
        work.charge((long) m + initial.size() + locked.size());
        var frozen = Set.copyOf(locked);
        var classes = seedClasses(initial);
        var choices = new ArrayList<Choice>();
        var mutable = new ArrayList<Integer>();
        int[] count = new int[n];
        for (var q : request.quotas()) {
            int p = q.modulus();
            Integer r = classes.remove(p);
            if (q.maximumClasses() != 1 || r == null) throw new IllegalArgumentException("BAD_SEED");
            if (!frozen.contains(p)) mutable.add(choices.size());
            choices.add(new Choice(p, r));
            work.charge(n);
            for (int i = 0; i < n; i++)
                if (Math.floorMod(request.positions().get(i), p) == r) count[i]++;
        }
        if (!classes.isEmpty() || m - mutable.size() != frozen.size())
            throw new IllegalArgumentException("BAD_SEED");
        return new RepairState(choices, mutable, count);
    }

    private static HashMap<Integer, Integer> seedClasses(List<Choice> initial) {
        var classes = new HashMap<Integer, Integer>();
        for (var c : initial)
            if (c.residue() < 0 || c.residue() >= c.modulus()
                    || classes.put(c.modulus(), c.residue()) != null)
                throw new IllegalArgumentException("BAD_SEED");
        return classes;
    }

    /** Reservoir sampling selects an uncovered point without storing a list of gaps. */
    private static int randomGap(int[] count, java.util.Random random) {
        int open = 0, pivot = -1;
        for (int i = 0; i < count.length; i++)
            if (count[i] == 0 && random.nextInt(++open) == 0) pivot = i;
        return pivot;
    }

    private static void tryMove(List<Long> positions, RepairState state, int pivot,
            java.util.Random random, CertificateWork work) {
        int j = state.mutable().get(random.nextInt(state.mutable().size()));
        Choice old = state.choices().get(j);
        int p = old.modulus(), r = Math.floorMod(positions.get(pivot), p);
        int[] count = state.count();
        int n = count.length;
        int delta = 0;
        work.charge(2L * n);
        for (int i = 0; i < n; i++) {
            int z = Math.floorMod(positions.get(i), p);
            if (z == old.residue() && count[i] == 1) delta++;
            if (z == r && count[i] == 0) delta--;
        }
        if (delta > 0 && random.nextDouble() >= StrictMath.exp(-delta)) return;
        state.choices().set(j, new Choice(p, r));
        for (int i = 0; i < n; i++) {
            int z = Math.floorMod(positions.get(i), p);
            if (z == old.residue()) count[i]--;
            if (z == r) count[i]++;
        }
    }

    /** Check canonical distinct classes, per-modulus quotas and pointwise membership. */
    public static Verification verify(Request request, List<Choice> witness, IterationLimits limits,
            BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            boolean valid = covers(request, witness, work);
            work.charge(0);
            return new Verification(valid ? Verdict.VALID : Verdict.INVALID, valid ? "OK" : "INVALID_COVER", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Verdict.UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    private static boolean covers(Request request, List<Choice> witness, CertificateWork work) {
        work.cells(2L * request.quotas().size() + witness.size());
        work.charge((long) request.quotas().size() + witness.size());
        var left = new HashMap<Integer, Integer>();
        for (var quota : request.quotas()) left.put(quota.modulus(), quota.maximumClasses());
        var seen = new HashSet<Choice>();
        for (var choice : witness) {
            if (choice == null) return false;
            int m = choice.modulus(), count = left.getOrDefault(m, 0);
            if (count < 1 || choice.residue() < 0 || choice.residue() >= m || !seen.add(choice)) return false;
            left.put(m, count - 1);
        }
        for (long position : request.positions()) {
            work.charge(1L + seen.size());
            boolean hit = false;
            for (var choice : seen) {
                if (Math.floorMod(position, choice.modulus()) == choice.residue()) {
                    hit = true;
                    break;
                }
            }
            if (!hit) return false;
        }
        return true;
    }

    private static List<Choice> solve(Request request, CertificateWork work) {
        int n = request.positions().size(), m = request.quotas().size();
        work.cells(7L * n + m + 2);
        work.charge((long) n + m);
        int[] owner = new int[n], next = new int[n + 1], selected = new int[n], left = new int[m];
        for (int q = 0; q < m; q++) left[q] = request.quotas().get(q).maximumClasses();
        var path = new ArrayList<Choice>();
        int depth = 0;
        while (true) {
            work.charge(1L + n + m);
            Gaps gaps = gaps(owner);
            if (gaps.first() < 0) return List.copyOf(path);
            if (next[depth] == 0 && !enoughCapacity(request, owner, left, gaps.size(), work)) next[depth] = m;
            int q = next[depth];
            while (q < m && left[q] == 0) q++;
            work.charge(n);
            if (q < m) {
                // In any completion some remaining modulus covers this pivot, fixing its residue.
                next[depth] = q + 1;
                selected[depth] = q;
                left[q]--;
                int modulus = request.quotas().get(q).modulus();
                int residue = Math.floorMod(request.positions().get(gaps.first()), modulus);
                path.add(new Choice(modulus, residue));
                depth++;
                next[depth] = 0;
                markNewHits(request.positions(), owner, depth, modulus, residue);
            } else {
                if (depth == 0) return null;
                // Earlier classes keep all their points, including intersections with this class.
                undoHits(owner, depth);
                depth--;
                left[selected[depth]]++;
                path.removeLast();
            }
        }
    }

    private record Gaps(int first, int size) {}

    private static Gaps gaps(int[] owner) {
        int first = -1, size = 0;
        for (int i = owner.length - 1; i >= 0; i--) {
            if (owner[i] != 0) continue;
            first = i;
            size++;
        }
        return new Gaps(first, size);
    }

    private static void markNewHits(List<Long> positions, int[] owner, int depth, int modulus, int residue) {
        for (int i = 0; i < owner.length; i++)
            if (owner[i] == 0 && Math.floorMod(positions.get(i), modulus) == residue)
                owner[i] = depth;
    }

    private static void undoHits(int[] owner, int depth) {
        for (int i = 0; i < owner.length; i++) if (owner[i] == depth) owner[i] = 0;
    }

    private static boolean enoughCapacity(Request request, int[] owner, int[] left, int open,
            CertificateWork work) {
        int needed = open;
        for (int q = 0; q < left.length; q++) {
            if (left[q] == 0) continue;
            work.charge((long) owner.length + open);
            int modulus = request.quotas().get(q).modulus();
            var counts = new HashMap<Integer, Integer>();
            int[] layers = new int[open + 1];
            for (int i = 0; i < owner.length; i++) {
                if (owner[i] != 0) continue;
                int residue = Math.floorMod(request.positions().get(i), modulus);
                int size = counts.merge(residue, 1, Integer::sum);
                // Layer h counts classes with at least h points. Capping each layer sums
                // the largest left[q] class sizes. Ignoring overlap across moduli is safe.
                if (++layers[size] <= left[q]) needed--;
                if (needed == 0) return true;
            }
        }
        return false;
    }
}
