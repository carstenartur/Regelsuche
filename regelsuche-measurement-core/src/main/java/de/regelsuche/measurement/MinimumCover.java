package de.regelsuche.measurement;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.LongConsumer;

/** Minimum-cardinality cover of a finite set by labeled, unit-cost subsets. */
public final class MinimumCover {
    private MinimumCover() {}

    public enum Status { MINIMUM, SEARCH_LIMIT, UNCOVERED }

    /** Indices refer to the input list. A SEARCH_LIMIT result still covers the entire required set. */
    public record Result(Status status, List<Integer> selected, List<Integer> greedy, long nodes,
                         OptionalLong optimalCount) {
        public Result {
            selected = List.copyOf(selected);
            greedy = List.copyOf(greedy);
        }
    }

    /**
     * Searches for a smallest cover of required. Bits outside required are ignored. Subsets with
     * identical contents are distinct choices if their indices differ. The greedy incumbent breaks
     * gain ties by input order. With countAll false, an equally good greedy incumbent is retained.
     * With countAll true the first optimum is lexicographic and optimalCount counts every minimum
     * cover. An incomplete search never supplies a count.
     *
     * @param work charges the caller's shared work budget; exceptions raised by the callback propagate
     * @param maximumNodes maximum number of branch-and-bound nodes after greedy initialization
     */
    public static Result solve(BitSet required, List<BitSet> sets, long maximumNodes,
                               boolean countAll, LongConsumer work) {
        Objects.requireNonNull(work);
        Objects.requireNonNull(sets);
        if (maximumNodes < 1) throw new IllegalArgumentException("maximumNodes must be positive");
        BitSet target = (BitSet) required.clone();
        if (target.isEmpty()) return new Result(Status.MINIMUM, List.of(), List.of(), 0,
                countAll ? OptionalLong.of(1) : OptionalLong.empty());
        var candidates = new ArrayList<BitSet>(sets.size());
        var possible = new BitSet();
        for (BitSet set : sets) {
            // Clone the target, so extraneous high bits in an input never inflate retained buffers.
            BitSet useful = (BitSet) target.clone();
            charge(work, useful);
            useful.and(set);
            candidates.add(useful);
            possible.or(useful);
        }
        if (!possible.equals(target)) return new Result(Status.UNCOVERED, List.of(), List.of(), 0,
                OptionalLong.empty());
        var greedy = greedy(target, candidates, work);
        return new Search(candidates, greedy, maximumNodes, countAll, work).run(target);
    }

    private static void charge(LongConsumer work, BitSet bits) {
        work.accept(1L + ((long) bits.length() + Long.SIZE - 1) / Long.SIZE);
    }

    private static List<Integer> greedy(BitSet target, List<BitSet> candidates, LongConsumer work) {
        BitSet remaining = (BitSet) target.clone();
        var chosen = new ArrayList<Integer>();
        while (!remaining.isEmpty()) {
            int winner = -1, largest = 0;
            for (int i = 0; i < candidates.size(); i++) {
                BitSet gain = (BitSet) remaining.clone();
                charge(work, gain);
                gain.and(candidates.get(i));
                int size = gain.cardinality();
                if (size > largest) { winner = i; largest = size; }
            }
            remaining.andNot(candidates.get(winner));
            chosen.add(winner);
        }
        return List.copyOf(chosen);
    }

    /** One stack entry represents the increasing prefix chosen on the path to its uncovered bits. */
    private static final class Node {
        final BitSet missing;
        int next;
        Node(int next, BitSet missing) { this.next = next; this.missing = missing; }
    }

    private static final class Search {
        final List<BitSet> sets;
        final List<Integer> greedy;
        final long maximumNodes;
        final boolean countAll;
        final LongConsumer work;
        final int largestSet;
        List<Integer> best;
        long count;
        long nodes;

        Search(List<BitSet> sets, List<Integer> greedy, long maximumNodes,
               boolean countAll, LongConsumer work) {
            this.sets = sets;
            this.greedy = greedy;
            this.best = greedy;
            this.maximumNodes = maximumNodes;
            this.countAll = countAll;
            this.work = work;
            this.largestSet = sets.stream().mapToInt(BitSet::cardinality).max().orElseThrow();
        }

        Result run(BitSet target) {
            var path = new ArrayList<Integer>();
            var stack = new ArrayDeque<Node>();
            stack.push(new Node(0, target));
            nodes = 1;
            while (!stack.isEmpty()) {
                Node node = stack.peek();
                if (node.next == sets.size() || pruned(path.size(), node.missing)) {
                    stack.pop();
                    if (!path.isEmpty()) path.removeLast();
                    continue;
                }
                int candidate = node.next++;
                charge(work, node.missing);
                if (!node.missing.intersects(sets.get(candidate))) continue;
                if (nodes >= maximumNodes) return result(Status.SEARCH_LIMIT);
                nodes++;
                var remaining = (BitSet) node.missing.clone();
                remaining.andNot(sets.get(candidate));
                path.add(candidate);
                if (remaining.isEmpty()) {
                    accept(path);
                    path.removeLast();
                } else {
                    stack.push(new Node(candidate + 1, remaining));
                }
            }
            return result(Status.MINIMUM);
        }

        private boolean pruned(int depth, BitSet remaining) {
            int lowerBound = Math.ceilDiv(remaining.cardinality(), largestSet);
            int slots = best.size() - depth;
            return countAll ? lowerBound > slots : lowerBound >= slots;
        }

        private void accept(List<Integer> path) {
            if (path.size() < best.size()) {
                best = List.copyOf(path);
                count = 1;
            } else if (countAll && path.size() == best.size()) {
                if (count == 0) best = List.copyOf(path);
                count++;
            }
        }

        private Result result(Status status) {
            return new Result(status, best, greedy, nodes,
                    countAll && status == Status.MINIMUM ? OptionalLong.of(count) : OptionalLong.empty());
        }
    }
}
