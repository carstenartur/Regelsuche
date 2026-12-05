package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Bounded proposals for disjoint groups of coefficients with primitive signed integer ratios. */
final class CoefficientBlocks {
    private static final double RATIO_TOLERANCE = 0.005;
    private static final int MAX_WEIGHT = 12;

    private CoefficientBlocks() {}

    private record Edge(int left, int right, SmallRatio ratio, double deviation) {}

    static List<int[][]> candidates(double[] coefficients) {
        List<Edge> edges = edges(coefficients);
        if (edges.isEmpty()) return List.of();
        List<int[]> blocks = new ArrayList<>(Arrays.asList(independent(coefficients.length)));
        List<int[][]> path = new ArrayList<>();
        for (Edge edge : edges) {
            int[] left = containing(blocks, edge.left);
            int[] right = containing(blocks, edge.right);
            if (left == right) continue;
            int[] merged = merge(left, right, edge);
            if (merged == null || !consistent(merged, coefficients)) continue;
            blocks.set(blocks.indexOf(left), merged);
            blocks.remove(right);
            blocks.sort(Comparator.comparingInt(CoefficientBlocks::firstTerm));
            // Preserve the closest merges and the most constrained complete partition.
            if (path.size() == 4) path.removeLast();
            path.add(blocks.toArray(int[][]::new));
        }
        return path;
    }

    static int[][] independent(int count) {
        int[][] result = new int[count][count];
        for (int i = 0; i < count; i++) result[i][i] = 1;
        return result;
    }

    private static List<Edge> edges(double[] coefficients) {
        List<Edge> edges = new ArrayList<>();
        for (int i = 0; i < coefficients.length; i++) {
            for (int j = i + 1; j < coefficients.length; j++) {
                double ratio = coefficients[j] / coefficients[i];
                SmallRatio near = SmallRatio.near(ratio, RATIO_TOLERANCE);
                if (near != null) {
                    double error = Math.abs(near.value() - ratio) / Math.abs(ratio);
                    edges.add(new Edge(i, j, near, Math.max(1e-12, error)));
                }
            }
        }
        edges.sort(Comparator.comparingDouble(Edge::deviation)
                .thenComparingInt(e -> Math.abs(e.ratio.numerator()) + e.ratio.denominator()));
        return edges;
    }

    private static int[] containing(List<int[]> blocks, int term) {
        for (int[] block : blocks) if (block[term] != 0) return block;
        throw new IllegalStateException("term missing from coefficient partition");
    }

    private static int firstTerm(int[] block) {
        for (int i = 0; i < block.length; i++) if (block[i] != 0) return i;
        throw new IllegalStateException("empty coefficient block");
    }

    private static int[] merge(int[] left, int[] right, Edge edge) {
        int a = right[edge.right] * edge.ratio.denominator();
        int b = left[edge.left] * edge.ratio.numerator();
        int[] result = new int[left.length];
        int common = 0;
        for (int i = 0; i < result.length; i++) {
            result[i] = a * left[i] + b * right[i];
            common = gcd(common, Math.abs(result[i]));
        }
        int divisor = result[firstTerm(result)] < 0 ? -common : common;
        for (int i = 0; i < result.length; i++) {
            result[i] /= divisor;
            if (Math.abs(result[i]) > MAX_WEIGHT) return null;
        }
        return result;
    }

    private static boolean consistent(int[] weights, double[] coefficients) {
        int first = firstTerm(weights);
        double scale = coefficients[first] / weights[first];
        for (int i = first + 1; i < weights.length; i++) {
            if (weights[i] != 0 && Math.abs(scale * weights[i] - coefficients[i])
                    > RATIO_TOLERANCE * Math.abs(coefficients[i])) return false;
        }
        return true;
    }

    private static int gcd(int a, int b) {
        while (b != 0) {
            int remainder = a % b;
            a = b;
            b = remainder;
        }
        return a;
    }
}
