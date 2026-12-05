package de.regelsuche.math.algorithms.design;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * Pair-flip DC power measurements on labeled, balanced +/-1 words, up to one global sign.
 * No baseline spectrum is observed. Flipping i,j gives (-2(x_i+x_j))^2, i.e. 16 for equal
 * signs and 0 for opposite signs. Repeated probes are allowed and provide no extra information.
 */
public final class BalancedPairMasks {
    private BalancedPairMasks() {}

    public record Probe(int first, int second) {
        public Probe {
            if (first < 0 || first >= second) throw new IllegalArgumentException("REQUIRE_ORDERED_DISTINCT_POSITIONS");
        }
    }
    public record Plan(int length, List<Probe> probes) {
        public Plan {
            lengthCheck(length);
            probes = List.copyOf(probes);
            for (var probe : probes) {
                if (probe.second() >= length) throw new IllegalArgumentException("POSITION_OUT_OF_RANGE");
            }
        }
    }
    public record Alias(List<Integer> first, List<Integer> second) {
        public Alias { first = List.copyOf(first); second = List.copyOf(second); }
    }
    /** Sizes are ordered by the smallest vertex of each component. */
    public record Classification(List<Integer> componentSizes, Optional<Alias> alias) {
        public Classification {
            componentSizes = List.copyOf(componentSizes);
            Objects.requireNonNull(alias);
        }
        public boolean universal() { return alias.isEmpty(); }
    }
    public enum DecodeStatus { RECOVERED, NONUNIVERSAL_PLAN, INCONSISTENT_READINGS }
    public record Decoding(DecodeStatus status, Optional<List<Integer>> word) {
        public Decoding { word = word.map(List::copyOf); }
    }
    public record Result<T>(Optional<T> value, String reason, long work) {}

    /**
     * The n-2 star edges on vertices 0..n-2 leave the final vertex isolated. Both components
     * have odd size. Fewer edges imply at least three components, so classify can build an alias.
     */
    public static Result<Plan> optimalStar(int length, IterationLimits limits, BooleanSupplier cancellation) {
        lengthCheck(length);
        return run(limits, cancellation, work -> {
            reserve(length, length - 2, work);
            var probes = new ArrayList<Probe>(length - 2);
            for (int i = 1; i < length - 1; i++) probes.add(new Probe(0, i));
            var plan = new Plan(length, probes);
            var expected = new Classification(List.of(length - 1, 1), Optional.empty());
            if (!valid(plan, expected, work)) throw new IllegalStateException("INVALID_STAR_CONSTRUCTION");
            return plan;
        });
    }

    /**
     * Two words have identical readings iff they differ by component sign flips. Flipping a
     * proper union preserves balance of the word iff that union and its complement are each
     * balanced separately. Such words exist iff the union has positive, proper, even cardinality.
     */
    public static Result<Classification> classify(Plan plan, IterationLimits limits, BooleanSupplier cancellation) {
        return run(limits, cancellation, work -> {
            reserve(plan.length(), plan.probes().size(), work);
            var components = propagate(plan, null, work);
            var sizes = components.sizes();
            var alias = universalSizes(sizes) ? Optional.<Alias>empty() : Optional.of(components.buildAlias(work));
            var result = new Classification(sizes, alias);
            if (!valid(plan, result, work)) throw new IllegalStateException("INVALID_PAIR_MASK_CLASSIFICATION");
            return result;
        });
    }

    /** Independently checks the graph components, the separation criterion and any supplied alias. */
    public static Result<Boolean> verify(Plan plan, Classification claim, IterationLimits limits,
                                         BooleanSupplier cancellation) {
        return run(limits, cancellation, work -> {
            reserve(plan.length(), plan.probes().size(), work);
            return valid(plan, claim, work);
        });
    }

    /** Apply every pair-flip power readout to a balanced word in probe order. */
    public static Result<List<Integer>> read(Plan plan, List<Integer> word, IterationLimits limits,
                                             BooleanSupplier cancellation) {
        return run(limits, cancellation, work -> {
            reserve(plan.length(), plan.probes().size(), work);
            var signs = balancedWord(word, plan.length(), work);
            if (signs == null) throw new IllegalArgumentException("INVALID_BALANCED_WORD");
            var powers = new ArrayList<Integer>(plan.probes().size());
            for (var p : plan.probes()) powers.add(power(signs, p));
            return List.copyOf(powers);
        });
    }

