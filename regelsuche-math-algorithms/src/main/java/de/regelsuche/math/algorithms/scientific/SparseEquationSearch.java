package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Sparse additive equation candidates for a finite, rectangular set of observations. */
public final class SparseEquationSearch {
    private SparseEquationSearch() {}

    /**
     * Fits candidates on the supplied observations only. Callers hold out validation rows
     * and decide how to compare models. Inputs are copied before fitting.
     *
     * @param features one row per observation, one to six columns
     * @param response one finite response per row, at least twelve rows
     * @return immutable list of fitted candidates, possibly empty
     */
    public static List<EquationModel> fit(double[][] features, double[] response) {
        Objects.requireNonNull(features);
        Objects.requireNonNull(response);
        if (features.length < 12 || response.length != features.length) {
            throw new IllegalArgumentException("Expected at least 12 paired observations");
        }
        int width = Objects.requireNonNull(features[0]).length;
        if (width < 1 || width > 6) {
            throw new IllegalArgumentException("Expected one to six columns");
        }
        double[][] x = new double[features.length][];
        double[] y = response.clone();
        for (int i = 0; i < x.length; i++) {
            x[i] = Objects.requireNonNull(features[i]).clone();
            if (x[i].length != width || !Double.isFinite(y[i])
                    || !Arrays.stream(x[i]).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("Invalid observation at index " + i);
            }
        }
        return List.copyOf(SparseAdditiveSearch.fit(x, y));
    }
}
