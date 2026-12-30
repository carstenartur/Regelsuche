package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Immutable fitting-only snapshot. No validation labels, scores, series or target identity are present. */
public record EquationCandidateContext(double[][] measurements, double[] targets,
                                       List<ScientificFormula> seeds, EquationCandidateBudget budget) {
    public EquationCandidateContext {
        Objects.requireNonNull(budget, "budget");
        checkObservations(measurements, targets);
        measurements = copy(measurements);
        targets = targets.clone();
        seeds = List.copyOf(seeds);
        if (seeds.size() > 256) throw new IllegalArgumentException("at most 256 seed formulas");
        for (var seed : seeds) {
            if (!FormulaTreeOps.withinBounds(seed, measurements[0].length, budget)) {
                throw new IllegalArgumentException("seed is not a bounded portable formula");
            }
        }
    }

    @Override public double[][] measurements() { return copy(measurements); }
    @Override public double[] targets() { return targets.clone(); }
    /** Vocabulary of this synchronous provider invocation, including any hard limits. */
    public FormulaLanguage language() { return SearchGrammar.current(); }
    public int featureCount() { return measurements[0].length; }
    public int observationCount() { return targets.length; }

    static void checkObservations(double[][] x, double[] y) {
        Objects.requireNonNull(x, "measurements");
        Objects.requireNonNull(y, "targets");
        if (x.length < 2 || x.length > ScientificEquationSearch.MAX_SAMPLED_ROWS || x.length != y.length
                || x[0] == null || x[0].length < 1 || x[0].length > ScientificFormula.MAX_INPUTS) {
            throw new IllegalArgumentException("expected 2 to 1024 fitting rows with one to sixteen columns");
        }
        int columns = x[0].length;
        for (int i = 0; i < x.length; i++) {
            if (x[i] == null || x[i].length != columns || !Double.isFinite(y[i])
                    || !Arrays.stream(x[i]).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("nonfinite or nonrectangular fitting observations");
            }
        }
    }

    private static double[][] copy(double[][] values) {
        return Arrays.stream(values).map(double[]::clone).toArray(double[][]::new);
    }
}