    /**
     * Recover the representative with position zero positive. An inconsistent cycle or incompatible
     * component sums reject the data. For nonuniversal plans the caller can obtain an alias via classify.
     */
    public static Result<Decoding> decode(Plan plan, List<Integer> readings, IterationLimits limits,
                                          BooleanSupplier cancellation) {
        return run(limits, cancellation, work -> {
            reserve(plan.length(), plan.probes().size(), work);
            if (readings.size() != plan.probes().size()) throw new IllegalArgumentException("WRONG_NUMBER_OF_READINGS");
            int[] signs = new int[readings.size()];
            int next = 0;
            for (var reading : readings) {
                if (reading == null || (reading != 0 && reading != 16))
                    throw new IllegalArgumentException("POWER_MUST_BE_ZERO_OR_SIXTEEN");
                signs[next++] = reading == 16 ? 1 : -1;
            }
            var components = propagate(plan, signs, work);
            if (!components.consistent) return new Decoding(DecodeStatus.INCONSISTENT_READINGS, Optional.empty());
            if (!universalSizes(components.sizes())) return new Decoding(DecodeStatus.NONUNIVERSAL_PLAN, Optional.empty());
            return components.recover(plan, signs, work);
        });
    }

    private static void lengthCheck(int length) {
        if (length < 2 || (length & 1) != 0) throw new IllegalArgumentException("REQUIRE_POSITIVE_EVEN_LENGTH");
    }
    private static <T> Result<T> run(IterationLimits limits, BooleanSupplier cancellation, Function<CertificateWork, T> task) {
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(0);
            var answer = task.apply(work);
            work.charge(0);
            return new Result<>(Optional.of(answer), "COMPLETE", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result<>(Optional.empty(), stop.getMessage(), work.used());
        }
    }
    private static void reserve(int n, int m, CertificateWork work) {
        // Includes live adjacency lists, component labels, DSU replay, and both witness words.
        work.cells(22L * n + 8L * m + 32);
        work.charge(4L * n + 4L * m + 1);
    }
    private static boolean universalSizes(List<Integer> sizes) {
        return sizes.size() == 1 || (sizes.size() == 2 && (sizes.getFirst() & 1) == 1);
    }
    private static int[] balancedWord(List<Integer> word, int n, CertificateWork work) {
        if (word.size() != n) return null;
        work.charge(n);
        int[] values = new int[n];
        int i = 0;
        int sum = 0;
        for (var v : word) {
            if (v == null || (v != 1 && v != -1)) return null;
            sum += v;
            values[i++] = v;
        }
        return sum == 0 ? values : null;
    }
    private static int power(int[] signs, Probe p) { return signs[p.first()] == signs[p.second()] ? 16 : 0; }

    private static final class Components {
        final int[] root;
        final int[] sign;
        final int[] size;
        final int[] sum;
        boolean consistent = true;

        Components(int n) {
            root = new int[n];
            Arrays.fill(root, -1);
            sign = new int[n];
            size = new int[n];
            sum = new int[n];
        }
        List<Integer> sizes() {
            var result = new ArrayList<Integer>();
            for (int count : size) if (count > 0) result.add(count);
            return result;
        }
        /** A single even component works, otherwise choose two odd components from at least four. */
        Alias buildAlias(CertificateWork work) {
            int first = -1;
            int second = -1;
            for (int i = 0; i < size.length; i++) {
                if (size[i] == 0) continue;
                if ((size[i] & 1) == 0) { first = i; second = -1; break; }
                if (first < 0) first = i;
                else if (second < 0) second = i;
            }
            int inside = 0;
            int outside = 0;
            var a = new ArrayList<Integer>(size.length);
            var b = new ArrayList<Integer>(size.length);
            work.charge(3L * size.length);
            for (int group : root) {
                boolean flip = group == first || group == second;
                int count = flip ? inside++ : outside++;
                int value = (count & 1) == 0 ? 1 : -1;
                a.add(value);
                b.add(flip ? -value : value);
            }
            return new Alias(a, b);
        }
        Decoding recover(Plan plan, int[] parity, CertificateWork work) {
            // Component zero is anchored at +1. The only possible second component has odd sum.
            int[] recovered = new int[size.length];
            var word = new ArrayList<Integer>(size.length);
            int total = 0;
            work.charge(size.length + (long) parity.length);
            for (int i = 0; i < size.length; i++) {
                int r = root[i];
                recovered[i] = r != 0 && Integer.signum(sum[r]) == Integer.signum(sum[0]) ? -sign[i] : sign[i];
                total += recovered[i];
                word.add(recovered[i]);
            }
            if (total != 0) return new Decoding(DecodeStatus.INCONSISTENT_READINGS, Optional.empty());
            for (int i = 0; i < parity.length; i++) {
                int expected = parity[i] == 1 ? 16 : 0;
                if (power(recovered, plan.probes().get(i)) != expected)
                    return new Decoding(DecodeStatus.INCONSISTENT_READINGS, Optional.empty());
            }
            return new Decoding(DecodeStatus.RECOVERED, Optional.of(word));
        }
    }

