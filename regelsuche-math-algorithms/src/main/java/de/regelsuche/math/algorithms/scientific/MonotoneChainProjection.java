package de.regelsuche.math.algorithms.scientific;

/**
 * Equal-weight Euclidean projection onto a nondecreasing chain by pooling adjacent violators.
 * See Yeganova and Wilbur (2009), doi:10.1007/s10957-008-9477-0, Section 2; only the
 * ordinary PAVA projection is used here, not their separate Lipschitz regression algorithm.
 */
final class MonotoneChainProjection {
    private MonotoneChainProjection() {}

    static double[] project(double[] values, Runnable charge) {
        double[] means = new double[values.length], result = new double[values.length];
        int[] sizes = new int[values.length];
        int blocks = 0;
        for (double value : values) {
            charge.run();
            if (!Double.isFinite(value)) throw new ArithmeticException("NONFINITE_MONOTONE_INPUT");
            means[blocks] = value;
            sizes[blocks++] = 1;
            while (blocks > 1 && means[blocks - 2] > means[blocks - 1]) {
                charge.run();
                int left = blocks - 2, total = sizes[left] + sizes[left + 1];
                means[left] = means[left] * (sizes[left] / (double) total)
                        + means[left + 1] * (sizes[left + 1] / (double) total);
                if (!Double.isFinite(means[left])) throw new ArithmeticException("NONFINITE_MONOTONE_MEAN");
                sizes[left] = total;
                blocks--;
            }
        }
        int position = 0;
        for (int block = 0; block < blocks; block++)
            for (int i = 0; i < sizes[block]; i++) result[position++] = means[block];
        return result;
    }
}
