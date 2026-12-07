package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/** Online pooled sample standard deviation within exactly repeated settings. */
public final class PooledRepeatNoise {
    private final HashMap<List<Double>, double[]> groups = new HashMap<>();
    private int freedom;
    private double sumSquares;

    public void add(double[] point, double target) {
        var stats = groups.computeIfAbsent(Arrays.stream(point).boxed().toList(), ignored -> new double[2]);
        double delta = target - stats[1];
        stats[1] += delta / ++stats[0];
        if (stats[0] > 1) {
            sumSquares += delta * (target - stats[1]);
            freedom++;
        }
    }

    public double sd() { return freedom == 0 ? 0 : Math.sqrt(Math.max(0, sumSquares) / freedom); }
}