    /** Mark components by BFS, carrying the locally propagated relative sign. */
    private static Components propagate(Plan plan, int[] parity, CertificateWork work) {
        int[] head = new int[plan.length()];
        Arrays.fill(head, -1);
        int[] links = new int[2 * plan.probes().size()];
        for (int i = 0; i < plan.probes().size(); i++) {
            var p = plan.probes().get(i);
            links[2 * i] = head[p.first()];
            head[p.first()] = 2 * i;
            links[2 * i + 1] = head[p.second()];
            head[p.second()] = 2 * i + 1;
        }
        var c = new Components(plan.length());
        int[] queue = new int[plan.length()];
        for (int r = 0; r < plan.length(); r++) {
            if (c.root[r] >= 0) continue;
            fillComponent(r, plan, parity, head, links, queue, c, work);
        }
        return c;
    }

    private static void fillComponent(int root, Plan plan, int[] parity, int[] head, int[] links,
                                      int[] queue, Components c, CertificateWork work) {
        c.root[root] = root;
        c.sign[root] = 1;
        queue[0] = root;
        int end = 1;
        for (int i = 0; i < end; i++) {
            int v = queue[i];
            c.sum[root] += c.sign[v];
            work.charge(1);
            for (int link = head[v]; link >= 0; link = links[link]) {
                work.charge(1);
                int edge = link / 2;
                var p = plan.probes().get(edge);
                int other = v == p.first() ? p.second() : p.first();
                int expected = parity == null ? 1 : c.sign[v] * parity[edge];
                if (c.root[other] < 0) {
                    c.root[other] = root;
                    c.sign[other] = expected;
                    queue[end++] = other;
                } else if (c.sign[other] != expected) c.consistent = false;
            }
        }
        c.size[root] = end;
    }

    private static boolean valid(Plan p, Classification claim, CertificateWork work) {
        var sizes = independentSizes(p, work);
        if (claim == null || !sizes.equals(claim.componentSizes())) return false;
        if (universalSizes(sizes)) return claim.alias().isEmpty();
        if (claim.alias().isEmpty()) return false;
        var alias = claim.alias().orElseThrow();
        int[] a = balancedWord(alias.first(), p.length(), work);
        int[] b = balancedWord(alias.second(), p.length(), work);
        if (a == null || b == null) return false;
        boolean same = false;
        boolean different = false;
        work.charge(p.length() + (long) p.probes().size());
        for (int i = 0; i < a.length; i++) {
            if (a[i] == b[i]) same = true;
            else different = true;
        }
        for (var probe : p.probes()) {
            if (power(a, probe) != power(b, probe)) return false;
        }
        return same && different;
    }

    /** Union by size is independent of the signed BFS and preserves logarithmic tree height. */
    private static List<Integer> independentSizes(Plan p, CertificateWork work) {
        int[] parent = new int[p.length()];
        Arrays.setAll(parent, i -> i);
        int[] sizes = new int[p.length()];
        Arrays.fill(sizes, 1);
        for (var probe : p.probes()) {
            work.charge(1);
            int a = representative(parent, probe.first(), work);
            int b = representative(parent, probe.second(), work);
            if (a == b) continue;
            if (sizes[a] < sizes[b]) {
                int tmp = a; a = b; b = tmp;
            }
            parent[b] = a;
            sizes[a] += sizes[b];
        }
        var seen = new boolean[p.length()];
        var components = new ArrayList<Integer>();
        for (int i = 0; i < p.length(); i++) {
            int r = representative(parent, i, work);
            if (!seen[r]) {
                seen[r] = true;
                components.add(sizes[r]);
            }
        }
        return components;
    }
    private static int representative(int[] parent, int vertex, CertificateWork work) {
        int v = vertex;
        while (v != parent[v]) { work.charge(1); v = parent[v]; }
        return v;
    }
}
