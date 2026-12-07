package de.regelsuche.math.algorithms.signals;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.BooleanSupplier;

/** Bounded differential evolution of piecewise-linear symmetric density rules. */
public final class CompactOverlapSearch {
    private static final int SCALE = 65_536;
    private static final int KNOT_SCALE = 1024;
    private CompactOverlapSearch() {}

    /** Control heights in 1/1024 units, from the left boundary towards the centre. */
    public record Rule(List<Integer> knots) {
        public Rule {
            knots = List.copyOf(knots);
            if (knots.size() < 2 || knots.size() > 64
                    || knots.stream().anyMatch(k -> k < 0 || k > KNOT_SCALE)) {
                throw new IllegalArgumentException("expected 2..64 control heights in [0,1024]");
            }
        }

        public List<BigInteger> heights(int cells) {
            return Arrays.stream(generate(knots.stream().mapToInt(Integer::intValue).toArray(), cells))
                    .mapToObj(BigInteger::valueOf).toList();
        }

        public MinimumOverlap.Certificate certify(int cells, long maxPackedBytes) {
            return MinimumOverlap.certify(heights(cells), BigInteger.valueOf(SCALE), maxPackedBytes);
        }
    }

    public record Result(Rule rule, int evaluations, MinimumOverlap.Certificate certificate) {}

    /** All candidates are evaluated on the requested grid. The winning rule is certified exactly. */
    public static Result search(int cells, int controls, int budget, long seed, BooleanSupplier cancelled) {
        checkCells(cells);
        if (controls < 2 || controls > 64 || budget < 4) {
            throw new IllegalArgumentException("expected 2..64 control heights and at least four evaluations");
        }
        int population = Math.min(budget, Math.max(16, controls * 8));
        int[][] members = new int[population][controls];
        double[] scores = new double[population];
        var random = new SplittableRandom(seed);
        int best = 0;
        for (int k = 0; k < budget; k++) {
            if (cancelled.getAsBoolean()) throw new java.util.concurrent.CancellationException();
            int member = k % population;
            int[] trial;
            if (k < population) {
                trial = new int[controls];
                for (int i = 0; i < controls; i++) {
                    trial[i] = k == 0 ? KNOT_SCALE / 2 : random.nextInt(KNOT_SCALE + 1);
                }
            } else {
                int a = excluding(random, population, member, -1, -1);
                int b = excluding(random, population, member, a, -1);
                int c = excluding(random, population, member, a, b);
                int forced = random.nextInt(controls);
                trial = members[member].clone();
                double scale = 0.4 + 0.5 * random.nextDouble();
                for (int i = 0; i < controls; i++) {
                    if (i == forced || random.nextDouble() < 0.85) {
                        trial[i] = clamp(Math.round(members[a][i] + scale * (members[b][i] - members[c][i])), KNOT_SCALE);
                    }
                }
            }
            double[] density = Arrays.stream(generate(trial, cells)).mapToDouble(v -> (double) v / SCALE).toArray();
            double score = MinimumOverlap.estimate(density);
            if (k < population || score < scores[member]) {
                members[member] = trial;
                scores[member] = score;
                if (score < scores[best]) best = member;
            }
        }
        Rule rule = new Rule(Arrays.stream(members[best]).boxed().toList());
        return new Result(rule, budget, rule.certify(cells, 4_194_304));
    }

    private static int excluding(SplittableRandom random, int bound, int first, int second, int third) {
        int pick;
        do {
            pick = random.nextInt(bound);
        } while (pick == first || pick == second || pick == third);
        return pick;
    }

    private static void checkCells(int cells) {
        if (cells < 2 || (cells & 1) != 0 || cells > 16_384) {
            throw new IllegalArgumentException("expected an even grid size in [2,16384]");
        }
    }

    private static int clamp(long value, int limit) {
        return Math.clamp(value, 0, limit);
    }

    private static int[] generate(int[] knots, int cells) {
        checkCells(cells);
        int half = cells / 2;
        int[] values = new int[cells];
        for (int i = 0; i < half; i++) {
            int position = (2 * i + 1) * (knots.length - 1);
            int left = position / cells;
            int fraction = position % cells;
            long interpolated = (long) (cells - fraction) * knots[left] + (long) fraction * knots[left + 1];
            values[i] = (int) ((interpolated * (SCALE / KNOT_SCALE) + cells / 2) / cells);
        }
        // Shift every height by the largest integer offset whose clipped sum fits the target.
        int target = half * (SCALE / 2);
        int low = -SCALE, high = SCALE;
        while (high - low > 1) {
            int middle = (low + high) >> 1;
            if (clippedMass(values, half, middle) <= target) low = middle;
            else high = middle;
        }
        int remaining = target - clippedMass(values, half, low);
        for (int i = 0; i < half; i++) {
            int shifted = values[i] + low;
            // Only cells that would increase at the next offset share its rounding residue.
            int value = clamp(shifted, SCALE);
            if (remaining > 0 && shifted >= 0 && shifted < SCALE) {
                value++;
                remaining--;
            }
            values[i] = value;
            values[cells - 1 - i] = value;
        }
        return values;
    }

    private static int clippedMass(int[] values, int length, int shift) {
        int sum = 0;
        for (int i = 0; i < length; i++) sum += clamp(values[i] + shift, SCALE);
        return sum;
    }
}
