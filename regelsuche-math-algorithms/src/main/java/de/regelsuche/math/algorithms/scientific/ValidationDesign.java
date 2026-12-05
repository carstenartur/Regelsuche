package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.stream.IntStream;

/** Partition training observations into fit, ordinary validation and marginal-tail validation. */
final class ValidationDesign {
    private ValidationDesign() {}

    static int[][] split(double[][] x) {
        int rows = x.length;
        if (rows < 4) throw new IllegalArgumentException("At least four training rows required");
        int count = Math.max(1, rows / 8);
        Integer[] order = IntStream.range(0, rows).boxed().toArray(Integer[]::new);
        int[] extremity = marginalExtremity(x);
        Arrays.sort(order, Comparator.<Integer>comparingInt(i -> extremity[i]).reversed()
                .thenComparingInt(Integer::intValue));
        int[] edge = new int[count];
        boolean[] heldOut = new boolean[rows];
        for (int i = 0; i < count; i++) {
            edge[i] = order[i];
            heldOut[edge[i]] = true;
        }
        int[] pool = IntStream.range(0, rows).filter(i -> !heldOut[i]).toArray();
        var random = new SplittableRandom(7498376191L);
        int[] interior = new int[count];
        for (int i = 0; i < count; i++) {
            int j = random.nextInt(i, pool.length);
            interior[i] = pool[j];
            pool[j] = pool[i];
            heldOut[interior[i]] = true;
        }
        // Preserve source order for the existing order-sensitive univariate fitter.
        int[] fit = IntStream.range(0, rows).filter(i -> !heldOut[i]).toArray();
        return new int[][] {fit, interior, edge};
    }

    /** Holds out complete trajectories; large or uneven trajectories can change fold sizes. */
    static int[][] split(double[][] x, long[] groups) {
        if (groups == null || x.length != groups.length) {
            throw new IllegalArgumentException("One trajectory/group ID per training row required");
        }
        if (x.length < 4) throw new IllegalArgumentException("Grouped validation requires at least four training rows");
        var byId = new TreeMap<Long, Group>();
        int[] extremity = marginalExtremity(x);
        for (int i = 0; i < x.length; i++) {
            var group = byId.computeIfAbsent(groups[i], Group::new);
            group.size++;
            group.extremitySum += extremity[i];
        }
        if (byId.size() < 3) {
            throw new IllegalArgumentException("Grouped validation needs at least three groups and two fit rows");
        }
        double typical = Arrays.stream(extremity).average().orElseThrow();
        holdOut(byId.values(), 2, x.length, typical);
        holdOut(byId.values(), 1, x.length, typical);
        int[][] folds = new int[3][];
        for (int f = 0; f < folds.length; f++) {
            int fold = f;
            folds[f] = IntStream.range(0, x.length).filter(i -> byId.get(groups[i]).fold == fold).toArray();
        }
        return folds;
    }

    private static final class Group {
        private final long id;
        private int size;
        private long extremitySum;
        private int fold;

        Group(long id) {
            this.id = id;
        }

        double meanExtremity() {
            return (double) extremitySum / size;
        }
    }

    private static void holdOut(Collection<Group> groups, int fold, int rows, double typical) {
        int remainingGroups = 0;
        int remainingRows = 0;
        for (Group group : groups) {
            if (group.fold == 0) {
                remainingGroups++;
                remainingRows += group.size;
            }
        }
        int selected = 0;
        int target = Math.max(1, rows / 8);
        boolean edge = fold == 2;
        while (selected < target && remainingGroups > (edge ? 2 : 1)) {
            int needed = target - selected;
            var order = Comparator.<Group>comparingInt(g -> Math.max(0, g.size - needed))
                    .thenComparingDouble(g -> edge ? -g.meanExtremity() : Math.abs(g.meanExtremity() - typical))
                    .thenComparingLong(g -> g.id);
            int allowed = remainingRows - (edge ? 3 : 2);
            Group next = groups.stream().filter(g -> g.fold == 0 && g.size <= allowed).min(order).orElse(null);
            if (next == null) break;
            next.fold = fold;
            selected += next.size;
            remainingRows -= next.size;
            remainingGroups--;
        }
        if (selected == 0) throw new IllegalArgumentException("Groups cannot form two validation folds and two fit rows");
    }

    private static int[] marginalExtremity(double[][] x) {
        int rows = x.length;
        Integer[] order = IntStream.range(0, rows).boxed().toArray(Integer[]::new);
        int[] extremity = new int[rows];
        for (int column = 0; column < x[0].length; column++) {
            int feature = column;
            Arrays.sort(order, Comparator.comparingDouble(i -> x[i][feature]));
            int start = 0;
            while (start < rows) {
                int end = start + 1;
                while (end < rows && x[order[end]][feature] == x[order[start]][feature]) end++;
                // Twice the distance of the group's midrank from the median rank.
                int distance = Math.abs(start + end - rows);
                for (int i = start; i < end; i++) {
                    int index = order[i];
                    extremity[index] = Math.max(extremity[index], distance);
                }
                start = end;
            }
        }
        return extremity;
    }
}
